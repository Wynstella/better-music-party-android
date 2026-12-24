package com.wynstella.musicparty.ui.profile

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.wynstella.musicparty.ui.theme.ThemeAccentPresets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    state: RoomUiState,
    onRename: (String) -> Unit,
    onStartQr: () -> Unit,
    onDismissQr: () -> Unit,
    onSelectAccent: (String) -> Unit,
    onSetDarkMode: (Boolean?) -> Unit,
    onSetQuality: (AudioQuality) -> Unit,
    onToggleUsbExclusive: (Boolean) -> Unit,
    onOpenWebView: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var nickname by remember(state.currentUser?.name) { mutableStateOf(state.currentUser?.name.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Text("个人与外观设置", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(14.dp))

            // 昵称修改
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("房间昵称") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onRename(nickname) }) { Text("保存") }
            }

            Spacer(Modifier.height(18.dp))

            // 网易云绑定
            Text("网易云音乐账号", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (state.neteaseStatus.authenticated) {
                        "已绑定：${state.neteaseStatus.account ?: "网易云用户"}"
                    } else {
                        "未绑定（绑定后可日推、同步红心与读取歌单）"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onStartQr) {
                    Text(if (state.neteaseStatus.authenticated) "重新扫码" else "扫码登录")
                }
            }

            Spacer(Modifier.height(18.dp))

            // 主题预设色（无封面时的默认主题色，忠实还原 theme.tsx 6 色）
            Text("默认主题色（无封面回退）", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ThemeAccentPresets.forEach { preset ->
                    val selected = state.accentHex.equals(preset.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(preset.color)
                            .then(
                                if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { onSelectAccent(preset.hex) }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 深浅色模式
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.darkModeOverride == null,
                    onClick = { onSetDarkMode(null) },
                    label = { Text("跟随系统") }
                )
                FilterChip(
                    selected = state.darkModeOverride == false,
                    onClick = { onSetDarkMode(false) },
                    label = { Text("浅色") }
                )
                FilterChip(
                    selected = state.darkModeOverride == true,
                    onClick = { onSetDarkMode(true) },
                    label = { Text("深色") }
                )
            }

            Spacer(Modifier.height(16.dp))

            // Beta 3.0 听歌报告 & 画像（复用 WebView + 同步 Cookie，无需改服务端）
            Text("Beta 3.0 听歌档案", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onOpenWebView("/report", "听歌报告") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("打开听歌报告")
                }
                OutlinedButton(
                    onClick = { onOpenWebView("/portrait", "音乐画像") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("打开音乐画像")
                }
            }


            Spacer(Modifier.height(16.dp))

            // USB DAC（小尾巴）独占输出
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
                        onCheckedChange = onToggleUsbExclusive
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("首选音质", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(AudioQuality.HIGHER, AudioQuality.LOSSLESS, AudioQuality.HIRES).forEach { q ->
                    FilterChip(
                        selected = state.audioQuality == q,
                        onClick = { onSetQuality(q) },
                        label = { Text(q.label) }
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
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
            onDismissRequest = onDismissQr,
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
                    Text(
                        state.qrStatusMessage ?: "请截图或使用另一台设备扫码登录",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissQr) { Text("关闭") }
            }
        )
    }
}
