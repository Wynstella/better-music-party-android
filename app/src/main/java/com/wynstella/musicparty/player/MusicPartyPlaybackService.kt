package com.wynstella.musicparty.player

import android.content.Context
import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.wynstella.musicparty.MusicPartyApp

/**
 * Media3 前台播放服务：
 * - 共享主 App 的 OkHttpClient + RoomCookieJar，确保 /musicproxy 音频流携带访客 Cookie
 * - 启用高精度 Float/PCM AudioSink 并联动 UsbDacExclusiveManager 实现 Android 14+ 小尾巴 Bit-Perfect 独占直通
 */
class MusicPartyPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as MusicPartyApp
        val dataSourceFactory = OkHttpDataSource.Factory(app.okHttpClient)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)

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
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // 实时监听音轨采样率并通知小尾巴管理器协商 Bit-Perfect
        exoPlayer.addListener(object : Player.Listener {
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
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
