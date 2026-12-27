package com.wynstella.musicparty.ui.profile

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wynstella.musicparty.core.model.AudioQuality
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.theme.ThemeAccentPresets
import com.wynstella.musicparty.ui.components.EditorialPageHeader
import com.wynstella.musicparty.ui.components.GlassPillTabs
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun SettingsPage(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel,
    onOpenWebView: (String, String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0:连接与保活 1:外观与歌词 2:音频与小尾巴 3:房间与续播 4:账号绑定 5:报告与画像
    var nicknameDraft by remember(state.currentUser?.name) { mutableStateOf(state.currentUser?.name.orEmpty()) }
    var bindService by remember { mutableStateOf("Bilibili") }
    var bindKeyword by remember { mutableStateOf("") }

    val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.34f else 0.56f)
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val ignoringBatteryOpt = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        val selfUid = state.currentUser?.id
        val selfListeningSec = remember(state.onlineUsers, selfUid) {
            if (selfUid.isNullOrBlank()) null
            else state.onlineUsers.find { m ->
                m.id == selfUid || m.sessionIds?.contains(selfUid) == true
            }?.listeningSeconds
        }
        val settingsSubtitle = remember(state.currentUser?.name, selfListeningSec) {
            val name = state.currentUser?.name?.takeIf { it.isNotBlank() } ?: "访客"
            val sec = selfListeningSec ?: 0L
            if (sec >= 60L) {
                val hrs = sec / 3600L
                val mins = (sec % 3600L) / 60L
                val dur = if (hrs > 0L) "${hrs} 小时 ${mins} 分钟" else "${mins} 分钟"
                "$name · 累计听歌 $dur"
            } else {
                name
            }
        }
        EditorialPageHeader(title = "设置", subtitle = settingsSubtitle)

        GlassPillTabs(
            tabs = listOf(
                0 to "连接与保活",
                1 to "外观与歌词",
                2 to "音频与小尾巴",
                3 to "房间续播",
                4 to "账号绑定",
                5 to "报告与画像"
            ),
            selectedId = activeTab,
            isDark = isDark,
            onSelect = { activeTab = it }
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (activeTab) {
                // 0: 连接与后台保活
                0 -> {
                    item {
                        SettingsCard(cardBg) {
                            Text("后台防断连与瞬时恢复", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Text(
                                text = when {
                                    state.isHubConnected -> "当前状态：房间实时已连接"
                                    state.isReconnecting -> "当前状态：正在极速重连…"
                                    else -> "当前状态：连接中断"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.isHubConnected) Color(0xFF2ED573) else MaterialTheme.colorScheme.error
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FilledTonalButton(
                                    onClick = { vm.manualReconnectNow() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("立即重连同步")
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (ignoringBatteryOpt) "已关闭电池优化（推荐）" else "建议关闭电池优化以防熄屏断连",
                                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                    Text(
                                        "国产系统（澎湃/ColorOS/OriginOS/HarmonyOS）熄屏后可能冻结后台网络，将本应用设为“无限制”可保持长连接不断。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!ignoringBatteryOpt) {
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    val intent = Intent(
                                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                    context.startActivity(intent)
                                                }
                                            }
                                        ) {
                                            Text("一键设为后台无限制")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SettingsCard(cardBg) {
                            Text("我的昵称", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = nicknameDraft,
                                    onValueChange = { nicknameDraft = it },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(onClick = { vm.renameUser(nicknameDraft) }) {
                                    Text("保存")
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = { vm.disconnectRoom() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("退出并切换听歌房")
                            }
                        }
                    }
                }

                // 1: 外观、昼夜与歌词
                1 -> {
                    item {
                        SettingsCard(cardBg) {
                            Text("昼夜模式", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = state.darkModeOverride == null, onClick = { vm.setDarkModeOverride(null) }, label = { Text("跟随系统") })
                                FilterChip(selected = state.darkModeOverride == false, onClick = { vm.setDarkModeOverride(false) }, label = { Text("白天模式") })
                                FilterChip(selected = state.darkModeOverride == true, onClick = { vm.setDarkModeOverride(true) }, label = { Text("黑夜模式") })
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("主题色预设（无封面回退）", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 14.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ThemeAccentPresets.forEach { preset ->
                                    val selected = state.accentHex.equals(preset.hex, ignoreCase = true)
                                    val c = Color(android.graphics.Color.parseColor(preset.hex))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 2.5.dp else 0.dp,
                                                color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { vm.selectAccentPreset(preset.hex) }
                                    ) {
                                        if (selected) Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val dp = state.displayPrefs
                        SettingsCard(cardBg) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("动态背景参数", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                                TextButton(onClick = { vm.resetBackgroundPrefs() }) { Text("重置") }
                            }
                            Text("背景氛围强度：${(dp.backgroundIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = dp.backgroundIntensity,
                                onValueChange = { v -> vm.updateDisplayPrefs { it.copy(backgroundIntensity = v) } },
                                valueRange = 0f..1.4f
                            )
                            Text("流光移动速度：${"%.2f".format(dp.backgroundSpeed)}x", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = dp.backgroundSpeed,
                                onValueChange = { v -> vm.updateDisplayPrefs { it.copy(backgroundSpeed = v) } },
                                valueRange = 0f..2.0f
                            )
                        }
                    }

                    item {
                        val dp = state.displayPrefs
                        SettingsCard(cardBg) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("歌词显示与同步", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                                TextButton(onClick = { vm.resetLyricPrefs() }) { Text("重置") }
                            }
                            Text("歌词字号倍率：${"%.2f".format(dp.lyricSize)}x", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = dp.lyricSize,
                                onValueChange = { v -> vm.updateDisplayPrefs { it.copy(lyricSize = v) } },
                                valueRange = 0.8f..1.5f
                            )
                            Text("歌词时间轴偏移：${"%+.1f".format(dp.lyricOffsetSec)}s", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = dp.lyricOffsetSec,
                                onValueChange = { v -> vm.updateDisplayPrefs { it.copy(lyricOffsetSec = v) } },
                                valueRange = -3f..3f
                            )
                            ToggleRow("显示原文歌词", dp.showOriginal) { c -> vm.updateDisplayPrefs { it.copy(showOriginal = c) } }
                            ToggleRow("显示翻译歌词", dp.showTranslation) { c -> vm.updateDisplayPrefs { it.copy(showTranslation = c) } }
                            ToggleRow("显示罗马音", dp.showRoman) { c -> vm.updateDisplayPrefs { it.copy(showRoman = c) } }
                        }
                    }
                }

                // 2: 音频与小尾巴
                2 -> {
                    item {
                        SettingsCard(cardBg) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Usb, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("USB DAC 小尾巴独占输出", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            }
                            ToggleRow("开启独占直通（Android 14+ Bit-Perfect）", state.usbDacState.exclusiveRequested) {
                                vm.setUsbDacExclusive(it)
                            }
                            Text(
                                text = state.usbDacState.statusDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item {
                        SettingsCard(cardBg) {
                            Text("首选播放音质", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioQuality.entries.forEach { q ->
                                    FilterChip(
                                        selected = state.audioQuality == q,
                                        onClick = { vm.setAudioQuality(q) },
                                        label = { Text(q.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3: 房间与续播
                3 -> {
                    item {
                        val ap = state.autoPlayState
                        SettingsCard(cardBg) {
                            Text("房间自动续播与淡入淡出", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            ToggleRow("开启队列播完自动续播", ap.enabled) {
                                vm.updateAutoPlay(enabled = it, radio = ap.radio, fade = ap.fade)
                            }
                            ToggleRow("私人漫游模式", ap.radio) {
                                vm.updateAutoPlay(enabled = ap.enabled, radio = it, fade = ap.fade)
                            }
                            Text("切歌无缝淡入淡出：${ap.fade} 秒", style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = ap.fade.toFloat(),
                                onValueChange = { v -> vm.updateAutoPlay(enabled = ap.enabled, radio = ap.radio, fade = v.roundToInt()) },
                                valueRange = 0f..12f,
                                steps = 11
                            )
                        }
                    }
                }

                // 4: 多平台账号绑定
                4 -> {
                    item {
                        SettingsCard(cardBg) {
                            Text("网易云音乐账号", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Text(
                                text = if (state.neteaseStatus.authenticated) {
                                    "已登录：${state.neteaseStatus.account ?: "网易云账号"}"
                                } else {
                                    "未登录（登录后可使用日推、历史日推、红心同步与歌单）"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilledTonalButton(onClick = { vm.startNeteaseQrLogin() }) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.neteaseStatus.authenticated) "重新扫码登录" else "扫码登录网易云")
                            }
                            if (state.neteaseStatus.authenticated) {
                                ToggleRow(
                                    label = "听歌记录同步至网易云打卡",
                                    checked = state.neteaseStatus.syncEnabled == true
                                ) {
                                    vm.setNeteaseListeningSync(it)
                                }
                            }
                        }
                    }

                    item {
                        SettingsCard(cardBg) {
                            Text("Bilibili / QQ音乐 公开歌单绑定", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            if (state.bindInfo.isNotEmpty()) {
                                state.bindInfo.forEach { (svc, uid) ->
                                    Text("已绑定 $svc：$uid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Bilibili", "QQMusic", "NeteaseCloudMusic").forEach { svc ->
                                    FilterChip(
                                        selected = bindService == svc,
                                        onClick = { bindService = svc },
                                        label = { Text(svc) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = bindKeyword,
                                    onValueChange = { bindKeyword = it },
                                    placeholder = { Text("输入昵称或 UID…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(onClick = { vm.searchPlatformUsers(bindService, bindKeyword) }) {
                                    Icon(Icons.Rounded.Search, contentDescription = "搜索")
                                }
                            }
                            state.platformSearchResults.forEach { user ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.name, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                                            Text(user.identifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { vm.bindPlatformAccount(bindService, user.identifier) }) {
                                            Text("绑定")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5: 报告与音乐画像（原生数据预览 + 网页端完整沉浸长报告）
                5 -> {
                    item {
                        val cal = remember { Calendar.getInstance() }
                        val year = cal.get(Calendar.YEAR)
                        val month = "%04d-%02d".format(year, cal.get(Calendar.MONTH) + 1)
                        var reportPeriod by remember { mutableStateOf("$year") }

                        LaunchedEffect(reportPeriod) {
                            vm.loadListeningReport(reportPeriod)
                        }

                        SettingsCard(cardBg) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("听歌数据概览", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = reportPeriod == "$year",
                                        onClick = { reportPeriod = "$year" },
                                        label = { Text("年度", fontSize = 12.sp) }
                                    )
                                    FilterChip(
                                        selected = reportPeriod == month,
                                        onClick = { reportPeriod = month },
                                        label = { Text("本月", fontSize = 12.sp) }
                                    )
                                }
                            }

                            val rep = state.listeningReport
                            if (state.isReportLoading && rep == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                }
                            } else if (rep != null) {
                                val hours = rep.seconds / 3600.0
                                Text(
                                    text = "累计同频聆听：${"%.1f".format(hours)} 小时",
                                    fontFamily = MusicPartyFonts.displaySerifBold,
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (rep.artists.isNotEmpty()) {
                                    Text(
                                        text = "常听歌手：${rep.artists.take(3).joinToString(" · ") { it.name }}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (rep.orders.isNotEmpty()) {
                                    Text(
                                        text = "最常点播：${rep.orders.take(3).joinToString(" · ") { it.name }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (rep.partners.isNotEmpty()) {
                                    Text(
                                        text = "默契听友：${rep.partners.take(3).joinToString(" · ") { it.name }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Text(
                                    "暂无该时段听歌统计，多听几首后即可生成。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        val cal = remember { Calendar.getInstance() }
                        val year = cal.get(Calendar.YEAR)
                        val month = "%04d-%02d".format(year, cal.get(Calendar.MONTH) + 1)
                        SettingsCard(cardBg) {
                            Text("完整沉浸式网页报告与画像", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.5.sp)
                            Text(
                                "自动同步当前房间访客 Cookie，完整呈现服务端 Beta 3.0 动效报告页。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onOpenWebView("/report/$year", "$year 年度听歌报告") },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("查看 $year 年度听歌报告") }
                            FilledTonalButton(
                                onClick = { onOpenWebView("/report/$month", "$month 月度听歌报告") },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("查看 $month 月度听歌报告") }
                            OutlinedButton(
                                onClick = { onOpenWebView("/portrait", "我的音乐画像") },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("打开音乐画像") }
                        }
                    }
                }
            }
        }
    }

    // 网易云扫码弹窗
    if (!state.qrBase64Image.isNullOrBlank()) {
        val qrBitmap = remember(state.qrBase64Image) {
            runCatching {
                val raw = state.qrBase64Image.substringAfter("base64,", state.qrBase64Image)
                val bytes = Base64.decode(raw, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { vm.dismissQrDialog() },
            title = { Text("网易云扫码登录", fontFamily = MusicPartyFonts.displaySerifBold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (qrBitmap != null) {
                        Image(bitmap = qrBitmap, contentDescription = "QR", modifier = Modifier.size(210.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(state.qrStatusMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.dismissQrDialog() }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    bg: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
