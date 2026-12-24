package com.wynstella.musicparty.ui.theme

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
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
 * 1:1 严格复刻原项目 music-party/src/utils/covercolor.ts：
 * - 使用 24 聚类 OKLCH 量化（ignoreWhite = false，完整保留高光/冰白/霓虹色块，避免 AndroidX Palette 默认过滤白/黑像素导致偏色）
 * - 分配 6 角色色板（Vibrant / DarkVibrant / LightVibrant / Muted / DarkMuted / LightMuted）
 * - 使用 64-bin 亮度直方图统计（中位数/动态范围/平均彩度）与完全一致的 ramp/glow/ink 映射公式
 */
object CoverColorExtractor {

    private data class Oklch(val l: Double, val c: Double, val h: Double)
    private data class Oklab(val l: Double, val a: Double, val b: Double)
    private data class SwatchInfo(val rgb: IntArray, val population: Int, val oklch: Oklch)
    private data class SampleStats(val median: Double, val spread: Double, val chroma: Double)

    fun extract(bitmap: Bitmap): CoverScenePalette? {
        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }

        val w = safeBitmap.width
        val h = safeBitmap.height
        if (w <= 0 || h <= 0) return null

        val target = 96
        val step = max(1, max(w, h) / target)
        val pixels = IntArray(((w + step - 1) / step) * ((h + step - 1) / step))
        var pCount = 0

