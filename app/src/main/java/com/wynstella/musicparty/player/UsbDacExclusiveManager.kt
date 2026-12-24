package com.wynstella.musicparty.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UsbDacState(
    val connected: Boolean = false,
    val deviceName: String = "",
    val exclusiveRequested: Boolean = false,
    val bitPerfectActive: Boolean = false,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val statusDetail: String = "未检测到 USB 小尾巴"
) {
    val compactBadge: String?
        get() = when {
            !connected -> null
            bitPerfectActive && sampleRateHz > 0 -> {
                val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}k" else "${"%.1f".format(sampleRateHz / 1000.0)}k"
                if (bitDepth > 0) "DAC $khz/${bitDepth}b" else "DAC $khz"
            }
            bitPerfectActive -> "DAC 独占"
            else -> "USB DAC"
        }
}

/**
 * USB DAC（小尾巴）独占 / Bit-Perfect 输出管理器：
 * - Android 14+ (API 34+)：通过系统原生 AudioManager.setPreferredMixerAttributes()
 *   协商 MIXER_BEHAVIOR_BIT_PERFECT，直接绕过 AudioFlinger 混音与 SRC 重采样，
 *   配合 ExoPlayer.setPreferredAudioDevice(usbDevice) 实现无损直通输出。
 * - Android 8–13 (API 26–33)：通过 UsbManager 识别 UAC 音频设备并申请 USB Host 权限，
 *   同时保持 ExoPlayer 定向输出至 USB 设备（如需低版本内核级 UAC2 独占，可在此接口接入 Oboe/libusb AudioSink）。
 */
class UsbDacExclusiveManager(private val context: Context) {

