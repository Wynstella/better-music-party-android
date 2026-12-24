package com.wynstella.musicparty.core.model

/**
 * 1:1 对齐原项目 music-party/src/components/displayprefs.tsx 的完整显示与歌词偏好
 */
data class DisplayPrefs(
    val lyricSize: Float = 1.0f,           // 0.75 ~ 1.50
    val showOriginal: Boolean = true,
    val showTranslation: Boolean = true,
    val showRoman: Boolean = false,
    val lyricOffsetSec: Float = 0.0f,      // -5.0 ~ +5.0
    val backgroundIntensity: Float = 1.0f, // 0.0 ~ 1.5
    val backgroundSpeed: Float = 1.0f,     // 0.0 ~ 2.0
    val glassBlur: Float = 1.0f,           // 0.0 ~ 2.0
    val waveform: Boolean = false,
    val reactive: Boolean = false,
    val animatedCover: Boolean = true,
    val leveling: Boolean = false
)

data class AutoPlayState(
    val enabled: Boolean = false,
    val radio: Boolean = false,
    val fade: Int = 0
)

data class ReportRankingRow(
    val name: String = "",
    val value: Double = 0.0
)

data class ListeningReportData(
    val seconds: Double = 0.0,
    val partners: List<ReportRankingRow> = emptyList(),
    val orders: List<ReportRankingRow> = emptyList(),
    val artists: List<ReportRankingRow> = emptyList(),
    val shared: List<ReportRankingRow> = emptyList()
)
