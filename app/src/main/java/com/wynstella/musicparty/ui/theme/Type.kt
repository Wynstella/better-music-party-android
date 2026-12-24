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
 * 严格对齐原项目 globals.css & monet-lyrics.css 字体规范，并完整支持可变字体 (VF) 粗体轴：
 * - displaySerif / displaySerifBold (--font-display)：Bodoni Moda VF -> Shippori Mincho -> Noto Serif SC
 *   用于歌名、专辑名、作者名、页面标题（heading）
 * - uiSans / uiSansSemiBold / uiSansBold (--font-ui)：Outfit VF -> Noto Sans SC
 *   用于界面正文、按钮、列表与歌词（--lyric-font: var(--font-ui)）
 *
 * 注意：Compose 将单个 android.graphics.Typeface 包装为 FontFamily(tf) 时不会自动合成 Bold，
 * 因此通过 PlatformFont.Builder.setFontVariationSettings("'wght' 700") + Typeface.create(..., 700, false)
 * 分别构造 Regular / SemiBold / Bold 多语种回退字族，确保标题与歌词真正加粗！
 */
object MusicPartyFonts {

    var displaySerif: FontFamily = FontFamily.Serif
        private set

    var displaySerifBold: FontFamily = FontFamily.Serif
        private set

    var uiSans: FontFamily = FontFamily.SansSerif
        private set

    var uiSansSemiBold: FontFamily = FontFamily.SansSerif
        private set

    var uiSansBold: FontFamily = FontFamily.SansSerif
        private set

    fun initialize(context: Context) {
        val am = context.assets
        val existing = runCatching { am.list("fonts")?.toSet().orEmpty() }.getOrDefault(emptySet())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && existing.isNotEmpty()) {
            // Display Serif Regular/Medium (500)
            buildFallbackTypeface(
                am = am,
                specs = listOf(
                    FontAssetSpec("BodoniModa-Regular.ttf", 500, isVariable = true),
                    FontAssetSpec("ShipporiMincho-Medium.ttf", 500, isVariable = false),
                    FontAssetSpec("NotoSerifSC-Regular.ttf", 500, isVariable = false)
                ).filter { it.file in existing },
                systemFallback = "serif",
                targetWeight = 500
            )?.let { displaySerif = FontFamily(it) }

            // Display Serif Bold (700) — 用于主舞台歌名与各级大标题
            buildFallbackTypeface(
                am = am,
                specs = listOf(
                    FontAssetSpec("BodoniModa-Regular.ttf", 700, isVariable = true),
                    FontAssetSpec("ShipporiMincho-Bold.ttf", 700, isVariable = false),
                    FontAssetSpec("ShipporiMincho-Medium.ttf", 700, isVariable = false),
                    FontAssetSpec("NotoSerifSC-Bold.ttf", 700, isVariable = false),
                    FontAssetSpec("NotoSerifSC-Regular.ttf", 700, isVariable = false)
                ).filter { it.file in existing },
                systemFallback = "serif",
                targetWeight = 700
            )?.let { displaySerifBold = FontFamily(it) }

            // UI Sans Regular (400)
            buildFallbackTypeface(
                am = am,
                specs = listOf(
                    FontAssetSpec("Outfit-Regular.ttf", 400, isVariable = true),
                    FontAssetSpec("NotoSansSC-Regular.ttf", 400, isVariable = false)
                ).filter { it.file in existing },
                systemFallback = "sans-serif",
                targetWeight = 400
            )?.let { uiSans = FontFamily(it) }

            // UI Sans SemiBold (600) — 用于次级歌词、按钮、标签
            buildFallbackTypeface(
                am = am,
                specs = listOf(
                    FontAssetSpec("Outfit-Regular.ttf", 600, isVariable = true),
                    FontAssetSpec("NotoSansSC-Bold.ttf", 600, isVariable = false),
                    FontAssetSpec("NotoSansSC-Regular.ttf", 600, isVariable = false)
                ).filter { it.file in existing },
                systemFallback = "sans-serif",
                targetWeight = 600
            )?.let { uiSansSemiBold = FontFamily(it) }

            // UI Sans Bold (700) — 用于高亮歌词与强调数字
            buildFallbackTypeface(
                am = am,
                specs = listOf(
                    FontAssetSpec("Outfit-Regular.ttf", 700, isVariable = true),
                    FontAssetSpec("NotoSansSC-Bold.ttf", 700, isVariable = false),
                    FontAssetSpec("NotoSansSC-Regular.ttf", 700, isVariable = false)
                ).filter { it.file in existing },
                systemFallback = "sans-serif",
                targetWeight = 700
            )?.let { uiSansBold = FontFamily(it) }
        } else if (existing.isNotEmpty()) {
            // API 26-28 fallback
            if ("BodoniModa-Regular.ttf" in existing) {
                val ff = FontFamily(Font("fonts/BodoniModa-Regular.ttf", am, FontWeight.Normal))
                displaySerif = ff
                displaySerifBold = ff
            }
            if ("Outfit-Regular.ttf" in existing) {
                val ff = FontFamily(Font("fonts/Outfit-Regular.ttf", am, FontWeight.Normal))
                uiSans = ff
                uiSansSemiBold = ff
                uiSansBold = ff
            }
        }
    }

    private data class FontAssetSpec(
        val file: String,
        val weight: Int,
        val isVariable: Boolean
    )

    private fun buildFallbackTypeface(
        am: android.content.res.AssetManager,
        specs: List<FontAssetSpec>,
        systemFallback: String,
        targetWeight: Int
    ): Typeface? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || specs.isEmpty()) return null
        return runCatching {
            val families = specs.mapNotNull { spec ->
                runCatching {
                    val b = PlatformFont.Builder(am, "fonts/${spec.file}")
                        .setWeight(spec.weight)
                        .setSlant(FontStyle.FONT_SLANT_UPRIGHT)
                    if (spec.isVariable) {
                        b.setFontVariationSettings("'wght' ${spec.weight}")
                    }
                    PlatformFontFamily.Builder(b.build()).build()
                }.getOrNull()
            }
            if (families.isEmpty()) return null
            val builder = Typeface.CustomFallbackBuilder(families.first())
                .setStyle(FontStyle(targetWeight, FontStyle.FONT_SLANT_UPRIGHT))
            for (i in 1 until families.size) {
                builder.addCustomFallback(families[i])
            }
            builder.setSystemFallback(systemFallback)
            val built = builder.build()
            if (targetWeight >= 600) {
                Typeface.create(built, targetWeight, false)
            } else {
                built
            }
        }.getOrNull()
    }

    fun buildTypography(): Typography = Typography(
        displayLarge = TextStyle(
            fontFamily = displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 35.sp,
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 29.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            lineHeight = 26.sp
        ),
        titleMedium = TextStyle(
            fontFamily = uiSansSemiBold,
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
            fontFamily = uiSansSemiBold,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelSmall = TextStyle(
            fontFamily = uiSansSemiBold,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