    companion object {
        private const val ACTION_USB_PERMISSION = "com.wynstella.musicparty.USB_DAC_PERMISSION"
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _state = MutableStateFlow(UsbDacState())
    val state: StateFlow<UsbDacState> = _state.asStateFlow()

    private var activeUsbAudioDevice: AudioDeviceInfo? = null
    private var exclusiveEnabled: Boolean = false
    private var lastTrackSampleRate: Int = 48_000
    private var lastTrackEncoding: Int = AudioFormat.ENCODING_PCM_24BIT_PACKED

    var onPreferredAudioDeviceChanged: ((AudioDeviceInfo?) -> Unit)? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_USB_PERMISSION) return
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted) {
                applyExclusivePolicy()
            } else {
                _state.value = _state.value.copy(
                    bitPerfectActive = false,
                    statusDetail = "未授予 USB 设备权限，已回退系统音频通道"
                )
            }
        }
    }

    fun start() {
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        ContextCompat.registerReceiver(
            context,
            usbPermissionReceiver,
            IntentFilter(ACTION_USB_PERMISSION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        refreshDevices()
    }

    fun stop() {
        clearBitPerfectAttributes()
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        runCatching { context.unregisterReceiver(usbPermissionReceiver) }
    }

    fun setExclusiveEnabled(enabled: Boolean) {
        exclusiveEnabled = enabled
        if (!enabled) {
            clearBitPerfectAttributes()
            onPreferredAudioDeviceChanged?.invoke(null)
            refreshDevices()
        } else {
            applyExclusivePolicy()
        }
    }

    fun onTrackFormatChanged(sampleRateHz: Int, pcmEncoding: Int) {
        if (sampleRateHz > 0) lastTrackSampleRate = sampleRateHz
        if (pcmEncoding != AudioFormat.ENCODING_INVALID) lastTrackEncoding = pcmEncoding
        if (exclusiveEnabled && activeUsbAudioDevice != null) {
            applyExclusivePolicy()
        }
    }

    private fun refreshDevices() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val usbOut = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        activeUsbAudioDevice = usbOut
        if (usbOut == null) {
            onPreferredAudioDeviceChanged?.invoke(null)
            _state.value = UsbDacState(
                connected = false,
                exclusiveRequested = exclusiveEnabled,
                statusDetail = "未检测到 USB 小尾巴"
            )
            return
        }

        val name = usbOut.productName?.toString()?.ifBlank { "USB Audio DAC" } ?: "USB Audio DAC"
        if (exclusiveEnabled) {
            applyExclusivePolicy()
        } else {
            _state.value = UsbDacState(
                connected = true,
                deviceName = name,
                exclusiveRequested = false,
                bitPerfectActive = false,
                sampleRateHz = usbOut.sampleRates.maxOrNull() ?: 0,
                statusDetail = "已连接 $name（系统混音模式）"
            )
        }
    }

    private fun applyExclusivePolicy() {
        val usbOut = activeUsbAudioDevice ?: return
        val name = usbOut.productName?.toString()?.ifBlank { "USB Audio DAC" } ?: "USB Audio DAC"
        onPreferredAudioDeviceChanged?.invoke(usbOut)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val mediaAttrs = PlatformAudioAttributes.Builder()
                .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val supported = runCatching {
                audioManager.getSupportedMixerAttributes(usbOut)
            }.getOrDefault(emptyList())

            val bitPerfectCandidates = supported.filter {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
            }

            // 优先匹配当前音轨采样率，否则选择设备支持的最高无损档位
            val chosen = bitPerfectCandidates.firstOrNull {
                it.format.sampleRate == lastTrackSampleRate
            } ?: bitPerfectCandidates.maxByOrNull { it.format.sampleRate }

            if (chosen != null) {
                val ok = runCatching {
                    audioManager.setPreferredMixerAttributes(mediaAttrs, usbOut, chosen)
                }.getOrDefault(false)

                val sr = chosen.format.sampleRate
                val bits = encodingToBitDepth(chosen.format.encoding)
                _state.value = UsbDacState(
                    connected = true,
                    deviceName = name,
                    exclusiveRequested = true,
                    bitPerfectActive = ok,
                    sampleRateHz = sr,
                    bitDepth = bits,
                    statusDetail = if (ok) {
                        "Bit-Perfect 独占直通中 · ${sr / 1000.0}kHz / ${bits}bit"
                    } else {
                        "小尾巴定向输出（当前通道被系统占用）"
                    }
                )
                return
            }
        }

        // Android 8–13 或 DAC 未上报 Bit-Perfect MixerAttributes：检测 UAC 权限并定向路由
        val uacDevice = findUsbAudioClassDevice()
        if (uacDevice != null && usbManager != null && !usbManager.hasPermission(uacDevice)) {
            val pi = PendingIntent.getBroadcast(
                context,
                0,
                Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            usbManager.requestPermission(uacDevice, pi)
        }

        val maxSr = usbOut.sampleRates.maxOrNull() ?: lastTrackSampleRate
        _state.value = UsbDacState(
            connected = true,
            deviceName = name,
            exclusiveRequested = true,
            bitPerfectActive = false,
            sampleRateHz = maxSr,
            bitDepth = 24,
            statusDetail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                "已定向输出至 $name（该设备未声明 Bit-Perfect 混音属性）"
            } else {
                "已定向输出至 $name（原生免 SRC 独占需 Android 14+）"
            }
        )
    }

    private fun clearBitPerfectAttributes() {
        val usbOut = activeUsbAudioDevice ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val mediaAttrs = PlatformAudioAttributes.Builder()
                .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            runCatching { audioManager.clearPreferredMixerAttributes(mediaAttrs, usbOut) }
        }
    }

    private fun findUsbAudioClassDevice(): UsbDevice? {
        val map = usbManager?.deviceList ?: return null
        return map.values.firstOrNull { dev ->
            dev.deviceClass == UsbConstants.USB_CLASS_AUDIO ||
                (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        }
    }

    private fun encodingToBitDepth(encoding: Int): Int = when (encoding) {
        AudioFormat.ENCODING_PCM_16BIT -> 16
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
        else -> 24
    }
}
