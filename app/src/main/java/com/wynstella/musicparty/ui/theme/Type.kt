package com.wynstella.musicparty.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFontFamily
import android.graphics.fonts.FontStyle
import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 严格对齐原项目 globals.css & monet-lyrics.css 字体规范：
 * - displaySerif (--font-display)：Bodoni Moda -> Shippori Mincho -> Noto Serif SC
 *   仅用于标题、歌名、品牌标题（heading）
 * - uiSans (--font-ui)：Outfit -> Noto Sans SC
 *   用于界面正文、按钮、列表、时间轴，以及歌词（--lyric-font: var(--font-ui)）
 *
 * 在 Android 10+ (API 29+) 上使用 CustomFallbackBuilder 构建真正的多语种回退链，
 * 避免把不同语种字体塞进同一 Compose FontFamily 导致同字重冲突或中文不生效。
 */
object MusicPartyFonts {

    var displaySerif: FontFamily = FontFamily.Serif
        private set

    var uiSans: FontFamily = FontFamily.SansSerif
        private set

    fun initialize(context: Context) {
        val am = context.assets
        val existing = runCatching { am.list("fonts")?.toSet().orEmpty() }.getOrDefault(emptySet())
        if (existing.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            buildFallbackTypeface(
                am = am,
                filesInPriorityOrder = listOf(
                    "BodoniModa-Regular.ttf",
                    "ShipporiMincho-Medium.ttf",
                    "ShipporiMincho-Bold.ttf",
                    "NotoSerifSC-Regular.ttf"
                ).filter { it in existing },
                systemFallback = "serif"
            )?.let { displaySerif = FontFamily(it) }

            buildFallbackTypeface(
                am = am,
                filesInPriorityOrder = listOf(
                    "Outfit-Regular.ttf",
                    "NotoSansSC-Regular.ttf"
                ).filter { it in existing },
                systemFallback = "sans-serif"
            )?.let { uiSans = FontFamily(it) }
        } else {
            // API 26-28 fallback
            if ("BodoniModa-Regular.ttf" in existing) {
                displaySerif = FontFamily(Font("fonts/BodoniModa-Regular.ttf", am, FontWeight.Normal))
            }
            if ("Outfit-Regular.ttf" in existing) {
                uiSans = FontFamily(Font("fonts/Outfit-Regular.ttf", am, FontWeight.Normal))
            }
        }
    }

    private fun buildFallbackTypeface(
        am: android.content.res.AssetManager,
        filesInPriorityOrder: List<String>,
        systemFallback: String
    ): Typeface? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || filesInPriorityOrder.isEmpty()) return null
        return runCatching {
            val families = filesInPriorityOrder.mapNotNull { file ->
                runCatching {
                    val f = PlatformFont.Builder(am, "fonts/$file").build()
                    PlatformFontFamily.Builder(f).build()
                }.getOrNull()
            }
            if (families.isEmpty()) return null
            val builder = Typeface.CustomFallbackBuilder(families.first())
            for (i in 1 until families.size) {
                builder.addCustomFallback(families[i])
            }
            builder.setSystemFallback(systemFallback)
            builder.build()
        }.getOrNull()
    }

    fun buildTypography(): Typography = Typography(
        displayLarge = TextStyle(
            fontFamily = displaySerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.4).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displaySerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.2).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displaySerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 28.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displaySerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 25.sp
        ),
        titleMedium = TextStyle(
            fontFamily = uiSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.5.sp,
            lineHeight = 22.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = uiSans,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = uiSans,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = 20.sp
        ),
        labelLarge = TextStyle(
            fontFamily = uiSans,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelSmall = TextStyle(
            fontFamily = uiSans,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
