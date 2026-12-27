package com.wynstella.musicparty.core.signalr

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.microsoft.signalr.HubConnection
import com.microsoft.signalr.HubConnectionBuilder
import com.microsoft.signalr.HubConnectionState
import com.microsoft.signalr.TransportEnum
import com.wynstella.musicparty.core.model.Music
import com.wynstella.musicparty.core.model.MusicOrderAction
import com.wynstella.musicparty.core.model.PlaybackHistoryState
import com.wynstella.musicparty.core.model.PlayedSong
import com.wynstella.musicparty.core.model.PreparedPlayback
import com.wynstella.musicparty.core.model.QueueDelta
import com.wynstella.musicparty.core.model.QueueState
import com.wynstella.musicparty.core.model.RoomEvent
import com.wynstella.musicparty.core.model.RoomMember
import com.wynstella.musicparty.core.model.TogglePlaybackResult
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.core.network.RoomCookieJar
import com.wynstella.musicparty.core.network.TlsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

sealed interface HubSignal {
    data class NowPlaying(
        val music: Music,
        val enqueuerName: String,
        val playedTime: Double,
        val likeCount: Int,
        val hasLiked: Boolean,
        val paused: Boolean
    ) : HubSignal

    data class RoomPlaybackState(
        val paused: Boolean,
        val position: Double,
        val playbackId: String?
    ) : HubSignal

    data class PlaybackPosition(
        val playbackId: String,
        val seconds: Double
    ) : HubSignal

    data class PlaybackStopped(val playbackId: String?) : HubSignal
    data class CurrentSongLiked(val songId: String, val count: Int, val playbackId: String, val userId: String) : HubSignal
    data class MusicCut(val operatorName: String, val music: Music) : HubSignal
    data class GlobalMessage(val content: String) : HubSignal
    data class Abort(val message: String) : HubSignal
    data class PreparedChanged(val prepared: PreparedPlayback?) : HubSignal
    data class OwnerChanged(val isOwner: Boolean) : HubSignal
    data class QueueUpdated(val entries: List<MusicOrderAction>) : HubSignal
    data class HistoryUpdated(val entries: List<PlayedSong>) : HubSignal
    data class RoomEventsBatch(val events: List<RoomEvent>, val isLive: Boolean) : HubSignal
    data class OnlineUsersUpdated(val users: List<RoomMember>) : HubSignal
}

/**
 * SignalR /music 实时房间客户端（高可用无卡顿版）：
 * - LongPolling readTimeout 设为 120s（匹配 ASP.NET Core SignalR 100s+ 长轮询窗口，避免每 25s 误超时重连）
 * - 记录最近入站时间戳 lastInboundMs：前后台短时切换时若连接仍健康则零扰动，绝不强制重置播放
 * - 真正断线或切网时立即打断退避等待，毫秒级无缝恢复
 */
