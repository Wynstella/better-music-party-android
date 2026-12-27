package com.wynstella.musicparty.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.wynstella.musicparty.core.model.Music
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.core.sync.PlaybackClock
import com.wynstella.musicparty.core.sync.SyncAction
import com.wynstella.musicparty.core.sync.SyncReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

class PlaybackController(
    private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val clock = PlaybackClock()

    private var controller: MediaController? = null
    private var tickJob: Job? = null
    private var prepareJob: Job? = null
    private var fadeJob: Job? = null

    private var currentPlaybackId: String? = null
    private var currentTrackUrl: String? = null
    private var localPaused = false
    private var localMuted = false
    private var fadeDurationSec: Int = 0

    private val _positionSec = MutableStateFlow(0.0)
    val positionSec: StateFlow<Double> = _positionSec.asStateFlow()

    private val _durationSec = MutableStateFlow(0.0)
    val durationSec: StateFlow<Double> = _durationSec.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLocalPaused = MutableStateFlow(false)
    val isLocalPaused: StateFlow<Boolean> = _isLocalPaused.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    suspend fun ensureConnected() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, MusicPartyPlaybackService::class.java))
        val mc = MediaController.Builder(context, token).buildAsync().await()
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = mc.duration
                if (dur > 0) _durationSec.value = dur / 1000.0
            }
        })
        controller = mc
        startTickLoop()
    }

    fun playNowPlaying(
        baseUrl: String,
        music: Music,
        playedTimeSec: Double,
        roomPaused: Boolean
    ) {
        scope.launch {
            ensureConnected()
            val mc = controller ?: return@launch
            val resolvedAudio = MusicPartyApi.resolveRelativeUrl(baseUrl, music.url) ?: return@launch
            val resolvedCover = MusicPartyApi.resolveRelativeUrl(baseUrl, music.coverUrl)

            val incomingId = music.playbackId ?: music.id
            if (music.durationSeconds > 0) {
                _durationSec.value = music.durationSeconds
            }

            // 关键修复：若服务端重推的是当前已经在播的同一首歌（如切后台切回前台或重连同步），
            // 绝对不再调用 setMediaItem / prepare，仅做无感状态校准，彻底消除切回前台必卡一下的问题！
            val sameTrackAlreadyLoaded =
                currentPlaybackId == incomingId &&
                    currentTrackUrl == resolvedAudio &&
                    mc.mediaItemCount > 0 &&
                    mc.playbackState != Player.STATE_IDLE &&
                    mc.playbackState != Player.STATE_ENDED

            if (sameTrackAlreadyLoaded) {
                val localPos = max(0.0, mc.currentPosition / 1000.0)
                val action = clock.update(
                    serverPositionSec = playedTimeSec,
                    isRoomPaused = roomPaused,
                    localPositionSec = localPos,
                    isLocalPaused = localPaused,
                    reason = SyncReason.STATE
                )
                applyClockToPlayer(mc, forceSeek = action != SyncAction.NONE)
                return@launch
            }

            currentPlaybackId = incomingId
            currentTrackUrl = resolvedAudio

            val metadata = MediaMetadata.Builder()
                .setTitle(music.name)
                .setArtist(music.displayArtists)
                .setAlbumTitle(music.album)
                .apply {
                    if (!resolvedCover.isNullOrBlank()) {
                        setArtworkUri(Uri.parse(resolvedCover))
                    }
                }
                .build()

            val item = MediaItem.Builder()
                .setMediaId(incomingId)
                .setUri(resolvedAudio)
                .setMediaMetadata(metadata)
                .build()

            mc.setMediaItem(item)
            mc.prepare()
            fadeJob?.cancel()
            val fadeSec = fadeDurationSec.coerceIn(0, 6)
            if (localMuted) {
                mc.volume = 0f
            } else if (fadeSec > 0 && !roomPaused && !localPaused) {
                startSmoothFadeIn(mc, fadeSec * 1000L)
            } else {
                mc.volume = 1f
            }

            clock.update(
                serverPositionSec = playedTimeSec,
                isRoomPaused = roomPaused,
                localPositionSec = 0.0,
                isLocalPaused = localPaused,
                reason = SyncReason.TRACK
            )
            applyClockToPlayer(mc, forceSeek = true)
        }
    }

    fun onRoomPlaybackState(paused: Boolean, positionSec: Double) {
        val mc = controller ?: return
        val localPos = max(0.0, mc.currentPosition / 1000.0)
        val action = clock.update(
            serverPositionSec = positionSec,
            isRoomPaused = paused,
            localPositionSec = localPos,
            isLocalPaused = localPaused,
            reason = SyncReason.STATE
        )
        applyClockToPlayer(mc, forceSeek = action != SyncAction.NONE)
    }

    fun onHeartbeatPosition(playbackId: String, serverSeconds: Double) {
        if (currentPlaybackId != null && currentPlaybackId != playbackId) return
        val mc = controller ?: return
        val localPos = max(0.0, mc.currentPosition / 1000.0)
        val action = clock.update(
            serverPositionSec = serverSeconds,
            isRoomPaused = clock.isRoomPaused(),
            localPositionSec = localPos,
            isLocalPaused = localPaused,
            reason = SyncReason.HEARTBEAT
        )
        if (action == SyncAction.CORRECT || action == SyncAction.FORCE) {
            val targetSec = clock.currentRoomPositionSec()
            if (abs(localPos - targetSec) > 2.2) {
                mc.seekTo((targetSec * 1000.0).toLong())
            }
        }
    }

    fun onPlaybackStopped() {
        prepareJob?.cancel()
        currentPlaybackId = null
        currentTrackUrl = null
        clock.reset()
        controller?.stop()
        controller?.clearMediaItems()
        _positionSec.value = 0.0
        _durationSec.value = 0.0
        _isPlaying.value = false
    }

    fun toggleLocalPause() {
        localPaused = !localPaused
        _isLocalPaused.value = localPaused
        val mc = controller ?: return
        if (localPaused) {
            mc.pause()
        } else {
            applyClockToPlayer(mc, forceSeek = true)
        }
    }

    fun setFadeSeconds(seconds: Int) {
        fadeDurationSec = seconds.coerceIn(0, 12)
    }

    private fun startSmoothFadeIn(mc: MediaController, durationMs: Long) {
        fadeJob?.cancel()
        mc.volume = 0.05f
        fadeJob = scope.launch {
            val steps = 20
            val stepMs = (durationMs / steps).coerceAtLeast(35L)
            for (i in 1..steps) {
                delay(stepMs)
                if (localMuted) {
                    mc.volume = 0f
                    return@launch
                }
                val t = i.toFloat() / steps.toFloat()
                // 缓动曲线（ease-out），听感自然柔和
                mc.volume = (t * (2f - t)).coerceIn(0.05f, 1f)
            }
            if (!localMuted) mc.volume = 1f
        }
    }

    fun toggleMute() {
        fadeJob?.cancel()
        localMuted = !localMuted
        _isMuted.value = localMuted
        controller?.volume = if (localMuted) 0f else 1f
    }

    fun resyncToRoomNow() {
        val mc = controller ?: return
        applyClockToPlayer(mc, forceSeek = true)
    }

    fun currentPositionSeconds(): Double =
        controller?.let { max(0.0, it.currentPosition / 1000.0) } ?: _positionSec.value

    private fun applyClockToPlayer(mc: MediaController, forceSeek: Boolean) {
        prepareJob?.cancel()
        val waitMs = clock.remainingPrepareMs()
        if (waitMs > 0L) {
            mc.pause()
            mc.seekTo(0L)
            prepareJob = scope.launch {
                delay(waitMs)
                if (!clock.isRoomPaused() && !localPaused) {
                    mc.play()
                }
            }
            return
        }

        val targetMs = (clock.currentRoomPositionSec() * 1000.0).toLong()
        if (forceSeek) {
            mc.seekTo(targetMs)
        }
        if (clock.isRoomPaused() || localPaused) {
            mc.pause()
        } else {
            mc.play()
        }
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.mediaItemCount > 0) {
                    _positionSec.value = max(0.0, mc.currentPosition / 1000.0)
                    val dur = mc.duration
                    if (dur > 0) _durationSec.value = dur / 1000.0
                }
                // 60ms 高频采样，为逐字歌词提供丝滑低延迟基准时钟
                delay(60L)
            }
        }
    }

    fun release() {
        tickJob?.cancel()
        prepareJob?.cancel()
        fadeJob?.cancel()
        controller?.release()
        controller = null
    }
}
