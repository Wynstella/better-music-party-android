package com.wynstella.musicparty.core.model

import com.google.gson.annotations.SerializedName

data class User(
    val id: String = "",
    val name: String = ""
)

data class ArtistReference(
    val id: String = "",
    val name: String = ""
)

data class Music(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val coverUrl: String? = null,
    val artistRefs: List<ArtistReference>? = null,
    val albumId: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val startAt: String? = null,
    // Extended SignalR fields
    val playbackId: String? = null,
    val url: String = "",
    val lyrics: String? = null,
    val romanLyrics: String? = null,
    val translatedLyrics: String? = null,
    val wordLyrics: String? = null,
    val overlapSeconds: Double? = null,
    val serviceName: String? = null,
    val length: Long? = null
) {
    val displayArtists: String
        get() = artists.joinToString(" / ").ifBlank { "未知艺术家" }

    val durationSeconds: Double
        get() = when {
            durationMs != null && durationMs > 0 -> durationMs / 1000.0
            length != null && length > 0 -> length / 1000.0
            else -> 0.0
        }
}

data class SearchSong(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val coverUrl: String? = null,
    val album: String = "",
    val duration: Long = 0L,
    val durationMs: Long? = null
) {
    val displayArtists: String
        get() = artists.joinToString(" / ").ifBlank { "未知艺术家" }
}

data class SearchResponse(
    val songs: List<SearchSong> = emptyList(),
    val hasMore: Boolean = false
)

data class DailyRecommendations(
    val date: String = "",
    val songs: List<SearchSong> = emptyList()
)

data class Playlist(
    val id: String = "",
    val name: String = ""
)

data class MusicOrderAction(
    val actionId: String = "",
    val music: Music = Music(),
    val enqueuerName: String = "",
    val enqueuerId: String? = null
)

data class QueueState(
    val revision: Int = -1,
    val entries: List<MusicOrderAction> = emptyList()
)

data class QueueDelta(
    val revision: Int = -1,
    val kind: String = "",
    val actionId: String = "",
    val entry: MusicOrderAction? = null,
    val targetActionId: String? = null,
    val after: Boolean? = null
)

data class PreparedPlayback(
    val actionId: String = "",
    val currentPlaybackId: String = "",
    val playbackId: String = "",
    val id: String = "",
    val serviceName: String = "",
    val url: String = ""
)

data class PlayedSong(
    val playbackId: String = "",
    val music: Music = Music(),
    val serviceName: String = "",
    val enqueuerName: String = "",
    val playedAt: String = ""
)

data class PlaybackHistoryState(
    val revision: Int = -1,
    val entries: List<PlayedSong> = emptyList()
)

data class RoomMember(
    val id: String = "",
    val name: String = "",
    val listeningSeconds: Long? = null
)

data class RoomEvent(
    val id: String = "",
    val sequence: Long = 0L,
    val kind: String = "chat", // chat | join | like | favorite | order
    val userId: String = "",
    val name: String = "",
    val sentAt: String = "",
    val content: String? = null,
    val songId: String? = null,
    val songName: String? = null,
    val songCoverUrl: String? = null,
    val songArtists: List<String>? = null,
    val reactions: Int? = null
)

data class QrStartResponse(
    val image: String = ""
)

data class QrPollResponse(
    val state: String = "",
    val name: String? = null
)

data class NeteaseVisitorStatus(
    val authenticated: Boolean = false,
    val account: String? = null,
    val syncEnabled: Boolean? = null
)

data class FavoriteStatusResponse(
    val liked: Boolean = false
)

data class PlayableResponse(
    val url: String = "",
    val quality: String = "lossless"
)

data class TogglePlaybackResult(
    val paused: Boolean = false,
    val position: Double = 0.0
)

data class SavedRoom(
    val url: String,
    val label: String,
    val lastConnectedMs: Long = System.currentTimeMillis()
)

enum class AudioQuality(val value: String, val label: String) {
    STANDARD("standard", "标准"),
    HIGHER("higher", "极高"),
    EXHIGH("exhigh", "无损前级"),
    LOSSLESS("lossless", "无损 FLAC"),
    HIRES("hires", "Hi-Res")
}
