package com.wynstella.musicparty.ui.theme

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CoverScenePalette(
    val light: List<Color>,
    val dark: List<Color>,
    val glow: Color,
    val ink: Color
)

/**
 * 1:1 移植自原项目 music-party/src/utils/covercolor.ts：
 * 使用 OKLCH 感知均匀色彩空间、64-bin 亮度直方图统计（中位数/动态范围/平均彩度）
 * 与 AndroidX Palette 6 角色色板加权评分，生成 4 通道浅/深色背景色阶、glow 与高对比 ink。
 */
object CoverColorExtractor {

    private data class Oklch(val l: Double, val c: Double, val h: Double)
    private data class SwatchInfo(val rgb: IntArray, val population: Int, val oklch: Oklch)
    private data class SampleStats(val median: Double, val spread: Double, val chroma: Double)

    fun extract(bitmap: Bitmap): CoverScenePalette? {
        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }

        val palette = Palette.from(safeBitmap).maximumColorCount(16).generate()
        val vibrant = palette.vibrantSwatch?.toInfo()
        val darkVibrant = palette.darkVibrantSwatch?.toInfo()
        val lightVibrant = palette.lightVibrantSwatch?.toInfo()
        val muted = palette.mutedSwatch?.toInfo()
        val darkMuted = palette.darkMutedSwatch?.toInfo()
        val lightMuted = palette.lightMutedSwatch?.toInfo()

        val all = listOfNotNull(vibrant, darkVibrant, lightVibrant, muted, darkMuted, lightMuted)
        if (all.isEmpty()) return null

        val stats = sampleStats(safeBitmap)
        val dominant = all.maxByOrNull { it.population } ?: all.first()
        val base = dominant.oklch

        val secondary = all
            .filter { it !== dominant }
            .maxByOrNull { sw ->
                sw.population * (0.35 + hueDistance(sw.oklch.h, base.h) / 150.0)
            } ?: dominant

        val bright = if (base.c < 0.045) {
            lightMuted ?: lightVibrant
        } else {
            lightVibrant ?: lightMuted
        }

        val accent = vibrant ?: lightVibrant ?: darkVibrant ?: dominant
        val accentOklch = accent.oklch
        val accentWeight = if (accentOklch.c < 0.03) 0.35 else 0.62

        val tones = listOf(
            boostTone(base, 1.25),
            boostTone(secondary.oklch, 1.3),
            boostTone((bright ?: dominant).oklch, 1.2),
            mixTone(boostTone(base, 1.2), boostTone(accentOklch, 1.35), accentWeight)
        )

        val chromaCap = if (stats.chroma < 0.016) stats.chroma * 0.5 else stats.chroma * 2.15
        val contrast = min(1.0, stats.spread / 0.65)

        val lightRamp = buildRamp(
            tones = tones,
            chromaCap = chromaCap,
            contrast = contrast,
            median = stats.median,
            minL = 0.66,
            maxL = 0.95,
            maxSpan = 0.245,
            order = doubleArrayOf(0.62, 0.0, 1.0, 0.28),
            caps = doubleArrayOf(0.17, 0.22, 0.14, 0.24)
        )

        val darkRamp = buildRamp(
            tones = tones,
            chromaCap = chromaCap,
            contrast = contrast,
            median = stats.median,
            minL = 0.15,
            maxL = 0.56,
            maxSpan = 0.31,
            order = doubleArrayOf(0.0, 0.62, 0.29, 1.0),
            caps = doubleArrayOf(0.14, 0.20, 0.14, 0.24)
        )

        val boostedGlow = boostTone(accentOklch, 1.32, 0.26)
        val achromatic = stats.chroma < 0.016 || boostedGlow.c < 0.02
        val glowL = if (achromatic) {
            boostedGlow.l.coerceIn(0.52, 0.78)
        } else {
            boostedGlow.l.coerceIn(0.56, 0.74)
        }
        val glowC = if (achromatic) min(boostedGlow.c, chromaCap) else min(boostedGlow.c, max(0.08, chromaCap))
        val glowRgb = oklchToRgb(glowL, glowC, boostedGlow.h)
        val inkRgb = readableInk(glowRgb[0], glowRgb[1], glowRgb[2])

