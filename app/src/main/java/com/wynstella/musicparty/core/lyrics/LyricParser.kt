package com.wynstella.musicparty.core.lyrics

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class LyricWord(
    val startSec: Double,
    val durationSec: Double,
    val text: String
)

data class LyricLine(
    val timeSec: Double,
    val endSec: Double,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val translation: String? = null,
    val roman: String? = null
)

/**
 * 增强版多格式歌词解析器：
 * - 优先解析网易云 YRC 逐字歌词 wordLyrics：`[lineStartMs,lineDurMs](wordStartMs,wordDurMs,0)词`
 * - 兼容增强 LRC `<mm:ss.xx>词` 逐字标签
 * - 无逐字轨时自动按自然语速切分词/字时间片，确保每首歌都能呈现丝滑的流体扫光效果
 * - 在 ±0.18s 容差内精确对齐中文翻译与罗马音
 */
object LyricParser {
    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val ENHANCED_WORD_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]+)""")
    private val YRC_LINE_REGEX = Regex("""^\[(\d+),(\d+)](.*)$""")
    private val YRC_WORD_REGEX = Regex("""\((\d+),(\d+),\d+\)([^(]*)""")
    private val CJK_REGEX = Regex("""[\u3400-\u9fff]""")
    private const val MATCH_TOLERANCE_SEC = 0.18

    fun parse(
        mainLrc: String?,
        translatedLrc: String? = null,
        romanLrc: String? = null,
        wordLrc: String? = null
    ): List<LyricLine> {
        val translations = parseSimpleLrc(translatedLrc)
            .filter { CJK_REGEX.containsMatchIn(it.text) }
        val romans = parseSimpleLrc(romanLrc)

        // 1. 优先解析网易云 YRC 逐字歌词
        val yrcLines = parseYrc(wordLrc)
        if (yrcLines.isNotEmpty()) {
            return yrcLines.map { line ->
                val trans = findNearest(translations, line.timeSec)
                val rom = findNearest(romans, line.timeSec)
                line.copy(
                    translation = trans?.takeIf { it != line.text },
                    roman = rom?.takeIf { it != line.text }
                )
            }
        }

        // 2. 回退到标准 LRC（并自动识别增强 LRC <mm:ss.xx> 标签或生成平滑分字时间片）
        if (mainLrc.isNullOrBlank()) return emptyList()
        val parsedLrc = parseLrcWithOptionalWords(mainLrc)
        if (parsedLrc.isEmpty()) return emptyList()

        return parsedLrc.mapIndexed { idx, line ->
            val nextStart = parsedLrc.getOrNull(idx + 1)?.timeSec
            val fallbackEnd = if (nextStart != null && nextStart > line.timeSec) {
                min(nextStart, line.timeSec + max(2.4, line.text.length * 0.34))
            } else {
                line.timeSec + max(3.0, line.text.length * 0.32)
            }
            val words = if (line.words.isNotEmpty()) {
                line.words
            } else {
                synthesizeSmoothWords(line.text, line.timeSec, fallbackEnd)
            }
            val trans = findNearest(translations, line.timeSec)
            val rom = findNearest(romans, line.timeSec)
            LyricLine(
                timeSec = line.timeSec,
                endSec = fallbackEnd,
                text = line.text,
                words = words,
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
            if (lines[mid].timeSec <= positionSec + 0.04) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    private fun parseYrc(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val lm = YRC_LINE_REGEX.matchEntire(trimmed) ?: return@forEach
            val lineStartMs = lm.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDurMs = lm.groupValues[2].toLongOrNull() ?: 0L
            val body = lm.groupValues[3]
            val words = mutableListOf<LyricWord>()
            val sb = StringBuilder()
            for (wm in YRC_WORD_REGEX.findAll(body)) {
                val wStart = (wm.groupValues[1].toLongOrNull() ?: lineStartMs) / 1000.0
                val wDur = max(0.05, (wm.groupValues[2].toLongOrNull() ?: 120L) / 1000.0)
                val wText = wm.groupValues[3]
                if (wText.isNotEmpty()) {
                    words.add(LyricWord(wStart, wDur, wText))
                    sb.append(wText)
                }
            }
            val fullText = sb.toString().trim()
            if (fullText.isNotEmpty() && words.isNotEmpty()) {
                val startSec = lineStartMs / 1000.0
                val endSec = max(startSec + lineDurMs / 1000.0, words.last().let { it.startSec + it.durationSec })
                out.add(LyricLine(startSec, endSec, fullText, words))
            }
        }
        return out.sortedBy { it.timeSec }
    }

    private data class RawLrcLine(val timeSec: Double, val text: String, val words: List<LyricWord> = emptyList())

    private fun parseLrcWithOptionalWords(raw: String): List<RawLrcLine> {
        val result = mutableListOf<RawLrcLine>()
        raw.lineSequence().forEach { line ->
            val matches = LRC_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val body = line.replace(LRC_TAG_REGEX, "").trim()
            if (body.isEmpty()) return@forEach

            val enhancedMatches = ENHANCED_WORD_REGEX.findAll(body).toList()
            if (enhancedMatches.isNotEmpty()) {
                val words = mutableListOf<LyricWord>()
                val sb = StringBuilder()
                enhancedMatches.forEachIndexed { idx, wm ->
                    val start = parseTagTime(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                    val nextStart = enhancedMatches.getOrNull(idx + 1)?.let {
                        parseTagTime(it.groupValues[1], it.groupValues[2], it.groupValues[3])
                    }
                    val dur = if (nextStart != null && nextStart > start) nextStart - start else 0.35
                    val txt = wm.groupValues[4]
                    if (txt.isNotEmpty()) {
                        words.add(LyricWord(start, max(0.06, dur), txt))
                        sb.append(txt)
                    }
                }
                val cleanText = sb.toString().trim()
                if (cleanText.isNotEmpty()) {
                    for (m in matches) {
                        val t = parseTagTime(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                        result.add(RawLrcLine(t, cleanText, words))
                    }
                }
            } else {
                for (m in matches) {
                    val t = parseTagTime(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                    result.add(RawLrcLine(t, body))
                }
            }
        }
        return result.sortedBy { it.timeSec }
    }

    /**
     * 无 YRC 时按中/日单字、英文按单词切分，生成自然流畅的逐词时间片
     */
    private fun synthesizeSmoothWords(text: String, startSec: Double, endSec: Double): List<LyricWord> {
        val tokens = mutableListOf<String>()
        val buf = StringBuilder()
        for (ch in text) {
            val isAsciiWord = ch.isLetterOrDigit() && ch.code < 128
            if (isAsciiWord) {
                buf.append(ch)
            } else {
                if (buf.isNotEmpty()) {
                    tokens.add(buf.toString())
                    buf.clear()
                }
                if (ch == ' ' && tokens.isNotEmpty()) {
                    tokens[tokens.lastIndex] = tokens.last() + " "
                } else {
                    tokens.add(ch.toString())
                }
            }
        }
        if (buf.isNotEmpty()) tokens.add(buf.toString())
        if (tokens.isEmpty()) return emptyList()

        val totalDur = max(0.5, endSec - startSec)
        val totalWeight = tokens.sumOf { max(1, it.trim().length) }.toDouble()
        var cursor = startSec
        return tokens.map { tok ->
            val w = max(1, tok.trim().length) / totalWeight
            val dur = max(0.08, totalDur * w)
            val item = LyricWord(cursor, dur, tok)
            cursor += dur
            item
        }
    }

    private fun parseSimpleLrc(raw: String?): List<RawLrcLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = mutableListOf<RawLrcLine>()
        raw.lineSequence().forEach { line ->
            val matches = LRC_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(LRC_TAG_REGEX, "").trim()
            if (text.isEmpty()) return@forEach
            for (m in matches) {
                result.add(RawLrcLine(parseTagTime(m.groupValues[1], m.groupValues[2], m.groupValues[3]), text))
            }
        }
        return result.sortedBy { it.timeSec }
    }

    private fun parseTagTime(minStr: String, secStr: String, fracStr: String): Double {
        val min = minStr.toIntOrNull() ?: 0
        val sec = secStr.toIntOrNull() ?: 0
        val frac = when (fracStr.length) {
            0 -> 0.0
            1 -> (fracStr.toIntOrNull() ?: 0) / 10.0
            2 -> (fracStr.toIntOrNull() ?: 0) / 100.0
            else -> (fracStr.take(3).toIntOrNull() ?: 0) / 1000.0
        }
        return min * 60.0 + sec + frac
    }

    private fun findNearest(candidates: List<RawLrcLine>, targetSec: Double): String? {
        if (candidates.isEmpty()) return null
        var best: RawLrcLine? = null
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
