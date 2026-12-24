package com.wynstella.musicparty.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 忠实还原原项目 music-party/styles/fonts.css 的双层字体体系：
 * - Editorial / Display / 歌名与歌词：Bodoni Moda + Shippori Mincho + Noto Serif SC
 * - UI / 控件 / 列表 / 时间轴：Outfit + Noto Sans SC
 *
 * 自动从 app/src/main/assets/fonts/ 加载本地 TTF/OTF（完全离线，兼容无 GMS 的国产安卓机）；
 * 运行仓库自带的 scripts/sync_fonts.py 即可一键将原项目字体同步至 assets/fonts/。
 */
object MusicPartyFonts {

    var displaySerif: FontFamily = FontFamily.Serif
        private set

    var bodySans: FontFamily = FontFamily.SansSerif
        private set

    fun initialize(context: Context) {
        val am = context.assets
        val existing = runCatching { am.list("fonts")?.toSet().orEmpty() }.getOrDefault(emptySet())

        val serifFonts = buildList {
            if ("BodoniModa-Regular.ttf" in existing) add(Font("fonts/BodoniModa-Regular.ttf", am, FontWeight.Normal))
            if ("BodoniModa-SemiBold.ttf" in existing) add(Font("fonts/BodoniModa-SemiBold.ttf", am, FontWeight.SemiBold))
            if ("BodoniModa-Bold.ttf" in existing) add(Font("fonts/BodoniModa-Bold.ttf", am, FontWeight.Bold))
            if ("ShipporiMincho-Medium.ttf" in existing) add(Font("fonts/ShipporiMincho-Medium.ttf", am, FontWeight.Medium))
            if ("ShipporiMincho-Bold.ttf" in existing) add(Font("fonts/ShipporiMincho-Bold.ttf", am, FontWeight.Bold))
            if ("NotoSerifSC-Regular.ttf" in existing) add(Font("fonts/NotoSerifSC-Regular.ttf", am, FontWeight.Normal))
            if ("NotoSerifSC-SemiBold.ttf" in existing) add(Font("fonts/NotoSerifSC-SemiBold.ttf", am, FontWeight.SemiBold))
        }
        if (serifFonts.isNotEmpty()) {
            displaySerif = FontFamily(serifFonts)
        }

        val sansFonts = buildList {
            if ("Outfit-Regular.ttf" in existing) add(Font("fonts/Outfit-Regular.ttf", am, FontWeight.Normal))
            if ("Outfit-Medium.ttf" in existing) add(Font("fonts/Outfit-Medium.ttf", am, FontWeight.Medium))
            if ("Outfit-SemiBold.ttf" in existing) add(Font("fonts/Outfit-SemiBold.ttf", am, FontWeight.SemiBold))
            if ("NotoSansSC-Regular.ttf" in existing) add(Font("fonts/NotoSansSC-Regular.ttf", am, FontWeight.Normal))
            if ("NotoSansSC-Medium.ttf" in existing) add(Font("fonts/NotoSansSC-Medium.ttf", am, FontWeight.Medium))
        }
        if (sansFonts.isNotEmpty()) {
            bodySans = FontFamily(sansFonts)
        }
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
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
            lineHeight = 28.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displaySerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 19.sp,
            lineHeight = 26.sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodySans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodySans,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodySans,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp,
            lineHeight = 20.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodySans,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodySans,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