        return CoverScenePalette(
            light = lightRamp.map { Color(it[0], it[1], it[2]) },
            dark = darkRamp.map { Color(it[0], it[1], it[2]) },
            glow = Color(glowRgb[0], glowRgb[1], glowRgb[2]),
            ink = Color(inkRgb[0], inkRgb[1], inkRgb[2])
        )
    }

    fun fromAccentHex(hex: String): CoverScenePalette {
        val parsed = runCatching { AndroidColor.parseColor(hex) }.getOrDefault(0xFF24997A.toInt())
        val r = AndroidColor.red(parsed)
        val g = AndroidColor.green(parsed)
        val b = AndroidColor.blue(parsed)
        val base = rgbToOklch(r, g, b)
        val tones = listOf(
            boostTone(base, 1.1),
            Oklch(base.l, base.c * 0.9, (base.h + 24.0) % 360.0),
            Oklch(min(0.92, base.l + 0.12), base.c * 0.75, (base.h + 340.0) % 360.0),
            boostTone(base, 1.25)
        )
        val light = buildRamp(tones, 0.14, 0.55, 0.52, 0.66, 0.95, 0.245, doubleArrayOf(0.62, 0.0, 1.0, 0.28), doubleArrayOf(0.17, 0.22, 0.14, 0.24))
        val dark = buildRamp(tones, 0.14, 0.55, 0.42, 0.15, 0.56, 0.31, doubleArrayOf(0.0, 0.62, 0.29, 1.0), doubleArrayOf(0.14, 0.20, 0.14, 0.24))
        val glowRgb = oklchToRgb(base.l.coerceIn(0.56, 0.74), min(base.c * 1.2, 0.22), base.h)
        val inkRgb = readableInk(glowRgb[0], glowRgb[1], glowRgb[2])
        return CoverScenePalette(
            light = light.map { Color(it[0], it[1], it[2]) },
            dark = dark.map { Color(it[0], it[1], it[2]) },
            glow = Color(glowRgb[0], glowRgb[1], glowRgb[2]),
            ink = Color(inkRgb[0], inkRgb[1], inkRgb[2])
        )
    }

    private fun Palette.Swatch.toInfo(): SwatchInfo {
        val c = rgb
        val arr = intArrayOf(AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
        return SwatchInfo(arr, population, rgbToOklch(arr[0], arr[1], arr[2]))
    }

    private fun sampleStats(bitmap: Bitmap): SampleStats {
        val w = bitmap.width
        val h = bitmap.height
        val target = 96
        val stepX = max(1, w / target)
        val stepY = max(1, h / target)
        val bins = IntArray(64)
        var total = 0
        var chromaSum = 0.0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = AndroidColor.alpha(pixel)
                if (alpha >= 128) {
                    val oklch = rgbToOklch(
                        AndroidColor.red(pixel),
                        AndroidColor.green(pixel),
                        AndroidColor.blue(pixel)
                    )
                    val bin = (oklch.l * 63.0).roundToInt().coerceIn(0, 63)
                    bins[bin]++
                    chromaSum += oklch.c
                    total++
                }
                x += stepX
            }
            y += stepY
        }

        if (total == 0) return SampleStats(0.5, 0.3, 0.08)

        fun quantile(q: Double): Double {
            val threshold = total * q
            var acc = 0
            for (i in bins.indices) {
                acc += bins[i]
                if (acc >= threshold) return i / 63.0
            }
            return 1.0
        }

        val q10 = quantile(0.10)
        val q50 = quantile(0.50)
        val q90 = quantile(0.90)
        return SampleStats(
            median = q50,
            spread = max(0.0, q90 - q10),
            chroma = chromaSum / total
        )
    }

    private fun buildRamp(
        tones: List<Oklch>,
        chromaCap: Double,
        contrast: Double,
        median: Double,
        minL: Double,
        maxL: Double,
        maxSpan: Double,
        order: DoubleArray,
        caps: DoubleArray
    ): List<IntArray> {
        val span = 0.085 + (maxSpan - 0.085) * contrast
        val floor = minL + (maxL - minL - span) * median
        return tones.mapIndexed { idx, tone ->
            val l = (floor + span * order[idx]).coerceIn(minL, maxL)
            val c = min(tone.c, min(caps[idx], chromaCap))
            oklchToRgb(l, c, tone.h)
        }
    }

    private fun boostTone(tone: Oklch, factor: Double, maxC: Double = 0.24): Oklch {
        val boostedC = if (tone.c < 0.015) tone.c else min(maxC, tone.c * factor)
        return Oklch(tone.l, boostedC, tone.h)
    }

    private fun mixTone(a: Oklch, b: Oklch, weightB: Double): Oklch {
        val wA = 1.0 - weightB
        val radA = a.h * PI / 180.0
        val radB = b.h * PI / 180.0
        val x = wA * a.c * cos(radA) + weightB * b.c * cos(radB)
        val y = wA * a.c * sin(radA) + weightB * b.c * sin(radB)
        val c = sqrt(x * x + y * y)
        val h = ((atan2(y, x) * 180.0 / PI) + 360.0) % 360.0
        return Oklch(wA * a.l + weightB * b.l, c, h)
    }

    private fun hueDistance(h1: Double, h2: Double): Double {
        val diff = abs(h1 - h2) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }

    private fun readableInk(r: Int, g: Int, b: Int): IntArray {
        val base = rgbToOklch(r, g, b)
        val vividChroma = if (base.c < 0.015) base.c else min(0.23, base.c * 1.4)
        var lo = 0.14
        var hi = 0.75
        var best = oklchToRgb(lo, vividChroma, base.h)
        repeat(16) {
            val mid = (lo + hi) / 2.0
            val rgb = oklchToRgb(mid, vividChroma, base.h)
            if (luminance(rgb[0], rgb[1], rgb[2]) <= 0.072) {
                best = rgb
                lo = mid
            } else {
                hi = mid
            }
        }
        return best
    }

    private fun srgbToLinear(channel: Int): Double {
        val v = channel / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun linearToSrgb(v: Double): Int {
        val clamped = v.coerceIn(0.0, 1.0)
        val srgb = if (clamped <= 0.0031308) 12.92 * clamped else 1.055 * clamped.pow(1.0 / 2.4) - 0.055
        return (srgb * 255.0).roundToInt().coerceIn(0, 255)
    }

    private fun luminance(r: Int, g: Int, b: Int): Double {
        return 0.2126 * srgbToLinear(r) + 0.7152 * srgbToLinear(g) + 0.0722 * srgbToLinear(b)
    }

    private fun rgbToOklch(r: Int, g: Int, b: Int): Oklch {
        val lr = srgbToLinear(r)
        val lg = srgbToLinear(g)
        val lb = srgbToLinear(b)

        val l = cbrt(0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb)
        val m = cbrt(0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb)
        val s = cbrt(0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb)

        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s

        val c = sqrt(okA * okA + okB * okB)
        val h = ((atan2(okB, okA) * 180.0 / PI) + 360.0) % 360.0
        return Oklch(okL.coerceIn(0.0, 1.0), c, h)
    }

    private fun oklchToRgb(okL: Double, c: Double, hDeg: Double): IntArray {
        val hRad = hDeg * PI / 180.0
        val okA = c * cos(hRad)
        val okB = c * sin(hRad)

        val l_ = okL + 0.3963377774 * okA + 0.2158037573 * okB
        val m_ = okL - 0.1055613458 * okA - 0.0638541728 * okB
        val s_ = okL - 0.0894841775 * okA - 1.2914855480 * okB

        val l = l_ * l_ * l_
        val m = m_ * m_ * m_
        val s = s_ * s_ * s_

        val lr = +4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val lg = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val lb = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s

        return intArrayOf(linearToSrgb(lr), linearToSrgb(lg), linearToSrgb(lb))
    }
}