        val bins = IntArray(64)
        var chromaSum = 0.0
        val labs = ArrayList<Oklab>(pixels.size)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = safeBitmap.getPixel(x, y)
                if (AndroidColor.alpha(px) >= 128) {
                    val r = AndroidColor.red(px)
                    val g = AndroidColor.green(px)
                    val b = AndroidColor.blue(px)
                    val lab = rgbToOklab(r, g, b)
                    val c = sqrt(lab.a * lab.a + lab.b * lab.b)
                    val bin = (lab.l * 64.0).toInt().coerceIn(0, 63)
                    bins[bin]++
                    chromaSum += c
                    labs.add(lab)
                    if (pCount < pixels.size) pixels[pCount] = px
                    pCount++
                }
                x += step
            }
            y += step
        }

        if (labs.isEmpty()) return null

        fun quantile(q: Double): Double {
            val threshold = labs.size * q
            var seen = 0
            for (i in bins.indices) {
                val bin = bins[i]
                if (seen + bin >= threshold) {
                    return if (bin > 0) (i + (threshold - seen) / bin) / 64.0 else i / 64.0
                }
                seen += bin
            }
            return 1.0
        }

        val stats = SampleStats(
            median = quantile(0.50),
            spread = max(0.0, quantile(0.90) - quantile(0.10)),
            chroma = chromaSum / labs.size
        )

        // 24 聚类 OKLCH 量化（ignoreWhite = false）
        val clusters = quantizeOklab(labs, k = 24)
        if (clusters.isEmpty()) return null

        val roles = assignRoles(clusters)
        val swatches = listOfNotNull(
            roles.vibrant,
            roles.darkVibrant,
            roles.lightVibrant,
            roles.muted,
            roles.darkMuted,
            roles.lightMuted
        )
        val accent = swatches.firstOrNull() ?: clusters.maxByOrNull { it.population } ?: return null
        val dominant = swatches.maxByOrNull { it.population } ?: accent
        val totalPopulation = swatches.sumOf { it.population }
        val base = dominant.oklch

        val secondary = swatches
            .filter { it !== dominant }
            .maxByOrNull { sw ->
                sw.population * (0.35 + hueDistance(sw.oklch.h, base.h) / 150.0)
            }

        val secondaryTone = when {
            secondary != null -> secondary.oklch
            base.c >= 0.02 -> Oklch(base.l, base.c, (base.h + 26.0) % 360.0)
            else -> base
        }

        val bright = if (base.c < 0.045) {
            roles.lightMuted ?: roles.lightVibrant
        } else {
            roles.lightVibrant ?: roles.lightMuted
        }

        val accentOklch = accent.oklch
        val accentWeight = if (totalPopulation > 0) {
            (accent.population.toDouble() / totalPopulation * 2.8).coerceIn(0.55, 1.0)
        } else {
            0.65
        }

        val scene = listOf(
            boostTone(base, 1.25),
            boostTone(secondaryTone, 1.3),
            boostTone((bright ?: dominant).oklch, 1.2),
            mixTone(boostTone(base, 1.2), boostTone(accentOklch, 1.35), accentWeight)
        )

        val chromaCap = if (stats.chroma < 0.016) stats.chroma * 0.5 else stats.chroma * 2.15
        val contrast = min(1.0, stats.spread / 0.65)

        val lightRamp = buildRamp(
            tones = scene,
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
            tones = scene,
            chromaCap = chromaCap,
            contrast = contrast,
            median = stats.median,
            minL = 0.15,
            maxL = 0.56,
            maxSpan = 0.31,
            order = doubleArrayOf(0.0, 0.62, 0.29, 1.0),
            caps = doubleArrayOf(0.14, 0.20, 0.14, 0.24)
        )

        val glowOklch = boostTone(accentOklch, 1.32, 0.26)
        val glowL = if (glowOklch.c < 0.015) {
            accentOklch.l.coerceIn(0.52, 0.78)
        } else {
            accentOklch.l.coerceIn(0.56, 0.74)
        }
        val glowRgb = oklchToRgb(glowL, glowOklch.c, glowOklch.h)
        val inkRgb = readableInk(glowRgb[0], glowRgb[1], glowRgb[2])

        return CoverScenePalette(
            light = lightRamp.map { Color(it[0], it[1], it[2]) },
            dark = darkRamp.map { Color(it[0], it[1], it[2]) },
            glow = Color(glowRgb[0], glowRgb[1], glowRgb[2]),
            ink = Color(inkRgb[0], inkRgb[1], inkRgb[2])
        )
    }

    /**
     * 无封面时按原项目 atmosphere.tsx 的默认混合规则生成 4 通道场景色
     */
    fun fromAccentHex(hex: String): CoverScenePalette {
        val parsed = runCatching { AndroidColor.parseColor(hex) }.getOrDefault(0xFF24997A.toInt())
        val r = AndroidColor.red(parsed)
        val g = AndroidColor.green(parsed)
        val b = AndroidColor.blue(parsed)
        val base = rgbToOklch(r, g, b)

        fun fallbackColors(dark: Boolean): List<Color> {
            val baseTarget = if (dark) intArrayOf(14, 14, 14) else intArrayOf(255, 255, 255)
            val slots = if (dark) doubleArrayOf(0.22, 0.48, 0.76, 0.36) else doubleArrayOf(0.24, 0.56, 0.84, 0.42)
            val shifts = intArrayOf(0, 14, -12, 22)
            return List(4) { idx ->
                val mix = slots[idx]
                val sh = shifts[idx]
                val nr = (baseTarget[0] + ((r + sh).coerceIn(0, 255) - baseTarget[0]) * mix).roundToInt().coerceIn(0, 255)
                val ng = (baseTarget[1] + ((g + sh / 2).coerceIn(0, 255) - baseTarget[1]) * mix).roundToInt().coerceIn(0, 255)
                val nb = (baseTarget[2] + ((b - sh / 2).coerceIn(0, 255) - baseTarget[2]) * mix).roundToInt().coerceIn(0, 255)
                Color(nr, ng, nb)
            }
        }

        val glowRgb = oklchToRgb(base.l.coerceIn(0.56, 0.74), min(base.c * 1.2, 0.22), base.h)
        val inkRgb = readableInk(glowRgb[0], glowRgb[1], glowRgb[2])
        return CoverScenePalette(
            light = fallbackColors(false),
            dark = fallbackColors(true),
            glow = Color(glowRgb[0], glowRgb[1], glowRgb[2]),
            ink = Color(inkRgb[0], inkRgb[1], inkRgb[2])
        )
    }

    private data class RoleSwatches(
        val vibrant: SwatchInfo?,
        val darkVibrant: SwatchInfo?,
        val lightVibrant: SwatchInfo?,
        val muted: SwatchInfo?,
        val darkMuted: SwatchInfo?,
        val lightMuted: SwatchInfo?
    )

    /**
     * 快速确定性 OKLab k-means++ 聚类（最多 24 簇，~6 次迭代），保留全部明暗色阶。
     */
    private fun quantizeOklab(samples: List<Oklab>, k: Int): List<SwatchInfo> {
        val n = samples.size
        if (n == 0) return emptyList()
        // 子采样至最多 2048 点，确保 < 12ms
        val stride = max(1, n / 2048)
        val pts = ArrayList<Oklab>(min(n, 2048))
        var idx = 0
        while (idx < n) {
            pts.add(samples[idx])
            idx += stride
        }
        val numK = min(k, pts.size)
        val cL = DoubleArray(numK)
        val cA = DoubleArray(numK)
        val cB = DoubleArray(numK)

        // 确定性最远点初始化（k-means++ 贪心版）
        cL[0] = pts[0].l; cA[0] = pts[0].a; cB[0] = pts[0].b
        val minDist = DoubleArray(pts.size) { Double.MAX_VALUE }
        for (ci in 1 until numK) {
            val prevL = cL[ci - 1]; val prevA = cA[ci - 1]; val prevB = cB[ci - 1]
            var bestIdx = 0
            var bestD = -1.0
            for (pi in pts.indices) {
                val p = pts[pi]
                val dl = p.l - prevL; val da = p.a - prevA; val db = p.b - prevB
                val d = dl * dl + da * da + db * db
                if (d < minDist[pi]) minDist[pi] = d
                if (minDist[pi] > bestD) {
                    bestD = minDist[pi]
                    bestIdx = pi
                }
            }
            cL[ci] = pts[bestIdx].l; cA[ci] = pts[bestIdx].a; cB[ci] = pts[bestIdx].b
        }

        val counts = IntArray(numK)
        val sumL = DoubleArray(numK)
        val sumA = DoubleArray(numK)
        val sumB = DoubleArray(numK)

        repeat(6) {
            counts.fill(0); sumL.fill(0.0); sumA.fill(0.0); sumB.fill(0.0)
            for (p in pts) {
                var best = 0
                var bestD = Double.MAX_VALUE
                for (ci in 0 until numK) {
                    val dl = p.l - cL[ci]; val da = p.a - cA[ci]; val db = p.b - cB[ci]
                    val d = dl * dl + da * da + db * db
                    if (d < bestD) {
                        bestD = d
                        best = ci
                    }
                }
                counts[best]++
                sumL[best] += p.l
                sumA[best] += p.a
                sumB[best] += p.b
            }
            for (ci in 0 until numK) {
                if (counts[ci] > 0) {
                    val inv = 1.0 / counts[ci]
                    cL[ci] = sumL[ci] * inv
                    cA[ci] = sumA[ci] * inv
                    cB[ci] = sumB[ci] * inv
                }
            }
        }

        val result = ArrayList<SwatchInfo>(numK)
        for (ci in 0 until numK) {
            if (counts[ci] <= 0) continue
            val l = cL[ci].coerceIn(0.0, 1.0)
            val a = cA[ci]
            val b = cB[ci]
            val c = sqrt(a * a + b * b)
            val h = ((atan2(b, a) * 180.0 / PI) + 360.0) % 360.0
            val rgb = oklchToRgb(l, c, h)
            result.add(SwatchInfo(rgb, counts[ci] * stride, Oklch(l, c, h)))
        }
        return result
    }

    private fun assignRoles(clusters: List<SwatchInfo>): RoleSwatches {
        val maxPop = max(1, clusters.maxOf { it.population }).toDouble()
        val used = HashSet<SwatchInfo>()

        fun pick(
            targetL: Double, minL: Double, maxL: Double,
            targetC: Double, minC: Double, maxC: Double
        ): SwatchInfo? {
            var best: SwatchInfo? = null
            var bestScore = -1.0
            for (sw in clusters) {
                if (sw in used) continue
                val l = sw.oklch.l
                val c = sw.oklch.c
                if (l < minL || l > maxL || c < minC || c > maxC) continue
                val lScore = 1.0 - abs(l - targetL)
                val cScore = 1.0 - min(1.0, abs(c - targetC) / 0.22)
                val popScore = sw.population / maxPop
                val score = cScore * 0.42 + lScore * 0.36 + popScore * 0.22
                if (score > bestScore) {
                    bestScore = score
                    best = sw
                }
            }
            if (best != null) used.add(best)
            return best
        }

        val vibrant = pick(0.60, 0.38, 0.80, 0.18, 0.06, 0.40)
        val darkVibrant = pick(0.36, 0.12, 0.52, 0.16, 0.05, 0.40)
        val lightVibrant = pick(0.80, 0.62, 0.97, 0.13, 0.04, 0.40)
        val muted = pick(0.58, 0.35, 0.78, 0.045, 0.0, 0.10)
        val darkMuted = pick(0.32, 0.08, 0.50, 0.035, 0.0, 0.09)
        val lightMuted = pick(0.84, 0.64, 0.99, 0.035, 0.0, 0.09)

        return RoleSwatches(vibrant, darkVibrant, lightVibrant, muted, darkMuted, lightMuted)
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

    private fun boostTone(tone: Oklch, factor: Double, maxC: Double = 0.26): Oklch {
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

    private fun rgbToOklab(r: Int, g: Int, b: Int): Oklab {
        val lr = srgbToLinear(r)
        val lg = srgbToLinear(g)
        val lb = srgbToLinear(b)

        val l = cbrt(0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb)
        val m = cbrt(0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb)
        val s = cbrt(0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb)

        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        return Oklab(okL.coerceIn(0.0, 1.0), okA, okB)
    }

    private fun rgbToOklch(r: Int, g: Int, b: Int): Oklch {
        val lab = rgbToOklab(r, g, b)
        val c = sqrt(lab.a * lab.a + lab.b * lab.b)
        val h = ((atan2(lab.b, lab.a) * 180.0 / PI) + 360.0) % 360.0
        return Oklch(lab.l, c, h)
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
