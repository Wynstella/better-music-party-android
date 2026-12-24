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
import kotlin.math.min
import kotlin.math.pow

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
 * SignalR /music 实时房间客户端：
 * - 默认使用 LongPolling（与 Web 端 musichub.ts 保持一致，兼容 SakuraFrp 等 HTTP 隧道）
 * - 共享 RoomCookieJar，自动携带 /api/profile 签发的访客 Cookie
 * - 内置 QueueState / QueueDelta revision 增量状态机与断线指数退避重连
 */
class MusicHubClient(
    private val cookieJar: RoomCookieJar
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()

    private var connection: HubConnection? = null
    private var reconnectJob: Job? = null
    private var closed = true

    private var queueState: QueueState? = null
    private var latestQueueRevision = -1
    private var historyRevision = -1

    private val onlineMembersMap = linkedMapOf<String, RoomMember>()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _signals = MutableSharedFlow<HubSignal>(extraBufferCapacity = 64)
    val signals: SharedFlow<HubSignal> = _signals.asSharedFlow()

    fun connect(baseUrl: String, forceLongPolling: Boolean = true, trustSelfSigned: Boolean = true) {
        disconnect()
        closed = false

        val hubUrl = MusicPartyApi.normalizeBaseUrl(baseUrl) + "music"
        val builder = HubConnectionBuilder.create(hubUrl)
            .setHttpClientBuilderCallback { okBuilder ->
                okBuilder.cookieJar(cookieJar)
                TlsHelper.applyIfEnabled(okBuilder, trustSelfSigned)
            }
        if (forceLongPolling) {
            builder.withTransport(TransportEnum.LONG_POLLING)
        }

        val hub = builder.build()
        registerHandlers(hub)
        connection = hub

        startWithBackoff(hub)
    }

    fun disconnect() {
        closed = true
        reconnectJob?.cancel()
        reconnectJob = null
        val old = connection
        connection = null
        queueState = null
        latestQueueRevision = -1
        historyRevision = -1
        onlineMembersMap.clear()
        _connected.value = false
        scope.launch {
            runCatching { old?.stop()?.blockingAwait() }
        }
    }

    private fun startWithBackoff(hub: HubConnection) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val delays = longArrayOf(0L, 2000L, 5000L, 10000L)
            var attempt = 0
            while (!closed && connection === hub) {
                try {
                    if (hub.connectionState == HubConnectionState.DISCONNECTED) {
                        hub.start().blockingAwait()
                    }
                    if (hub.connectionState == HubConnectionState.CONNECTED) {
                        _connected.value = true
                        resync(hub)
                        return@launch
                    }
                } catch (_: Throwable) {
                    _connected.value = false
                }
                val waitMs = if (attempt < delays.size) delays[attempt] else 30_000L
                attempt++
                delay(waitMs)
            }
        }
    }

    private fun registerHandlers(hub: HubConnection) {
        hub.on(
            "SetNowPlaying",
            { music: Music, enqueuer: String, playedTime: Double, likeCount: Int, hasLiked: Boolean, paused: Boolean ->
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
                _signals.tryEmit(HubSignal.RoomPlaybackState(paused, position, playbackId))
            },
            Boolean::class.javaObjectType,
            Double::class.javaObjectType,
            String::class.java
        )

        hub.on(
            "PlaybackPosition",
            { playbackId: String, seconds: Double ->
                _signals.tryEmit(HubSignal.PlaybackPosition(playbackId, seconds))
            },
            String::class.java,
            Double::class.javaObjectType
        )

        hub.on(
            "PlaybackStopped",
            { playbackId: String? ->
                _signals.tryEmit(HubSignal.PlaybackStopped(playbackId))
            },
            String::class.java
        )

        hub.on(
            "CurrentSongLiked",
            { songId: String, count: Int, playbackId: String, userId: String ->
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
                _signals.tryEmit(HubSignal.MusicCut(operatorName, music))
            },
            String::class.java,
            Music::class.java
        )

        hub.on(
            "RoomOwnerChanged",
            { isOwner: Boolean ->
                _signals.tryEmit(HubSignal.OwnerChanged(isOwner))
            },
            Boolean::class.javaObjectType
        )

        hub.on(
            "PrepareNextPlayback",
            { prepared: PreparedPlayback? ->
                _signals.tryEmit(HubSignal.PreparedChanged(prepared))
            },
            PreparedPlayback::class.java
        )

        hub.on(
            "QueueChanged",
            { state: QueueState -> applyQueue(state) },
            QueueState::class.java
        )

        hub.on(
            "QueueDelta",
            { delta: QueueDelta -> applyDelta(delta) },
            QueueDelta::class.java
        )

        hub.on(
            "PlaybackHistoryChanged",
            { state: PlaybackHistoryState ->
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
                _signals.tryEmit(HubSignal.RoomEventsBatch(listOf(event), isLive = true))
            },
            RoomEvent::class.java
        )

        hub.on(
            "RoomEvents",
            { raw: Any ->
                val events = parseList<RoomEvent>(raw)
                _signals.tryEmit(HubSignal.RoomEventsBatch(events, isLive = false))
            },
            Any::class.java
        )

        hub.on(
            "OnlineUserLogin",
            { id: String, name: String ->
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
            { msg: String -> _signals.tryEmit(HubSignal.GlobalMessage(msg)) },
            String::class.java
        )

        hub.on(
            "Abort",
            { msg: String -> _signals.tryEmit(HubSignal.Abort(msg)) },
            String::class.java
        )

        hub.onClosed {
            _connected.value = false
            queueState = null
            latestQueueRevision = -1
            if (!closed && connection === hub) {
                startWithBackoff(hub)
            }
        }
    }

    private fun applyQueue(state: QueueState) {
        if (state.revision <= (queueState?.revision ?: -1)) return
        queueState = state
        latestQueueRevision = maxOf(latestQueueRevision, state.revision)
        _signals.tryEmit(HubSignal.QueueUpdated(state.entries))
    }

    private fun applyDelta(delta: QueueDelta) {
        val current = queueState
        if (delta.revision <= (current?.revision ?: -1)) return
        latestQueueRevision = maxOf(latestQueueRevision, delta.revision)
        if (current == null || delta.revision != current.revision + 1) {
            scope.launch { syncQueue() }
            return
        }
        val list = current.entries.toMutableList()
        val idx = list.indexOfFirst { it.actionId == delta.actionId }
        when (delta.kind) {
            "append" -> {
                val entry = delta.entry
                if (idx >= 0 || entry == null || entry.actionId != delta.actionId) {
                    scope.launch { syncQueue() }
                    return
                }
                list.add(entry)
            }
            "remove" -> {
                if (idx < 0) {
                    scope.launch { syncQueue() }
                    return
                }
                list.removeAt(idx)
            }
            "moveToFront" -> {
                if (idx < 0) {
                    scope.launch { syncQueue() }
                    return
                }
                val item = list.removeAt(idx)
                list.add(0, item)
            }
            "move" -> {
                if (idx < 0 || delta.targetActionId == null || delta.after == null) {
                    scope.launch { syncQueue() }
                    return
                }
                val item = list.removeAt(idx)
                val targetIdx = list.indexOfFirst { it.actionId == delta.targetActionId }
                if (targetIdx < 0) {
                    scope.launch { syncQueue() }
                    return
                }
                list.add(targetIdx + if (delta.after) 1 else 0, item)
            }
            else -> {
                scope.launch { syncQueue() }
                return
            }
        }
        applyQueue(QueueState(delta.revision, list))
    }

    private fun resync(hub: HubConnection) {
        scope.launch {
            runCatching { hub.invoke("RequestSetNowPlaying").blockingAwait() }
            syncQueue()
            runCatching {
                val rawEvents = hub.invoke(Any::class.java, "GetRoomEvents").blockingGet()
                _signals.tryEmit(HubSignal.RoomEventsBatch(parseList(rawEvents), isLive = false))
            }
            runCatching {
                val hist = hub.invoke(PlaybackHistoryState::class.java, "GetPlaybackHistory").blockingGet()
                if (hist != null && hist.revision >= historyRevision) {
                    historyRevision = hist.revision
                    _signals.tryEmit(HubSignal.HistoryUpdated(hist.entries))
                }
            }
            runCatching {
                val isOwner = hub.invoke(Boolean::class.javaObjectType, "GetRoomPermissions").blockingGet() ?: false
                _signals.tryEmit(HubSignal.OwnerChanged(isOwner))
            }
            runCatching {
                val prepared = hub.invoke(PreparedPlayback::class.java, "GetPreparedPlayback").blockingGet()
                _signals.tryEmit(HubSignal.PreparedChanged(prepared))
            }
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
            throw IllegalStateException("房间连接尚未就绪")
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
