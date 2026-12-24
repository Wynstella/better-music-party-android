package com.wynstella.musicparty.ui.profile

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.wynstella.musicparty.core.model.AudioQuality
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.theme.ThemeAccentPresets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val SETTINGS_TABS = listOf("外观与背景", "歌词", "播放与音频", "房间管理", "账号与歌单", "一起听报告")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    state: RoomUiState,
    vm: RoomViewModel,
    onOpenWebView: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var nickname by remember(state.currentUser?.name) { mutableStateOf(state.currentUser?.name.orEmpty()) }
    var customHex by remember(state.accentHex) { mutableStateOf(state.accentHex) }
    val currentMonth = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 3) vm.loadAutoPlay()
        if (selectedTab == 5 && state.listeningReport == null) vm.loadListeningReport(currentMonth)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Text("账号与设置", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))

            // 完整分类横向切换栏（对齐原项目 SettingsWindow）
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                SETTINGS_TABS.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    // 0. 外观与背景（白天/黑夜模式 + 主题色 + 动态背景强度/流速/毛玻璃/动态封面）
                    0 -> {
                        Text("外观模式", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.darkModeOverride == false,
                                onClick = { vm.setDarkModeOverride(false) },
                                label = { Text("白天浅色") }
                            )
                            FilterChip(
                                selected = state.darkModeOverride == true,
                                onClick = { vm.setDarkModeOverride(true) },
                                label = { Text("黑夜深色") }
                            )
                            FilterChip(
                                selected = state.darkModeOverride == null,
                                onClick = { vm.setDarkModeOverride(null) },
                                label = { Text("跟随系统") }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("主题色（无封面回退）", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { vm.selectAccentPreset("#24997a") }) { Text("恢复默认") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ThemeAccentPresets.forEach { preset ->
                                val selected = state.accentHex.equals(preset.hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .then(
                                            if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { vm.selectAccentPreset(preset.hex) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customHex,
                                onValueChange = { customHex = it },
                                label = { Text("自定义 HEX") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = {
                                if (Regex("^#[0-9a-fA-F]{6}$").matches(customHex.trim())) {
                                    vm.selectAccentPreset(customHex.trim())
                                }
                            }) { Text("应用") }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("动态柔雾背景", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { vm.resetBackgroundPrefs() }) { Text("重置背景") }
                        }

                        LabeledSlider(
                            label = "背景浓度",
                            valueText = "${(state.displayPrefs.backgroundIntensity * 100).roundToInt()}%",
                            value = state.displayPrefs.backgroundIntensity,
                            range = 0f..1.5f,
                            onValueChange = { v -> vm.updateDisplayPrefs { it.copy(backgroundIntensity = v) } }
                        )
                        LabeledSlider(
                            label = "背景流动速度",
                            valueText = "${"%.1f".format(state.displayPrefs.backgroundSpeed)}x",
                            value = state.displayPrefs.backgroundSpeed,
                            range = 0f..2.0f,
                            onValueChange = { v -> vm.updateDisplayPrefs { it.copy(backgroundSpeed = v) } }
                        )
                        LabeledSlider(
                            label = "玻璃模糊度",
                            valueText = "${(state.displayPrefs.glassBlur * 100).roundToInt()}%",
                            value = state.displayPrefs.glassBlur,
                            range = 0f..2.0f,
                            onValueChange = { v -> vm.updateDisplayPrefs { it.copy(glassBlur = v) } }
                        )
                        LabeledSwitch("动态封面动效", state.displayPrefs.animatedCover) { v ->
                            vm.updateDisplayPrefs { it.copy(animatedCover = v) }
                        }
                        LabeledSwitch("节拍氛围律动", state.displayPrefs.reactive) { v ->
                            vm.updateDisplayPrefs { it.copy(reactive = v) }
                        }
                    }

                    // 1. 歌词设置（对齐 displayprefs.tsx LyricSettings）
                    1 -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("歌词显示", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { vm.resetLyricPrefs() }) { Text("恢复默认") }
                        }

                        LabeledSlider(
                            label = "歌词字号",
                            valueText = "${(state.displayPrefs.lyricSize * 100).roundToInt()}%",
                            value = state.displayPrefs.lyricSize,
                            range = 0.75f..1.5f,
                            onValueChange = { v -> vm.updateDisplayPrefs { it.copy(lyricSize = v) } }
                        )

                        LabeledSwitch("显示原文歌词", state.displayPrefs.showOriginal) { v ->
                            vm.updateDisplayPrefs { it.copy(showOriginal = v) }
                        }
                        LabeledSwitch("显示中文翻译", state.displayPrefs.showTranslation) { v ->
                            vm.updateDisplayPrefs { it.copy(showTranslation = v) }
                        }
                        LabeledSwitch("显示罗马音", state.displayPrefs.showRoman) { v ->
                            vm.updateDisplayPrefs { it.copy(showRoman = v) }
                        }

                        val offset = state.displayPrefs.lyricOffsetSec
                        val offsetLabel = when {
                            offset == 0f -> "0.0 秒"
                            offset > 0f -> "提前 ${"%.1f".format(offset)} 秒"
                            else -> "延后 ${"%.1f".format(-offset)} 秒"
                        }
                        LabeledSlider(
                            label = "歌词时间偏移",
                            valueText = offsetLabel,
                            value = offset,
                            range = -5f..5f,
                            onValueChange = { v ->
                                val snapped = (v * 10f).roundToInt() / 10f
                                vm.updateDisplayPrefs { it.copy(lyricOffsetSec = snapped) }
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(-0.5f, -0.1f, 0.1f, 0.5f).forEach { delta ->
                                OutlinedButton(
                                    onClick = {
                                        val next = ((offset + delta).coerceIn(-5f, 5f) * 10f).roundToInt() / 10f
                                        vm.updateDisplayPrefs { it.copy(lyricOffsetSec = next) }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (delta > 0) "+${delta}s" else "${delta}s", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    // 2. 播放与音频（音质 + 小尾巴 USB DAC 独占 + 音量均衡 + 波形）
                    2 -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("小尾巴 USB 独占输出", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = state.usbDacState.statusDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Switch(
                                    checked = state.usbDacState.exclusiveRequested,
                                    onCheckedChange = { vm.setUsbDacExclusive(it) }
                                )
                            }
                        }

                        Text("首选音质", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            AudioQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = state.audioQuality == q,
                                    onClick = { vm.setAudioQuality(q) },
                                    label = { Text(q.label) }
                                )
                            }
                        }

                        LabeledSwitch("音量响度均衡", state.displayPrefs.leveling) { v ->
                            vm.updateDisplayPrefs { it.copy(leveling = v) }
                        }
                        LabeledSwitch("显示音频波形", state.displayPrefs.waveform) { v ->
                            vm.updateDisplayPrefs { it.copy(waveform = v) }
                        }
                    }

                    // 3. 房间管理（直连后端 /api/autoplay：自动续播 / 房间电台 / 交叉淡化）
                    3 -> {
                        val ap = state.autoPlayState
                        LabeledSwitch("空队列自动续播", ap.enabled) { enabled ->
                            vm.updateAutoPlay(enabled, ap.radio, ap.fade)
                        }
                        if (ap.enabled) {
                            Text("续播模式", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !ap.radio,
                                    onClick = { vm.updateAutoPlay(true, false, ap.fade) },
                                    label = { Text("相似续播") }
                                )
                                FilterChip(
                                    selected = ap.radio,
                                    onClick = { vm.updateAutoPlay(true, true, ap.fade) },
                                    label = { Text("房间电台") }
                                )
                            }
                        }
                        LabeledSlider(
                            label = "全房间交叉淡化",
                            valueText = if (ap.fade == 0) "关闭" else "${ap.fade} 秒",
                            value = ap.fade.toFloat(),
                            range = 0f..8f,
                            onValueChange = { v ->
                                vm.updateAutoPlay(ap.enabled, ap.radio, v.roundToInt())
                            }
                        )
                    }

                    // 4. 账号与歌单（昵称 + 网易云扫码登录）
                    4 -> {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = nickname,
                                onValueChange = { nickname = it },
                                label = { Text("房间昵称") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { vm.renameUser(nickname) }) { Text("保存") }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("网易云音乐账号", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (state.neteaseStatus.authenticated) {
                                            "已绑定：${state.neteaseStatus.account ?: "网易云用户"}"
                                        } else {
                                            "绑定后可拉取日推、同步红心与歌单"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = { vm.startNeteaseQrLogin() }) {
                                    Text(if (state.neteaseStatus.authenticated) "重绑" else "扫码登录")
                                }
                            }
                        }
                    }

                    // 5. 一起听报告（原生读取 /api/reports/{period} + 完整 WebView）
                    5 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onOpenWebView("/report", "听歌报告") },
                                modifier = Modifier.weight(1f)
                            ) { Text("完整听歌报告") }
                            OutlinedButton(
                                onClick = { onOpenWebView("/portrait", "音乐画像") },
                                modifier = Modifier.weight(1f)
                            ) { Text("音乐画像") }
                        }

                        if (state.isReportLoading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        } else {
                            val rep = state.listeningReport
                            if (rep != null) {
                                val mins = (rep.seconds / 60).toInt()
                                Text("$currentMonth 累计聆听 ${mins / 60} 小时 ${mins % 60} 分", style = MaterialTheme.typography.titleMedium)
                                if (rep.orders.isNotEmpty()) {
                                    Text("房间点歌排行", style = MaterialTheme.typography.labelLarge)
                                    rep.orders.take(5).forEachIndexed { idx, row ->
                                        Text("${idx + 1}. ${row.name} (${row.value.toInt()} 次)", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            } else {
                                Text("点击上方按钮可查看完整听歌报告与音乐画像。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (!state.qrBase64Image.isNullOrBlank()) {
        val qrBitmap = remember(state.qrBase64Image) {
            runCatching {
                val clean = state.qrBase64Image.substringAfter("base64,", state.qrBase64Image)
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { vm.dismissQrDialog() },
            title = { Text("网易云扫码登录") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "登录二维码",
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(state.qrStatusMessage ?: "请使用网易云音乐扫码确认", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.dismissQrDialog() }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun LabeledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