class MusicHubClient(
    private val cookieJar: RoomCookieJar
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()

    @Volatile private var connection: HubConnection? = null
    @Volatile private var lastBaseUrl: String? = null
    @Volatile private var lastForceLongPolling: Boolean = true
    @Volatile private var lastTrustSelfSigned: Boolean = true
    @Volatile private var closed = true

    private var reconnectJob: Job? = null
    private var wakeJob: Job? = null
    private val lastWakeTimestampMs = AtomicLong(0L)
    private val lastInboundMs = AtomicLong(0L)

    private val queueLock = Any()
    private var queueState: QueueState? = null
    private var latestQueueRevision = -1
    private var historyRevision = -1

    private val onlineMembersMap = linkedMapOf<String, RoomMember>()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _reconnecting = MutableStateFlow(false)
    val reconnecting: StateFlow<Boolean> = _reconnecting.asStateFlow()

    private val _signals = MutableSharedFlow<HubSignal>(extraBufferCapacity = 96)
    val signals: SharedFlow<HubSignal> = _signals.asSharedFlow()

    fun connect(baseUrl: String, forceLongPolling: Boolean = true, trustSelfSigned: Boolean = true) {
        disconnect()
        closed = false
        lastBaseUrl = baseUrl
        lastForceLongPolling = forceLongPolling
        lastTrustSelfSigned = trustSelfSigned

        val hub = buildHub(baseUrl, forceLongPolling, trustSelfSigned)
        connection = hub
        startWithBackoff(hub, immediate = true)
    }

    private fun buildHub(baseUrl: String, forceLongPolling: Boolean, trustSelfSigned: Boolean): HubConnection {
        val hubUrl = MusicPartyApi.normalizeBaseUrl(baseUrl) + "music"
        val builder = HubConnectionBuilder.create(hubUrl)
            .setHttpClientBuilderCallback { okBuilder ->
                okBuilder
                    .cookieJar(cookieJar)
                    .connectTimeout(10, TimeUnit.SECONDS)
                    // 关键：ASP.NET Core SignalR LongPolling 单次等待可达 90~110s，必须 >= 120s 防止正常长轮询被误杀
                    .readTimeout(120, TimeUnit.SECONDS)
                    .writeTimeout(15, TimeUnit.SECONDS)
                    .pingInterval(20, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                TlsHelper.applyIfEnabled(okBuilder, trustSelfSigned)
            }
        if (forceLongPolling) {
            builder.withTransport(TransportEnum.LONG_POLLING)
        }
        val hub = builder.build()
        hub.setKeepAliveInterval(15_000L)
        hub.setServerTimeout(60_000L)
        registerHandlers(hub)
        return hub
    }

    private fun markInbound() {
        lastInboundMs.set(System.currentTimeMillis())
    }

    /**
     * 前台切回 / 真实切网 / 手动点击同步时调用：
     * - 若连接已断开：0ms 立即重建
     * - 若连接仍为 CONNECTED 且最近 12 秒内有正常入站消息（说明后台期间一切正常）：
     *   仅做轻量队列刷新（不请求 SetNowPlaying，避免对正在流畅播放的音频产生任何打扰）
     * - 若超过 12 秒无消息或手动强制同步：3.5s 限时探活，若僵尸连接则立刻重建
     */
    fun wakeAndResyncNow(reason: String = "manual") {
        val baseUrl = lastBaseUrl ?: return
        if (closed) return
        val now = System.currentTimeMillis()
        if (reason != "manual" && now - lastWakeTimestampMs.get() < 1500L) {
            return
        }
        lastWakeTimestampMs.set(now)

        wakeJob?.cancel()
        wakeJob = scope.launch {
            val current = connection
            if (current == null || current.connectionState != HubConnectionState.CONNECTED) {
                forceFreshReconnect(baseUrl)
                return@launch
            }

            // 前台切换时如果连接非常健康（12 秒内刚收到过服务端推送），无需重复拉取 SetNowPlaying
            val silentMs = now - lastInboundMs.get()
            if (reason == "app_resume" && silentMs < 12_000L) {
                syncQueue()
                return@launch
            }

            val alive = runCatching {
                current.invoke("RequestSetNowPlaying").blockingAwait(3_500L, TimeUnit.MILLISECONDS)
            }.getOrDefault(false)

            if (alive) {
                markInbound()
                _connected.value = true
                _reconnecting.value = false
                resync(current, skipNowPlaying = true)
            } else {
                forceFreshReconnect(baseUrl)
            }
        }
    }

    private fun forceFreshReconnect(baseUrl: String) {
        if (closed) return
        _connected.value = false
        _reconnecting.value = true
        val old = connection
        val fresh = buildHub(baseUrl, lastForceLongPolling, lastTrustSelfSigned)
        connection = fresh
        queueState = null
        latestQueueRevision = -1
        scope.launch { runCatching { old?.stop()?.blockingAwait() } }
        startWithBackoff(fresh, immediate = true)
    }

    fun disconnect() {
        closed = true
        lastBaseUrl = null
        reconnectJob?.cancel()
        reconnectJob = null
        wakeJob?.cancel()
        wakeJob = null
        val old = connection
        connection = null
        queueState = null
        latestQueueRevision = -1
        historyRevision = -1
        onlineMembersMap.clear()
        _connected.value = false
        _reconnecting.value = false
        scope.launch {
            runCatching { old?.stop()?.blockingAwait() }
        }
    }

    private fun startWithBackoff(hub: HubConnection, immediate: Boolean = false) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val delays = longArrayOf(0L, 600L, 1500L, 3000L, 5000L)
            var attempt = if (immediate) 0 else 1
            while (!closed && connection === hub) {
                _reconnecting.value = true
                try {
                    if (hub.connectionState == HubConnectionState.DISCONNECTED) {
                        val started = hub.start().blockingAwait(10_000L, TimeUnit.MILLISECONDS)
                        if (!started) throw IllegalStateException("SignalR start timed out")
                    }
                    if (hub.connectionState == HubConnectionState.CONNECTED) {
                        markInbound()
                        _connected.value = true
                        _reconnecting.value = false
                        resync(hub, skipNowPlaying = false)
                        return@launch
                    }
                } catch (_: Throwable) {
                    _connected.value = false
                }
                val waitMs = if (attempt < delays.size) delays[attempt] else 8_000L
                attempt++
                delay(waitMs)
            }
        }
    }

    private fun registerHandlers(hub: HubConnection) {
        hub.on(
            "SetNowPlaying",
            { music: Music, enqueuer: String, playedTime: Double, likeCount: Int, hasLiked: Boolean, paused: Boolean ->
                markInbound()
                _signals.tryEmit(
                    HubSignal.NowPlaying(music, enqueuer, playedTime, likeCount, hasLiked, paused)
                )
            },
            Music::class.java,
            String::class.java,
            Double::class.javaObjectType,
            Int::class.javaObjectType,
            Boolean::class.javaObjectType,
            Boolean::class.javaObjectType
        )

        hub.on(
            "RoomPlaybackState",
            { paused: Boolean, position: Double, playbackId: String? ->
                markInbound()
                _signals.tryEmit(HubSignal.RoomPlaybackState(paused, position, playbackId))
            },
            Boolean::class.javaObjectType,
            Double::class.javaObjectType,
            String::class.java
        )

        hub.on(
            "PlaybackPosition",
            { playbackId: String, seconds: Double ->
                markInbound()
                _signals.tryEmit(HubSignal.PlaybackPosition(playbackId, seconds))
            },
            String::class.java,
            Double::class.javaObjectType
        )

        hub.on(
            "PlaybackStopped",
            { playbackId: String? ->
                markInbound()
                _signals.tryEmit(HubSignal.PlaybackStopped(playbackId))
            },
            String::class.java
        )

        hub.on(
            "CurrentSongLiked",
            { songId: String, count: Int, playbackId: String, userId: String ->
                markInbound()
                _signals.tryEmit(HubSignal.CurrentSongLiked(songId, count, playbackId, userId))
            },
            String::class.java,
            Int::class.javaObjectType,
            String::class.java,
            String::class.java
        )

        hub.on(
            "MusicCut",
            { operatorName: String, music: Music ->
                markInbound()
                _signals.tryEmit(HubSignal.MusicCut(operatorName, music))
            },
            String::class.java,
            Music::class.java
        )

        hub.on(
            "RoomOwnerChanged",
            { isOwner: Boolean ->
                markInbound()
                _signals.tryEmit(HubSignal.OwnerChanged(isOwner))
            },
            Boolean::class.javaObjectType
        )

        hub.on(
            "PrepareNextPlayback",
            { prepared: PreparedPlayback? ->
                markInbound()
                _signals.tryEmit(HubSignal.PreparedChanged(prepared))
            },
            PreparedPlayback::class.java
        )

        hub.on(
            "QueueChanged",
            { state: QueueState ->
                markInbound()
                applyQueue(state)
            },
            QueueState::class.java
        )

        hub.on(
            "QueueDelta",
            { delta: QueueDelta ->
                markInbound()
                applyDelta(delta)
            },
            QueueDelta::class.java
        )

        hub.on(
            "PlaybackHistoryChanged",
            { state: PlaybackHistoryState ->
                markInbound()
                if (state.revision >= historyRevision) {
                    historyRevision = state.revision
                    _signals.tryEmit(HubSignal.HistoryUpdated(state.entries))
                }
            },
            PlaybackHistoryState::class.java
        )

        hub.on(
            "RoomEvent",
            { event: RoomEvent ->
                markInbound()
                _signals.tryEmit(HubSignal.RoomEventsBatch(listOf(event), isLive = true))
            },
            RoomEvent::class.java
        )

        hub.on(
            "RoomEvents",
            { raw: Any ->
                markInbound()
                val events = parseList<RoomEvent>(raw)
                _signals.tryEmit(HubSignal.RoomEventsBatch(events, isLive = false))
            },
            Any::class.java
        )

        hub.on(
            "OnlineUserLogin",
            { id: String, name: String ->
                markInbound()
                synchronized(onlineMembersMap) {
                    onlineMembersMap[id] = RoomMember(id, name)
                    _signals.tryEmit(HubSignal.OnlineUsersUpdated(onlineMembersMap.values.toList()))
                }
            },
            String::class.java,
            String::class.java
        )

        hub.on(
            "OnlineUserLogout",
            { id: String ->
                markInbound()
                synchronized(onlineMembersMap) {
                    onlineMembersMap.remove(id)
                    _signals.tryEmit(HubSignal.OnlineUsersUpdated(onlineMembersMap.values.toList()))
                }
            },
            String::class.java
        )

        hub.on(
            "OnlineUserRename",
            { id: String, newName: String ->
                markInbound()
                synchronized(onlineMembersMap) {
                    onlineMembersMap[id] = RoomMember(id, newName)
                    _signals.tryEmit(HubSignal.OnlineUsersUpdated(onlineMembersMap.values.toList()))
                }
            },
            String::class.java,
            String::class.java
        )

        hub.on(
            "GlobalMessage",
            { msg: String ->
                markInbound()
                _signals.tryEmit(HubSignal.GlobalMessage(msg))
            },
            String::class.java
        )

        hub.on(
            "Abort",
            { msg: String ->
                markInbound()
                _signals.tryEmit(HubSignal.Abort(msg))
            },
            String::class.java
        )

        hub.onClosed {
            if (connection === hub) {
                _connected.value = false
                queueState = null
                latestQueueRevision = -1
                if (!closed) {
                    startWithBackoff(hub, immediate = true)
                }
            }
        }
    }

    private fun applyQueue(state: QueueState) {
        val emitted = synchronized(queueLock) {
            if (state.revision <= (queueState?.revision ?: -1)) return
            queueState = state
            latestQueueRevision = maxOf(latestQueueRevision, state.revision)
            state.entries
        }
        _signals.tryEmit(HubSignal.QueueUpdated(emitted))
    }

    private fun applyDelta(delta: QueueDelta) {
        var needFullSync = false
        var nextState: QueueState? = null
        synchronized(queueLock) {
            val current = queueState
            if (delta.revision <= (current?.revision ?: -1)) return
            latestQueueRevision = maxOf(latestQueueRevision, delta.revision)
            if (current == null || delta.revision != current.revision + 1) {
                needFullSync = true
            } else {
                val list = current.entries.toMutableList()
                val idx = list.indexOfFirst { it.actionId == delta.actionId }
                when (delta.kind) {
                    "append" -> {
                        val entry = delta.entry
                        if (idx >= 0 || entry == null || entry.actionId != delta.actionId) {
                            needFullSync = true
                        } else {
                            list.add(entry)
                            nextState = QueueState(delta.revision, list)
                        }
                    }
                    "remove" -> {
                        if (idx < 0) {
                            needFullSync = true
                        } else {
                            list.removeAt(idx)
                            nextState = QueueState(delta.revision, list)
                        }
                    }
                    "moveToFront" -> {
                        if (idx < 0) {
                            needFullSync = true
                        } else {
                            val item = list.removeAt(idx)
                            list.add(0, item)
                            nextState = QueueState(delta.revision, list)
                        }
                    }
                    "move" -> {
                        if (idx < 0 || delta.targetActionId == null || delta.after == null) {
                            needFullSync = true
                        } else {
                            val item = list.removeAt(idx)
                            val targetIdx = list.indexOfFirst { it.actionId == delta.targetActionId }
                            if (targetIdx < 0) {
                                needFullSync = true
                            } else {
                                list.add(targetIdx + if (delta.after) 1 else 0, item)
                                nextState = QueueState(delta.revision, list)
                            }
                        }
                    }
                    else -> needFullSync = true
                }
            }
        }
        if (needFullSync) {
            scope.launch { syncQueue() }
        } else {
            nextState?.let { applyQueue(it) }
        }
    }

    private fun resync(hub: HubConnection, skipNowPlaying: Boolean = false) {
        scope.launch {
            if (!skipNowPlaying) {
                runCatching { hub.invoke("RequestSetNowPlaying").blockingAwait() }
            }
            launch { syncQueue() }
            launch {
                runCatching {
                    val rawEvents = hub.invoke(Any::class.java, "GetRoomEvents").blockingGet()
                    _signals.tryEmit(HubSignal.RoomEventsBatch(parseList(rawEvents), isLive = false))
                }
            }
            launch {
                runCatching {
                    val hist = hub.invoke(PlaybackHistoryState::class.java, "GetPlaybackHistory").blockingGet()
                    if (hist != null && hist.revision >= historyRevision) {
                        historyRevision = hist.revision
                        _signals.tryEmit(HubSignal.HistoryUpdated(hist.entries))
                    }
                }
            }
            launch {
                runCatching {
                    val isOwner = hub.invoke(Boolean::class.javaObjectType, "GetRoomPermissions").blockingGet() ?: false
                    _signals.tryEmit(HubSignal.OwnerChanged(isOwner))
                }
            }
            launch {
                runCatching {
                    val prepared = hub.invoke(PreparedPlayback::class.java, "GetPreparedPlayback").blockingGet()
                    _signals.tryEmit(HubSignal.PreparedChanged(prepared))
                }
            }
            launch {
                runCatching {
                    val rawUsers = hub.invoke(Any::class.java, "GetOnlineUsers").blockingGet()
                    val users = parseList<RoomMember>(rawUsers)
                    synchronized(onlineMembersMap) {
                        onlineMembersMap.clear()
                        users.forEach { onlineMembersMap[it.id] = it }
                        _signals.tryEmit(HubSignal.OnlineUsersUpdated(onlineMembersMap.values.toList()))
                    }
                }
            }
        }
    }

    suspend fun syncQueue() = withContext(Dispatchers.IO) {
        val hub = connection ?: return@withContext
        if (hub.connectionState != HubConnectionState.CONNECTED) return@withContext
        runCatching {
            val state = hub.invoke(QueueState::class.java, "GetQueueState").blockingGet()
            if (state != null) applyQueue(state)
        }
    }

    suspend fun enqueueMusic(id: String, apiName: String = "NeteaseCloudMusic") = withContext(Dispatchers.IO) {
        requireConnected().invoke("EnqueueMusic", id, apiName).blockingAwait()
    }

    suspend fun nextSong() = withContext(Dispatchers.IO) {
        requireConnected().invoke("NextSong").blockingAwait()
    }

    suspend fun toggleRoomPlayback(): TogglePlaybackResult = withContext(Dispatchers.IO) {
        requireConnected().invoke(TogglePlaybackResult::class.java, "ToggleRoomPlayback").blockingGet()
    }

    suspend fun likeCurrentSong(playbackId: String): Int = withContext(Dispatchers.IO) {
        requireConnected().invoke(Int::class.javaObjectType, "LikeCurrentSong", playbackId).blockingGet() ?: 0
    }

    suspend fun seekTo(playbackId: String, seconds: Double) = withContext(Dispatchers.IO) {
        requireConnected().invoke("SeekTo", playbackId, seconds).blockingAwait()
    }

    suspend fun topSong(actionId: String) = withContext(Dispatchers.IO) {
        requireConnected().invoke("TopSong", actionId).blockingAwait()
    }

    suspend fun moveQueuedSong(actionId: String, targetActionId: String, after: Boolean) = withContext(Dispatchers.IO) {
        requireConnected().invoke("MoveQueuedSong", actionId, targetActionId, after).blockingAwait()
    }

    suspend fun removeQueuedSong(actionId: String) = withContext(Dispatchers.IO) {
        requireConnected().invoke(Boolean::class.javaObjectType, "RemoveQueuedSong", actionId).blockingGet()
    }

    suspend fun rename(newName: String) = withContext(Dispatchers.IO) {
        requireConnected().invoke("Rename", newName).blockingAwait()
    }

    suspend fun chatSay(content: String) = withContext(Dispatchers.IO) {
        requireConnected().invoke("ChatSay", content).blockingAwait()
    }

    suspend fun reactChat(eventId: String) = withContext(Dispatchers.IO) {
        requireConnected().invoke("ReactChat", eventId).blockingAwait()
    }

    fun reportListening(playbackId: String?, positionSec: Double) {
        val hub = connection ?: return
        if (hub.connectionState != HubConnectionState.CONNECTED) return
        scope.launch {
            runCatching { hub.send("ReportListening", playbackId, positionSec) }
        }
    }

    private fun requireConnected(): HubConnection {
        val hub = connection
        if (hub == null || hub.connectionState != HubConnectionState.CONNECTED) {
            throw IllegalStateException("房间连接尚未就绪，正在快速重连…")
        }
        return hub
    }

    private inline fun <reified T> parseList(raw: Any?): List<T> {
        if (raw == null) return emptyList()
        return runCatching {
            val json = gson.toJson(raw)
            val type: Type = TypeToken.getParameterized(List::class.java, T::class.java).type
            gson.fromJson<List<T>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }
}
