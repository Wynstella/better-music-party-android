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

    fun toSearchSong(): SearchSong = SearchSong(
        id = id,
        name = name,
        artists = artists,
        artistRefs = artistRefs,
        coverUrl = coverUrl,
        albumId = albumId,
        album = album.orEmpty(),
        duration = durationMs ?: length ?: 0L,
        durationMs = durationMs ?: length
    )
}

data class SearchSong(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val artistRefs: List<ArtistReference>? = null,
    val coverUrl: String? = null,
    val albumId: String? = null,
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

data class PrivateRadarRecommendations(
    val name: String = "私人雷达",
    val songs: List<SearchSong> = emptyList()
)

data class Playlist(
    val id: String = "",
    val name: String = ""
)

// --- Artist / Album / Song Detail Models ---

data class AlbumSummary(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val artistRefs: List<ArtistReference>? = null,
    val coverUrl: String? = null,
    val publishedAt: Long? = null,
    val songCount: Int = 0,
    val type: String? = null
) {
    val displayArtists: String
        get() = when {
            artists.isNotEmpty() -> artists.joinToString(" / ")
            !artistRefs.isNullOrEmpty() -> artistRefs.joinToString(" / ") { it.name }
            else -> "未知艺术家"
        }

    val formattedPublishDate: String?
        get() = publishedAt?.takeIf { it > 0L }?.let { ms ->
            runCatching {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(ms))
            }.getOrNull()
        }
}

data class ArtistDetail(
    val id: String = "",
    val name: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val songCount: Int = 0,
    val albumCount: Int = 0,
    val songs: List<SearchSong> = emptyList()
)

data class ArtistAlbumsResponse(
    val albums: List<AlbumSummary> = emptyList(),
    val hasMore: Boolean = false
)

data class ArtistFollowResponse(
    val followed: Boolean = false
)

data class AlbumDetail(
    val album: AlbumSummary = AlbumSummary(),
    val description: String = "",
    val songs: List<SearchSong> = emptyList()
)

data class SongDetailSong(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val artistRefs: List<ArtistReference>? = null,
    val coverUrl: String? = null,
    val albumId: String? = null,
    val album: String? = null
) {
    val displayArtists: String
        get() = artists.joinToString(" / ").ifBlank { "未知艺术家" }
}

data class SongDetailData(
    val song: SongDetailSong = SongDetailSong(),
    val similar: List<SongDetailSong> = emptyList(),
    val albumDescription: String = "",
    val credits: List<String> = emptyList(),
    val versions: List<String> = emptyList(),
    val count: Int = 0,
    val first: String? = null,
    val note: String = "",
    val blocked: Boolean = false
)

data class SongNoteRequest(
    val note: String
)

// --- Multi-platform Account Binding & Downloads ---

data class ListeningSyncRequest(
    val account: String,
    val enabled: Boolean
)

data class PlatformUser(
    val identifier: String = "",
    val name: String = ""
)

data class DownloadedSong(
    val id: String = "",
    val name: String = "",
    val artists: List<String> = emptyList(),
    val album: String? = null
)

data class DownloadLibraryResponse(
    val ids: List<String> = emptyList(),
    val tracks: List<DownloadedSong> = emptyList()
)

data class DownloadJob(
    val id: String = "",
    val name: String = "",
    val stage: String = "",
    val error: String? = null
)

// --- SignalR Queue, History & Chat ---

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
    val listeningSeconds: Long? = null,
    val sessionIds: List<String>? = null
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
