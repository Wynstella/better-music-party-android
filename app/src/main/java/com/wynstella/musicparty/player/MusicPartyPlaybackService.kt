package com.wynstella.musicparty.player

import android.content.Context
import android.media.AudioFormat
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.wynstella.musicparty.MusicPartyApp

/**
 * Media3 前台播放服务（含大缓冲防抖与后台网络/CPU保活锁）：
 * - 共享主 App 的 OkHttpClient + RoomCookieJar，确保 /musicproxy 音频流携带访客 Cookie
 * - 增大 DefaultLoadControl 预缓冲（min 15s / max 50s），抵抗穿透隧道与弱网波动
 * - 启用 C.WAKE_MODE_NETWORK + WifiLock，防止熄屏/后台时系统冻结音频流与 SignalR 长轮询
 * - 启用高精度 Float/PCM AudioSink 并联动 UsbDacExclusiveManager 实现 Android 14+ 小尾巴 Bit-Perfect 独占直通
 */
class MusicPartyPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as MusicPartyApp
        val dataSourceFactory = OkHttpDataSource.Factory(app.okHttpClient)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                50_000, // maxBufferMs
                1_200,  // bufferForPlaybackMs
                2_500   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        initLocks()

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateLocks(isPlaying)
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioFormat = tracks.groups
                    .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                    ?.getTrackFormat(0)
                if (audioFormat != null && audioFormat.sampleRate > 0) {
                    app.usbDacManager.onTrackFormatChanged(
                        sampleRateHz = audioFormat.sampleRate,
                        pcmEncoding = if (audioFormat.pcmEncoding != C.ENCODING_INVALID) {
                            audioFormat.pcmEncoding
                        } else {
                            AudioFormat.ENCODING_PCM_24BIT_PACKED
                        }
                    )
                }
            }
        })

        app.usbDacManager.onPreferredAudioDeviceChanged = { usbDevice ->
            exoPlayer.setPreferredAudioDevice(usbDevice)
        }

        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
    }

    @Suppress("DEPRECATION")
    private fun initLocks() {
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm?.createWifiLock(mode, "BetterMusicParty:WifiLock")?.apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BetterMusicParty:AudioWakeLock")?.apply {
                setReferenceCounted(false)
            }
        }
    }

    private fun updateLocks(active: Boolean) {
        runCatching {
            if (active) {
                if (wifiLock?.isHeld == false) wifiLock?.acquire()
                if (wakeLock?.isHeld == false) wakeLock?.acquire(4 * 60 * 60 * 1000L)
            } else {
                if (wifiLock?.isHeld == true) wifiLock?.release()
                if (wakeLock?.isHeld == true) wakeLock?.release()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        updateLocks(false)
        val app = application as? MusicPartyApp
        app?.usbDacManager?.onPreferredAudioDeviceChanged = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}
