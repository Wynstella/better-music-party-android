package com.wynstella.musicparty

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.connect.ConnectScreen
import com.wynstella.musicparty.ui.room.RoomScreen
import com.wynstella.musicparty.ui.theme.BetterMusicPartyTheme
import com.wynstella.musicparty.ui.webview.ReportWebViewScreen

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val vm: RoomViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val isDark = state.darkModeOverride ?: isSystemInDarkTheme()

            BetterMusicPartyTheme(
                darkThemeOverride = state.darkModeOverride,
                accentHex = state.accentHex,
                coverPalette = state.coverPalette
            ) {
                val activeWebPath = state.activeWebViewPath
                val activeBaseUrl = state.connectedBaseUrl
                when {
                    activeWebPath != null && activeBaseUrl != null -> {
                        ReportWebViewScreen(
                            baseUrl = activeBaseUrl,
                            path = activeWebPath,
                            title = state.activeWebViewTitle,
                            onClose = { vm.closeWebView() }
                        )
                    }

                    state.connectedBaseUrl == null -> {
                        ConnectScreen(
                            state = state,
                            isDark = isDark,
                            onConnect = { url, longPolling, trustSelfSigned -> vm.connectToRoom(url, longPolling, trustSelfSigned) },
                            onRemoveSaved = { vm.removeSavedRoom(it) }
                        )
                    }

                    else -> {
                        RoomScreen(
                            state = state,
                            isDark = isDark,
                            vm = vm
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从后台切回前台时立即探活并重连同步房间状态，避免长时间等待
        (application as? MusicPartyApp)?.hubClient?.wakeAndResyncNow("app_resume")
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
