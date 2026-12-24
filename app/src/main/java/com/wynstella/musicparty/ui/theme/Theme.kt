package com.wynstella.musicparty.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AccentPreset(
    val name: String,
    val hex: String,
    val color: Color
)

val ThemeAccentPresets = listOf(
    AccentPreset("松石绿", "#24997a", Color(0xFF24997A)),
    AccentPreset("海盐蓝", "#2788d8", Color(0xFF2788D8)),
    AccentPreset("鸢尾紫", "#7e5ad8", Color(0xFF7E5AD8)),
    AccentPreset("落日橘", "#df6a26", Color(0xFFDF6A26)),
    AccentPreset("玫瑰粉", "#d8487d", Color(0xFFD8487D)),
    AccentPreset("石墨灰", "#566e87", Color(0xFF566E87))
)

val LocalCoverPalette = staticCompositionLocalOf {
    CoverColorExtractor.fromAccentHex("#24997a")
}

@Composable
fun BetterMusicPartyTheme(
    darkThemeOverride: Boolean? = null,
    accentHex: String = "#24997a",
    coverPalette: CoverScenePalette? = null,
    content: @Composable () -> Unit
) {
    val isDark = darkThemeOverride ?: isSystemInDarkTheme()
    val effectivePalette = coverPalette ?: CoverColorExtractor.fromAccentHex(accentHex)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = effectivePalette.glow,
            onPrimary = effectivePalette.ink,
            secondary = effectivePalette.dark.getOrElse(1) { effectivePalette.glow },
            background = effectivePalette.dark.getOrElse(0) { Color(0xFF14181A) },
            surface = Color(0xFF1A1E21),
            surfaceVariant = Color(0xFF262C31),
            onBackground = Color(0xFFF3F5F7),
            onSurface = Color(0xFFF3F5F7),
            onSurfaceVariant = Color(0xFFB7C0C8)
        )
    } else {
        lightColorScheme(
            primary = effectivePalette.ink,
            onPrimary = Color.White,
            secondary = effectivePalette.glow,
            background = effectivePalette.light.getOrElse(2) { Color(0xFFF7F8F7) },
            surface = Color(0xFFFCFDFC),
            surfaceVariant = Color(0xFFEEF2F1),
            onBackground = Color(0xFF191D20),
            onSurface = Color(0xFF191D20),
            onSurfaceVariant = Color(0xFF556068)
        )
    }

    CompositionLocalProvider(LocalCoverPalette provides effectivePalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MusicPartyFonts.buildTypography(),
            content = content
        )
    }
}
