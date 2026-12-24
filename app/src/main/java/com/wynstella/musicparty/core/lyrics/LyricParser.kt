package com.wynstella.musicparty.core.lyrics

import kotlin.math.abs

data class LyricLine(
    val timeSec: Double,
    val text: String,
    val translation: String? = null,
    val roman: String? = null
)

/**
 * 1:1 移植自 music-party/src/utils/playbacklyrics.ts：
 * 解析 LRC 时间轴，并在 ±0.12s 容差内对齐中文翻译与罗马音。
 */
object LyricParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val CJK_REGEX = Regex("[\u3400-\u9fff]")
    private const val MATCH_TOLERANCE_SEC = 0.12

    fun parse(
        mainLrc: String?,
        translatedLrc: String? = null,
        romanLrc: String? = null
    ): List<LyricLine> {
        if (mainLrc.isNullOrBlank()) return emptyList()
        val main = parseSingle(mainLrc)
        if (main.isEmpty()) return emptyList()

        val translations = parseSingle(translatedLrc)
            .filter { CJK_REGEX.containsMatchIn(it.text) }
        val romans = parseSingle(romanLrc)

        return main.map { line ->
            val trans = findNearest(translations, line.timeSec)
            val rom = findNearest(romans, line.timeSec)
            LyricLine(
                timeSec = line.timeSec,
                text = line.text,
                translation = trans?.takeIf { it != line.text },
                roman = rom?.takeIf { it != line.text }
            )
        }
    }

    fun findActiveIndex(lines: List<LyricLine>, positionSec: Double): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeSec <= positionSec + 0.05) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    private data class RawLine(val timeSec: Double, val text: String)

    private fun parseSingle(raw: String?): List<RawLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = mutableListOf<RawLine>()
        raw.lineSequence().forEach { line ->
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(TIMESTAMP_REGEX, "").trim()
            if (text.isEmpty()) return@forEach
            for (m in matches) {
                val min = m.groupValues[1].toIntOrNull() ?: continue
                val sec = m.groupValues[2].toIntOrNull() ?: continue
                val fracStr = m.groupValues[3]
                val frac = when (fracStr.length) {
                    0 -> 0.0
                    1 -> (fracStr.toIntOrNull() ?: 0) / 10.0
                    2 -> (fracStr.toIntOrNull() ?: 0) / 100.0
                    else -> (fracStr.take(3).toIntOrNull() ?: 0) / 1000.0
                }
                result.add(RawLine(min * 60.0 + sec + frac, text))
            }
        }
        return result.sortedBy { it.timeSec }
    }

    private fun findNearest(candidates: List<RawLine>, targetSec: Double): String? {
        if (candidates.isEmpty()) return null
        var best: RawLine? = null
        var bestDiff = Double.MAX_VALUE
        for (c in candidates) {
            val d = abs(c.timeSec - targetSec)
            if (d <= MATCH_TOLERANCE_SEC && d < bestDiff) {
                bestDiff = d
                best = c
            }
        }
        return best?.text
    }
}
