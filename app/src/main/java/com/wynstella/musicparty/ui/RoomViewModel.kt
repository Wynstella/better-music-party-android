package com.wynstella.musicparty.ui

import android.app.Application
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.gson.JsonElement
import com.wynstella.musicparty.MusicPartyApp
import com.wynstella.musicparty.core.lyrics.LyricLine
import com.wynstella.musicparty.core.lyrics.LyricParser
import com.wynstella.musicparty.core.model.AlbumDetail
import com.wynstella.musicparty.core.model.AlbumSummary
import com.wynstella.musicparty.core.model.ArtistDetail
import com.wynstella.musicparty.core.model.AudioQuality
import com.wynstella.musicparty.core.model.AutoPlayState
import com.wynstella.musicparty.core.model.DisplayPrefs
import com.wynstella.musicparty.core.model.DownloadJob
import com.wynstella.musicparty.core.model.DownloadedSong
import com.wynstella.musicparty.core.model.ListeningReportData
import com.wynstella.musicparty.core.model.ListeningSyncRequest
import com.wynstella.musicparty.core.model.Music
import com.wynstella.musicparty.core.model.MusicOrderAction
import com.wynstella.musicparty.core.model.NeteaseVisitorStatus
import com.wynstella.musicparty.core.model.PlatformUser
import com.wynstella.musicparty.core.model.PlayedSong
import com.wynstella.musicparty.core.model.Playlist
import com.wynstella.musicparty.core.model.RoomEvent
import com.wynstella.musicparty.core.model.RoomMember
import com.wynstella.musicparty.core.model.SavedRoom
import com.wynstella.musicparty.core.model.SearchSong
import com.wynstella.musicparty.core.model.SongDetailData
import com.wynstella.musicparty.core.model.SongNoteRequest
import com.wynstella.musicparty.core.model.User
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.core.signalr.HubSignal
import com.wynstella.musicparty.player.PlaybackController
import com.wynstella.musicparty.player.UsbDacState
import com.wynstella.musicparty.ui.theme.CoverColorExtractor
import com.wynstella.musicparty.ui.theme.CoverScenePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

sealed interface DetailDestination {
    data class Artist(val id: String, val nameHint: String = "") : DetailDestination
    data class Album(val id: String, val nameHint: String = "") : DetailDestination
    data class Song(val id: String, val nameHint: String = "") : DetailDestination
}

data class RoomUiState(
    val savedRooms: List<SavedRoom> = emptyList(),
    val lastRoomUrl: String = "",
    val forceLongPolling: Boolean = true,
    val trustSelfSignedCert: Boolean = true,
    val isConnecting: Boolean = false,
    val connectError: String? = null,

    val connectedBaseUrl: String? = null,
    val isHubConnected: Boolean = false,
    val isReconnecting: Boolean = false,
    val currentUser: User? = null,
    val isRoomOwner: Boolean = false,
    val musicServices: List<String> = listOf("NeteaseCloudMusic"),
    val bindInfo: Map<String, String> = emptyMap(),

    val nowPlaying: Music? = null,
    val enqueuerName: String = "",
    val roomPaused: Boolean = false,
    val likeCount: Int = 0,
    val hasLikedRoomSong: Boolean = false,
    val isNeteaseFavorited: Boolean = false,

    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val isPlaying: Boolean = false,
    val isLocalPaused: Boolean = false,
    val isMuted: Boolean = false,

    val lyrics: List<LyricLine> = emptyList(),
    val coverPalette: CoverScenePalette? = null,

    val queue: List<MusicOrderAction> = emptyList(),
    val history: List<PlayedSong> = emptyList(),
    val roomEvents: List<RoomEvent> = emptyList(),
    val unreadChatCount: Int = 0,
    val onlineUsers: List<RoomMember> = emptyList(),

    // Search & Discovery
    val recentSearches: List<String> = emptyList(),
    val searchKeyword: String = "",
    val searchResults: List<SearchSong> = emptyList(),
    val searchHasMore: Boolean = false,
    val isSearching: Boolean = false,
    val dailySongs: List<SearchSong> = emptyList(),
    val isDailyLoading: Boolean = false,
    val radarSongs: List<SearchSong> = emptyList(),
    val isRadarLoading: Boolean = false,
    val dailyHistoryDates: List<String> = emptyList(),
    val selectedHistoryDate: String = "",
    val dailyHistorySongs: List<SearchSong> = emptyList(),
    val activePlaylistService: String = "NeteaseCloudMusic",
    val playlists: List<Playlist> = emptyList(),
    val playlistPreviewCovers: Map<String, List<String>> = emptyMap(),
    val playlistPreviewLoading: Set<String> = emptySet(),
    val selectedPlaylistId: String? = null,
    val selectedPlaylistType: String? = null, // "daily" | "radar" | "custom"
    val selectedPlaylistTitle: String = "",
    val selectedPlaylistSubtitle: String = "",
    val selectedPlaylistSongs: List<SearchSong> = emptyList(),
    val isPlaylistLoading: Boolean = false,
    val selectedPlaylistPage: Int = 1,
    val selectedPlaylistHasMore: Boolean = false,
    val isPlaylistLoadingMore: Boolean = false,
    val isUploadingLocalTrack: Boolean = false,

    // Artist / Album / Song Detail Stack
    val detailStack: List<DetailDestination> = emptyList(),
    val isDetailLoading: Boolean = false,
    val artistDetail: ArtistDetail? = null,
    val artistAlbums: List<AlbumSummary> = emptyList(),
    val artistAlbumsHasMore: Boolean = false,
    val artistFollowed: Boolean = false,
    val albumDetail: AlbumDetail? = null,
    val albumSubscribed: Boolean = false,
    val songDetail: SongDetailData? = null,

    // Platform Binders (Bilibili / QQMusic) & Netease QR
    val neteaseStatus: NeteaseVisitorStatus = NeteaseVisitorStatus(),
    val qrBase64Image: String? = null,
    val qrStatusMessage: String? = null,
    val platformSearchResults: List<PlatformUser> = emptyList(),
    val isSearchingPlatformUser: Boolean = false,

    // Downloads (Room Owner)
    val downloadedSongs: List<DownloadedSong> = emptyList(),
    val downloadJobs: List<DownloadJob> = emptyList(),

    // Appearance & Settings
    val accentHex: String = "#24997a",
    val darkModeOverride: Boolean? = null,
    val audioQuality: AudioQuality = AudioQuality.LOSSLESS,
    val usbDacState: UsbDacState = UsbDacState(),
    val displayPrefs: DisplayPrefs = DisplayPrefs(),
    val autoPlayState: AutoPlayState = AutoPlayState(),
    val listeningReport: ListeningReportData? = null,
    val isReportLoading: Boolean = false,

    // In-app WebView for Reports / Portrait
    val activeWebViewPath: String? = null,
    val activeWebViewTitle: String = "",

    val toastMessage: String? = null
)

class RoomViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MusicPartyApp
    private val prefs = app.preferences
    private val hubClient = app.hubClient
    private val playbackController = PlaybackController(app)

    private var api: MusicPartyApi? = null
    private var qrPollJob: Job? = null
    private var reportListeningJob: Job? = null
    private var coverPrefetchJob: Job? = null

    private val _uiState = MutableStateFlow(
        RoomUiState(
            savedRooms = prefs.getSavedRooms(),
            lastRoomUrl = prefs.getLastRoomUrl(),
            forceLongPolling = prefs.isForceLongPolling(),
            trustSelfSignedCert = prefs.isTrustSelfSignedCert(),
            accentHex = prefs.getAccentPresetHex(),
            darkModeOverride = prefs.getDarkModeOverride(),
            audioQuality = prefs.getAudioQuality(),
            displayPrefs = prefs.getDisplayPrefs(),
            recentSearches = prefs.getRecentSearches()
        )
    )
    val uiState: StateFlow<RoomUiState> = _uiState.asStateFlow()

    init {
        observeHub()
        observePlayer()
        observeUsbDac()
    }

    private fun observeUsbDac() {
        viewModelScope.launch {
            app.usbDacManager.state.collect { dac ->
                _uiState.update { it.copy(usbDacState = dac) }
            }
        }
    }

    private fun observeHub() {
        viewModelScope.launch {
            hubClient.connected.collect { connected ->
                _uiState.update { it.copy(isHubConnected = connected) }
            }
        }
        viewModelScope.launch {
            hubClient.reconnecting.collect { reconnecting ->
                _uiState.update { it.copy(isReconnecting = reconnecting) }
            }
        }
        viewModelScope.launch {
            hubClient.signals.collect { signal ->
                handleHubSignal(signal)
            }
        }
    }

    private fun observePlayer() {
        viewModelScope.launch {
            playbackController.positionSec.collect { pos ->
                _uiState.update { it.copy(positionSec = pos) }
            }
        }
        viewModelScope.launch {
            playbackController.durationSec.collect { dur ->
                _uiState.update { it.copy(durationSec = dur) }
            }
        }
        viewModelScope.launch {
            playbackController.isPlaying.collect { playing ->
                _uiState.update { it.copy(isPlaying = playing) }
            }
        }
        viewModelScope.launch {
            playbackController.isLocalPaused.collect { paused ->
                _uiState.update { it.copy(isLocalPaused = paused) }
            }
        }
        viewModelScope.launch {
            playbackController.isMuted.collect { muted ->
                _uiState.update { it.copy(isMuted = muted) }
            }
        }
    }

    fun connectToRoom(rawUrl: String, forceLongPolling: Boolean, trustSelfSigned: Boolean = true) {
        if (rawUrl.isBlank()) {
            _uiState.update { it.copy(connectError = "请输入房间地址，例如 https://music.example.com") }
            return
        }
        val baseUrl = MusicPartyApi.normalizeBaseUrl(rawUrl)
        prefs.setLastRoomUrl(baseUrl)
        prefs.setForceLongPolling(forceLongPolling)
        prefs.setTrustSelfSignedCert(trustSelfSigned)
        app.rebuildHttpClient(trustSelfSigned)

        _uiState.update {
            it.copy(
                isConnecting = true,
                connectError = null,
                lastRoomUrl = baseUrl,
                forceLongPolling = forceLongPolling,
                trustSelfSignedCert = trustSelfSigned
            )
        }

        viewModelScope.launch {
            try {
                val roomApi = MusicPartyApi.create(baseUrl, app.okHttpClient)
                val profile = withContext(Dispatchers.IO) { roomApi.getProfile() }
                api = roomApi
                prefs.saveRoom(baseUrl)
                app.cookieJar.syncAllToWebView(baseUrl)

                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectedBaseUrl = baseUrl,
                        currentUser = profile,
                        savedRooms = prefs.getSavedRooms()
                    )
                }

                playbackController.ensureConnected()
                hubClient.connect(baseUrl, forceLongPolling, trustSelfSigned)
                refreshNeteaseStatus()
                loadMusicServicesAndBindInfo()
                loadAutoPlay()
                startListeningReporter()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectError = "连接失败：${t.localizedMessage ?: "请检查房间地址与网络"}"
                    )
                }
            }
        }
    }

    fun manualReconnectNow() {
        hubClient.wakeAndResyncNow("manual")
        playbackController.resyncToRoomNow()
        showToast("正在即时重连并同步房间状态…")
    }

    fun disconnectRoom() {
        reportListeningJob?.cancel()
        qrPollJob?.cancel()
        coverPrefetchJob?.cancel()
        hubClient.disconnect()
        playbackController.onPlaybackStopped()
        api = null
        _uiState.update {
            it.copy(
                connectedBaseUrl = null,
                isHubConnected = false,
                isReconnecting = false,
                nowPlaying = null,
                lyrics = emptyList(),
                coverPalette = null,
                queue = emptyList(),
                history = emptyList(),
                roomEvents = emptyList(),
                onlineUsers = emptyList(),
                detailStack = emptyList(),
                searchKeyword = "",
                searchResults = emptyList(),
                searchHasMore = false,
                dailySongs = emptyList(),
                isDailyLoading = false,
                radarSongs = emptyList(),
                isRadarLoading = false,
                dailyHistoryDates = emptyList(),
                selectedHistoryDate = "",
                dailyHistorySongs = emptyList(),
                playlists = emptyList(),
                playlistPreviewCovers = emptyMap(),
                playlistPreviewLoading = emptySet(),
                selectedPlaylistId = null,
                selectedPlaylistType = null,
                selectedPlaylistTitle = "",
                selectedPlaylistSubtitle = "",
                selectedPlaylistSongs = emptyList(),
                selectedPlaylistPage = 1,
                selectedPlaylistHasMore = false,
                isPlaylistLoading = false,
                isPlaylistLoadingMore = false,
                downloadedSongs = emptyList(),
                downloadJobs = emptyList(),
                listeningReport = null
            )
        }
    }

    fun removeSavedRoom(url: String) {
        prefs.removeRoom(url)
        _uiState.update { it.copy(savedRooms = prefs.getSavedRooms()) }
    }

    private fun handleHubSignal(signal: HubSignal) {
        val baseUrl = _uiState.value.connectedBaseUrl ?: return
        when (signal) {
            is HubSignal.NowPlaying -> {
                val prev = _uiState.value.nowPlaying
                val isSameTrack = prev != null &&
                    prev.id == signal.music.id &&
                    prev.playbackId == signal.music.playbackId &&
                    prev.url == signal.music.url

                if (isSameTrack) {
                    _uiState.update {
                        it.copy(
                            nowPlaying = signal.music,
                            enqueuerName = signal.enqueuerName,
                            roomPaused = signal.paused,
                            likeCount = signal.likeCount,
                            hasLikedRoomSong = signal.hasLiked
                        )
                    }
                    playbackController.playNowPlaying(baseUrl, signal.music, signal.playedTime, signal.paused)
                } else {
                    val parsedLyrics = LyricParser.parse(
                        mainLrc = signal.music.lyrics,
                        translatedLrc = signal.music.translatedLyrics,
                        romanLrc = signal.music.romanLyrics,
                        wordLrc = signal.music.wordLyrics
                    )
                    _uiState.update {
                        it.copy(
                            nowPlaying = signal.music,
                            enqueuerName = signal.enqueuerName,
                            roomPaused = signal.paused,
                            likeCount = signal.likeCount,
                            hasLikedRoomSong = signal.hasLiked,
                            lyrics = parsedLyrics,
                            isNeteaseFavorited = false
                        )
                    }
                    playbackController.playNowPlaying(baseUrl, signal.music, signal.playedTime, signal.paused)
                    extractCoverPalette(baseUrl, signal.music.coverUrl)
                    checkNeteaseFavoriteStatus(signal.music.id)
                }
            }

            is HubSignal.RoomPlaybackState -> {
                _uiState.update { it.copy(roomPaused = signal.paused) }
                playbackController.onRoomPlaybackState(signal.paused, signal.position)
            }

            is HubSignal.PlaybackPosition -> {
                playbackController.onHeartbeatPosition(signal.playbackId, signal.seconds)
            }

            is HubSignal.PlaybackStopped -> {
                playbackController.onPlaybackStopped()
                _uiState.update {
                    it.copy(nowPlaying = null, lyrics = emptyList(), roomPaused = false)
                }
            }

            is HubSignal.CurrentSongLiked -> {
                val myId = _uiState.value.currentUser?.id
                _uiState.update {
                    it.copy(
                        likeCount = signal.count,
                        hasLikedRoomSong = it.hasLikedRoomSong || (myId != null && myId == signal.userId)
                    )
                }
            }

            is HubSignal.OwnerChanged -> {
                _uiState.update { it.copy(isRoomOwner = signal.isOwner) }
                if (signal.isOwner) loadDownloadsAndJobs()
            }

            is HubSignal.QueueUpdated -> {
                _uiState.update { it.copy(queue = signal.entries) }
            }

            is HubSignal.HistoryUpdated -> {
                _uiState.update { it.copy(history = signal.entries) }
            }

            is HubSignal.RoomEventsBatch -> {
                val myId = _uiState.value.currentUser?.id
                _uiState.update { st ->
                    val merged = if (signal.isLive) {
                        (st.roomEvents + signal.events).distinctBy { it.id }.takeLast(120)
                    } else {
                        signal.events.takeLast(120)
                    }
                    val newLiveChats = if (signal.isLive) {
                        signal.events.count { it.kind == "chat" && it.userId != myId }
                    } else 0
                    st.copy(
                        roomEvents = merged,
                        unreadChatCount = (st.unreadChatCount + newLiveChats).coerceAtMost(99)
                    )
                }
            }

            is HubSignal.OnlineUsersUpdated -> {
                _uiState.update { it.copy(onlineUsers = signal.users) }
            }

            is HubSignal.MusicCut -> {
                showToast("${signal.operatorName} 切歌了")
            }

            is HubSignal.GlobalMessage -> showToast(signal.content)
            is HubSignal.Abort -> showToast(signal.message)
            is HubSignal.PreparedChanged -> Unit
        }
    }

    private fun extractCoverPalette(baseUrl: String, coverUrl: String?) {
        val resolved = MusicPartyApi.resolveRelativeUrl(baseUrl, coverUrl) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(app)
                    .data(resolved)
                    .allowHardware(false)
                    .size(256)
                    .build()
                val res = app.imageLoader.execute(req)
                val bmp = (res as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
                if (bmp != null) {
                    val extracted = CoverColorExtractor.extract(bmp)
                    if (extracted != null) {
                        _uiState.update { it.copy(coverPalette = extracted) }
                    }
                }
            }
        }
    }

    private fun checkNeteaseFavoriteStatus(songId: String) {
        val roomApi = api ?: return
        if (songId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val resp = roomApi.getNeteaseFavoriteStatus(songId)
                _uiState.update { it.copy(isNeteaseFavorited = resp.liked) }
            }
        }
    }

    private fun startListeningReporter() {
        reportListeningJob?.cancel()
        reportListeningJob = viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val playbackId = _uiState.value.nowPlaying?.playbackId
                if (_uiState.value.isPlaying && playbackId != null) {
                    hubClient.reportListening(playbackId, playbackController.currentPositionSeconds())
                }
            }
        }
    }

    // --- Playback & Room Controls ---

    fun toggleLocalPause() = playbackController.toggleLocalPause()
    fun toggleMute() = playbackController.toggleMute()
    fun resyncToRoom() {
        hubClient.wakeAndResyncNow("manual")
        playbackController.resyncToRoomNow()
        showToast("已对齐房间进度")
    }

    fun toggleRoomPlayback() {
        viewModelScope.launch {
            runCatching { hubClient.toggleRoomPlayback() }
                .onFailure { showToast("操作失败：${it.localizedMessage}") }
        }
    }

    fun nextSong() {
        viewModelScope.launch {
            runCatching { hubClient.nextSong() }
                .onFailure { showToast("切歌失败：${it.localizedMessage}") }
        }
    }

    fun seekRoomTo(seconds: Double) {
        val playbackId = _uiState.value.nowPlaying?.playbackId ?: return
        viewModelScope.launch {
            runCatching { hubClient.seekTo(playbackId, seconds) }
                .onFailure { showToast("调整进度失败：${it.localizedMessage}") }
        }
    }

    fun likeCurrentSong() {
        val playbackId = _uiState.value.nowPlaying?.playbackId ?: return
        viewModelScope.launch {
            runCatching {
                val count = hubClient.likeCurrentSong(playbackId)
                _uiState.update { it.copy(likeCount = count, hasLikedRoomSong = true) }
            }.onFailure { showToast("点赞失败") }
        }
    }

    fun toggleNeteaseFavorite(songIdOverride: String? = null) {
        val songId = songIdOverride ?: _uiState.value.nowPlaying?.id ?: return
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                roomApi.toggleNeteaseLike(songId)
                if (songId == _uiState.value.nowPlaying?.id) {
                    _uiState.update { it.copy(isNeteaseFavorited = !it.isNeteaseFavorited) }
                    showToast(if (_uiState.value.isNeteaseFavorited) "已同步红心到网易云" else "已取消网易云红心")
                } else {
                    showToast("已切换网易云红心")
                }
            }.onFailure { showToast("请先在设置页扫码绑定网易云账号") }
        }
    }

    fun topQueuedSong(actionId: String) {
        viewModelScope.launch {
            runCatching { hubClient.topSong(actionId) }
                .onFailure { showToast("置顶失败：${it.localizedMessage}") }
        }
    }

    fun moveQueuedSong(actionId: String, targetActionId: String, after: Boolean) {
        viewModelScope.launch {
            runCatching { hubClient.moveQueuedSong(actionId, targetActionId, after) }
                .onFailure { showToast("移动失败：${it.localizedMessage}") }
        }
    }

    fun removeQueuedSong(actionId: String) {
        viewModelScope.launch {
            runCatching { hubClient.removeQueuedSong(actionId) }
                .onFailure { showToast("移除失败：${it.localizedMessage}") }
        }
    }

    fun enqueueSong(songId: String, songName: String, apiName: String = "NeteaseCloudMusic") {
        viewModelScope.launch {
            runCatching {
                hubClient.enqueueMusic(songId, apiName)
                showToast("已点歌：$songName")
            }.onFailure {
                showToast("点歌失败：${it.localizedMessage}")
            }
        }
    }

    fun sendChat(content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            runCatching { hubClient.chatSay(trimmed) }
                .onFailure { showToast("发送失败") }
        }
    }

    fun reactChat(eventId: String) {
        viewModelScope.launch {
            runCatching { hubClient.reactChat(eventId) }
        }
    }

    fun renameUser(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                hubClient.rename(trimmed)
                _uiState.update { st ->
                    st.copy(currentUser = st.currentUser?.copy(name = trimmed))
                }
                showToast("昵称已更新为 $trimmed")
            }.onFailure { showToast("修改昵称失败") }
        }
    }

    // --- Detail Navigation: Artist / Album / Song ---

    fun openArtistDetail(artistId: String, nameHint: String = "") {
        if (artistId.isBlank()) return
        val dest = DetailDestination.Artist(artistId, nameHint)
        _uiState.update {
            it.copy(
                detailStack = it.detailStack + dest,
                isDetailLoading = true,
                artistDetail = null,
                artistAlbums = emptyList(),
                artistAlbumsHasMore = false,
                artistFollowed = false
            )
        }
        loadArtistData(artistId)
    }

    private fun loadArtistData(artistId: String) {
        val roomApi = api ?: return
        viewModelScope.launch {
            val detail = runCatching { withContext(Dispatchers.IO) { roomApi.getArtistDetail(artistId) } }.getOrNull()
            val albumsResp = runCatching { withContext(Dispatchers.IO) { roomApi.getArtistAlbums(artistId, 0) } }.getOrNull()
            val followResp = runCatching { withContext(Dispatchers.IO) { roomApi.getArtistFollow(artistId) } }.getOrNull()
            _uiState.update {
                it.copy(
                    isDetailLoading = false,
                    artistDetail = detail,
                    artistAlbums = albumsResp?.albums.orEmpty(),
                    artistAlbumsHasMore = albumsResp?.hasMore == true,
                    artistFollowed = followResp?.followed == true
                )
            }
            if (detail == null) showToast("读取作者详情失败")
        }
    }

    fun loadMoreArtistAlbums() {
        val roomApi = api ?: return
        val artistId = _uiState.value.artistDetail?.id ?: return
        val offset = _uiState.value.artistAlbums.size
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getArtistAlbums(artistId, offset) }
                .onSuccess { resp ->
                    _uiState.update {
                        it.copy(
                            artistAlbums = (it.artistAlbums + resp.albums).distinctBy { a -> a.id },
                            artistAlbumsHasMore = resp.hasMore
                        )
                    }
                }
        }
    }

    fun toggleArtistFollow() {
        val roomApi = api ?: return
        val artistId = _uiState.value.artistDetail?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.toggleArtistFollow(artistId) }
                .onSuccess { resp ->
                    _uiState.update { it.copy(artistFollowed = resp.followed) }
                    showToast(if (resp.followed) "已关注该作者" else "已取消关注")
                }
                .onFailure { showToast("关注操作需先登录网易云账号") }
        }
    }

    fun openAlbumDetail(albumId: String, nameHint: String = "") {
        if (albumId.isBlank()) return
        val dest = DetailDestination.Album(albumId, nameHint)
        _uiState.update {
            it.copy(
                detailStack = it.detailStack + dest,
                isDetailLoading = true,
                albumDetail = null,
                albumSubscribed = false
            )
        }
        loadAlbumData(albumId)
    }

    private fun loadAlbumData(albumId: String) {
        val roomApi = api ?: return
        viewModelScope.launch {
            val detail = runCatching { withContext(Dispatchers.IO) { roomApi.getAlbumDetail(albumId) } }.getOrNull()
            val subRaw = runCatching { withContext(Dispatchers.IO) { roomApi.getAlbumSubscription(albumId) } }.getOrNull()
            _uiState.update {
                it.copy(
                    isDetailLoading = false,
                    albumDetail = detail,
                    albumSubscribed = parseBooleanJson(subRaw)
                )
            }
            if (detail == null) showToast("读取专辑详情失败")
        }
    }

    fun toggleAlbumSubscription() {
        val roomApi = api ?: return
        val albumId = _uiState.value.albumDetail?.album?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.toggleAlbumSubscription(albumId) }
                .onSuccess { raw ->
                    val sub = parseBooleanJson(raw)
                    _uiState.update { it.copy(albumSubscribed = sub) }
                    showToast(if (sub) "已收藏专辑" else "已取消收藏专辑")
                }
                .onFailure { showToast("收藏专辑需先登录网易云账号") }
        }
    }

    fun openSongDetail(songId: String, nameHint: String = "") {
        if (songId.isBlank()) return
        val dest = DetailDestination.Song(songId, nameHint)
        _uiState.update {
            it.copy(
                detailStack = it.detailStack + dest,
                isDetailLoading = true,
                songDetail = null
            )
        }
        loadSongData(songId)
    }

    private fun loadSongData(songId: String) {
        val roomApi = api ?: return
        viewModelScope.launch {
            val detail = runCatching { withContext(Dispatchers.IO) { roomApi.getSongDetail(songId) } }.getOrNull()
            _uiState.update {
                it.copy(
                    isDetailLoading = false,
                    songDetail = detail
                )
            }
            if (detail == null) showToast("读取歌曲详情失败")
        }
    }

    fun saveSongNote(songId: String, note: String) {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.saveSongNote(songId, SongNoteRequest(note)) }
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(songDetail = st.songDetail?.copy(note = note))
                    }
                    showToast("房间备注已保存")
                }
                .onFailure { showToast("保存备注失败") }
        }
    }

    fun toggleSongBlock(songId: String, enabled: Boolean) {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.toggleSongBlock(songId, enabled) }
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(songDetail = st.songDetail?.copy(blocked = enabled))
                    }
                    showToast(if (enabled) "已屏蔽该曲目（续播将跳过）" else "已取消屏蔽")
                }
                .onFailure { showToast("更新屏蔽状态失败") }
        }
    }

    fun popDetail() {
        val current = _uiState.value.detailStack
        if (current.isEmpty()) return
        val next = current.dropLast(1)
        _uiState.update { it.copy(detailStack = next) }
        when (val top = next.lastOrNull()) {
            is DetailDestination.Artist -> loadArtistData(top.id)
            is DetailDestination.Album -> loadAlbumData(top.id)
            is DetailDestination.Song -> loadSongData(top.id)
            null -> Unit
        }
    }

    fun closeAllDetails() {
        _uiState.update { it.copy(detailStack = emptyList()) }
    }

    private fun parseBooleanJson(el: JsonElement?): Boolean {
        if (el == null || el.isJsonNull) return false
        if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) return el.asBoolean
        if (el.isJsonObject) {
            val obj = el.asJsonObject
            for (key in listOf("subscribed", "followed", "liked", "enabled", "value")) {
                if (obj.has(key) && obj.get(key).isJsonPrimitive) {
                    return runCatching { obj.get(key).asBoolean }.getOrDefault(false)
                }
            }
        }
        return false
    }

    // --- Catalog / Search / Daily / History / Playlists / Local Upload ---

    fun searchSongs(keyword: String, loadMore: Boolean = false) {
        val roomApi = api ?: return
        val q = keyword.trim()
        if (q.isEmpty()) return
        val offset = if (loadMore) _uiState.value.searchResults.size else 0
        val updatedHistory = if (!loadMore) prefs.addRecentSearch(q) else _uiState.value.recentSearches
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    searchKeyword = q,
                    recentSearches = updatedHistory,
                    searchResults = if (loadMore) it.searchResults else emptyList()
                )
            }
            runCatching {
                withContext(Dispatchers.IO) { roomApi.searchNeteaseSongs(q, offset) }
            }.onSuccess { resp ->
                _uiState.update { st ->
                    val merged = if (loadMore) (st.searchResults + resp.songs).distinctBy { it.id } else resp.songs
                    st.copy(isSearching = false, searchResults = merged, searchHasMore = resp.hasMore)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isSearching = false) }
                showToast("搜索失败：${err.localizedMessage}")
            }
        }
    }

    private fun extractDistinctCovers(urls: List<String?>): List<String> =
        urls.mapNotNull { it?.trim()?.takeIf { s -> s.isNotEmpty() } }.distinct().take(4)

    fun playlistCoverKey(type: String, id: String, apiName: String = _uiState.value.activePlaylistService): String =
        when (type) {
            "daily" -> "daily"
            "radar" -> "radar"
            else -> "custom:$apiName:$id"
        }

    fun loadDailyRecommendations(silent: Boolean = false) {
        val roomApi = api ?: return
        val key = "daily"
        _uiState.update {
            it.copy(
                isDailyLoading = true,
                playlistPreviewLoading = it.playlistPreviewLoading + key,
                isPlaylistLoading = if (it.selectedPlaylistType == "daily") true else it.isPlaylistLoading
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getNeteaseDaily() }
                .onSuccess { resp ->
                    val covers = extractDistinctCovers(resp.songs.map { it.coverUrl })
                    _uiState.update { st ->
                        st.copy(
                            dailySongs = resp.songs,
                            isDailyLoading = false,
                            playlistPreviewCovers = st.playlistPreviewCovers + (key to covers),
                            playlistPreviewLoading = st.playlistPreviewLoading - key,
                            selectedPlaylistSongs = if (st.selectedPlaylistType == "daily") resp.songs else st.selectedPlaylistSongs,
                            isPlaylistLoading = if (st.selectedPlaylistType == "daily") false else st.isPlaylistLoading
                        )
                    }
                }
                .onFailure {
                    _uiState.update { st ->
                        st.copy(
                            isDailyLoading = false,
                            playlistPreviewLoading = st.playlistPreviewLoading - key,
                            isPlaylistLoading = if (st.selectedPlaylistType == "daily") false else st.isPlaylistLoading
                        )
                    }
                    if (!silent) showToast("获取今日日推需先扫码登录网易云")
                }
        }
    }

    fun loadPrivateRadar(silent: Boolean = false) {
        val roomApi = api ?: return
        val key = "radar"
        _uiState.update {
            it.copy(
                isRadarLoading = true,
                playlistPreviewLoading = it.playlistPreviewLoading + key,
                isPlaylistLoading = if (it.selectedPlaylistType == "radar") true else it.isPlaylistLoading
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getNeteasePrivateRadar() }
                .onSuccess { resp ->
                    val covers = extractDistinctCovers(resp.songs.map { it.coverUrl })
                    _uiState.update { st ->
                        st.copy(
                            radarSongs = resp.songs,
                            isRadarLoading = false,
                            playlistPreviewCovers = st.playlistPreviewCovers + (key to covers),
                            playlistPreviewLoading = st.playlistPreviewLoading - key,
                            selectedPlaylistSongs = if (st.selectedPlaylistType == "radar") resp.songs else st.selectedPlaylistSongs,
                            isPlaylistLoading = if (st.selectedPlaylistType == "radar") false else st.isPlaylistLoading
                        )
                    }
                }
                .onFailure {
                    _uiState.update { st ->
                        st.copy(
                            isRadarLoading = false,
                            playlistPreviewLoading = st.playlistPreviewLoading - key,
                            isPlaylistLoading = if (st.selectedPlaylistType == "radar") false else st.isPlaylistLoading
                        )
                    }
                    if (!silent) showToast("获取私人雷达需先扫码登录网易云")
                }
        }
    }

    fun loadDailyHistoryDates() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getDailyHistoryDates() }
                .onSuccess { dates ->
                    val first = dates.firstOrNull().orEmpty()
                    _uiState.update { it.copy(dailyHistoryDates = dates, selectedHistoryDate = first) }
                    if (first.isNotBlank()) loadDailyHistorySongs(first)
                }
                .onFailure { showToast("获取历史日推需先登录网易云") }
        }
    }

    fun loadDailyHistorySongs(date: String) {
        val roomApi = api ?: return
        _uiState.update { it.copy(selectedHistoryDate = date) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getDailyHistorySongs(date) }
                .onSuccess { resp -> _uiState.update { it.copy(dailyHistorySongs = resp.songs) } }
                .onFailure { showToast("读取历史日推失败") }
        }
    }

    fun loadMyPlaylists(apiName: String = _uiState.value.activePlaylistService, forceRefreshPreviews: Boolean = false) {
        val roomApi = api ?: return
        _uiState.update {
            it.copy(
                activePlaylistService = apiName,
                selectedPlaylistId = null,
                selectedPlaylistType = null,
                selectedPlaylistTitle = "",
                selectedPlaylistSubtitle = "",
                selectedPlaylistSongs = emptyList(),
                selectedPlaylistHasMore = false
            )
        }
        if (apiName == "NeteaseCloudMusic") {
            if (forceRefreshPreviews || _uiState.value.dailySongs.isEmpty()) {
                loadDailyRecommendations(silent = true)
            }
            if (forceRefreshPreviews || _uiState.value.radarSongs.isEmpty()) {
                loadPrivateRadar(silent = true)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getMyPlaylists(apiName) }
                .onSuccess { list ->
                    _uiState.update { it.copy(playlists = list) }
                    prefetchCustomPlaylistCovers(apiName, list, forceRefreshPreviews)
                }
                .onFailure {
                    if (apiName != "NeteaseCloudMusic") {
                        showToast("读取 $apiName 歌单需先绑定对应账号")
                    }
                }
        }
    }

    private fun prefetchCustomPlaylistCovers(apiName: String, list: List<Playlist>, force: Boolean) {
        val roomApi = api ?: return
        coverPrefetchJob?.cancel()
        val targets = list
            .filterNot { it.name.replace("\\s".toRegex(), "").contains("私人雷达") }
            .take(24)
        val semaphore = Semaphore(3)
        coverPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            for (pl in targets) {
                val key = playlistCoverKey("custom", pl.id, apiName)
                if (!force && _uiState.value.playlistPreviewCovers.containsKey(key)) continue
                launch {
                    semaphore.withPermit {
                        _uiState.update { it.copy(playlistPreviewLoading = it.playlistPreviewLoading + key) }
                        runCatching { roomApi.getPlaylistMusics(apiName, pl.id, 1) }
                            .onSuccess { songs ->
                                val covers = extractDistinctCovers(songs.map { it.coverUrl })
                                _uiState.update { st ->
                                    st.copy(
                                        playlistPreviewCovers = st.playlistPreviewCovers + (key to covers),
                                        playlistPreviewLoading = st.playlistPreviewLoading - key
                                    )
                                }
                            }
                            .onFailure {
                                _uiState.update { st ->
                                    st.copy(playlistPreviewLoading = st.playlistPreviewLoading - key)
                                }
                            }
                    }
                }
            }
        }
    }

    fun openDailyPlaylist() {
        val cached = _uiState.value.dailySongs
        _uiState.update {
            it.copy(
                selectedPlaylistId = "daily",
                selectedPlaylistType = "daily",
                selectedPlaylistTitle = "今日日推",
                selectedPlaylistSubtitle = "每日更新",
                selectedPlaylistSongs = cached,
                selectedPlaylistHasMore = false,
                isPlaylistLoading = cached.isEmpty()
            )
        }
        if (cached.isEmpty()) loadDailyRecommendations(silent = false)
        if (_uiState.value.dailyHistoryDates.isEmpty()) loadDailyHistoryDates()
    }

    fun openPrivateRadarPlaylist() {
        val cached = _uiState.value.radarSongs
        _uiState.update {
            it.copy(
                selectedPlaylistId = "radar",
                selectedPlaylistType = "radar",
                selectedPlaylistTitle = "私人雷达",
                selectedPlaylistSubtitle = "根据你的听歌偏好",
                selectedPlaylistSongs = cached,
                selectedPlaylistHasMore = false,
                isPlaylistLoading = cached.isEmpty()
            )
        }
        if (cached.isEmpty()) loadPrivateRadar(silent = false)
    }

    fun openCustomPlaylist(playlist: Playlist, apiName: String = _uiState.value.activePlaylistService) {
        val roomApi = api ?: return
        val subtitle = if (apiName == "NeteaseCloudMusic") "我的网易云歌单" else "${apiName}歌单"
        val key = playlistCoverKey("custom", playlist.id, apiName)
        _uiState.update {
            it.copy(
                selectedPlaylistId = playlist.id,
                selectedPlaylistType = "custom",
                selectedPlaylistTitle = playlist.name,
                selectedPlaylistSubtitle = subtitle,
                selectedPlaylistSongs = emptyList(),
                selectedPlaylistPage = 1,
                selectedPlaylistHasMore = false,
                isPlaylistLoading = true
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getPlaylistMusics(apiName, playlist.id, 1) }
                .onSuccess { songs ->
                    val converted = songs.map { it.toSearchSong() }
                    val covers = extractDistinctCovers(songs.map { it.coverUrl })
                    _uiState.update { st ->
                        if (st.selectedPlaylistId != playlist.id) st
                        else st.copy(
                            selectedPlaylistSongs = converted,
                            selectedPlaylistPage = 2,
                            selectedPlaylistHasMore = songs.size >= 10,
                            isPlaylistLoading = false,
                            playlistPreviewCovers = if (covers.isNotEmpty()) st.playlistPreviewCovers + (key to covers) else st.playlistPreviewCovers
                        )
                    }
                }
                .onFailure {
                    _uiState.update { st ->
                        if (st.selectedPlaylistId != playlist.id) st else st.copy(isPlaylistLoading = false)
                    }
                    showToast("读取歌单曲目失败")
                }
        }
    }

    fun loadMorePlaylistSongs() {
        val st = _uiState.value
        if (st.selectedPlaylistType != "custom" || !st.selectedPlaylistHasMore || st.isPlaylistLoadingMore) return
        val playlistId = st.selectedPlaylistId ?: return
        val apiName = st.activePlaylistService
        val page = st.selectedPlaylistPage
        val roomApi = api ?: return
        _uiState.update { it.copy(isPlaylistLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getPlaylistMusics(apiName, playlistId, page) }
                .onSuccess { more ->
                    val converted = more.map { it.toSearchSong() }
                    _uiState.update { cur ->
                        if (cur.selectedPlaylistId != playlistId) cur
                        else cur.copy(
                            selectedPlaylistSongs = (cur.selectedPlaylistSongs + converted).distinctBy { it.id },
                            selectedPlaylistPage = page + 1,
                            selectedPlaylistHasMore = more.size >= 10,
                            isPlaylistLoadingMore = false
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isPlaylistLoadingMore = false) }
                    showToast("加载更多歌曲失败")
                }
        }
    }

    /**
     * 上传本地音频文件（可选附带 .lrc 歌词）到 POST /api/local-tracks
     */
    fun uploadLocalTrack(audioUri: Uri, lyricUri: Uri? = null) {
        val baseUrl = _uiState.value.connectedBaseUrl ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isUploadingLocalTrack = true) }
            try {
                val cr = app.contentResolver
                val audioName = resolveFileName(audioUri) ?: "track.mp3"
                val audioBytes = cr.openInputStream(audioUri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取音频文件")
                val url = MusicPartyApi.normalizeBaseUrl(baseUrl) + "api/local-tracks"

                val reqBuilder = Request.Builder().url(url)
                if (lyricUri != null) {
                    val lyricName = resolveFileName(lyricUri) ?: "lyrics.lrc"
                    val lyricBytes = cr.openInputStream(lyricUri)?.use { it.readBytes() }
                    val multi = MultipartBody.Builder().setType(MultipartBody.FORM)
                        .addFormDataPart("audio", audioName, audioBytes.toRequestBody("application/octet-stream".toMediaTypeOrNull()))
                    if (lyricBytes != null) {
                        multi.addFormDataPart("lyrics", lyricName, lyricBytes.toRequestBody("text/plain".toMediaTypeOrNull()))
                    }
                    reqBuilder.post(multi.build())
                } else {
                    val encodedName = URLEncoder.encode(audioName, "UTF-8").replace("+", "%20")
                    reqBuilder
                        .header("X-Track-Filename", encodedName)
                        .post(audioBytes.toRequestBody("application/octet-stream".toMediaTypeOrNull()))
                }

                app.okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                }
                _uiState.update { it.copy(isUploadingLocalTrack = false) }
                showToast("本地曲目已加入待播：$audioName")
            } catch (t: Throwable) {
                _uiState.update { it.copy(isUploadingLocalTrack = false) }
                showToast("本地上传失败：${t.localizedMessage ?: "请检查文件格式"}")
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        return runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    // --- Downloads (Room Owner) ---

    fun loadDownloadsAndJobs() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val lib = runCatching { roomApi.getDownloads() }.getOrNull()
            val songs = lib?.tracks?.mapIndexed { i, t -> if (t.id.isBlank()) t.copy(id = lib.ids.getOrElse(i) { "$i" }) else t }.orEmpty()
            val jobs = runCatching { roomApi.getDownloadJobs() }.getOrDefault(emptyList())
            _uiState.update { it.copy(downloadedSongs = songs, downloadJobs = jobs) }
        }
    }

    fun requestSongDownload(songId: String, songName: String = "") {
        val roomApi = api ?: return
        val label = songName.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.requestDownload(listOf(songId)) }
                .onSuccess {
                    showToast("已提交服务器端下载任务$label")
                    loadDownloadsAndJobs()
                }
                .onFailure { showToast("下载请求失败（仅房主可用）") }
        }
    }

    // --- Multi-Platform Binding & Netease QR ---

    fun loadMusicServicesAndBindInfo() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val services = runCatching { roomApi.getMusicServices() }.getOrDefault(listOf("NeteaseCloudMusic"))
            val binds = runCatching { roomApi.getBindInfo() }.getOrDefault(emptyMap())
            _uiState.update { it.copy(musicServices = services, bindInfo = binds) }
        }
    }

    fun searchPlatformUsers(apiName: String, keyword: String) {
        val roomApi = api ?: return
        val q = keyword.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingPlatformUser = true) }
            runCatching { withContext(Dispatchers.IO) { roomApi.searchPlatformUser(apiName, q) } }
                .onSuccess { users ->
                    _uiState.update { it.copy(isSearchingPlatformUser = false, platformSearchResults = users) }
                }
                .onFailure {
                    _uiState.update { it.copy(isSearchingPlatformUser = false) }
                    showToast("搜索账号失败")
                }
        }
    }

    fun bindPlatformAccount(apiName: String, identifier: String) {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.bindPlatformAccount(apiName, identifier) }
                .onSuccess {
                    showToast("已绑定 $apiName 账号")
                    loadMusicServicesAndBindInfo()
                    if (_uiState.value.activePlaylistService == apiName) {
                        loadMyPlaylists(apiName, forceRefreshPreviews = true)
                    }
                }
                .onFailure { showToast("绑定失败") }
        }
    }

    fun setNeteaseListeningSync(enabled: Boolean) {
        val roomApi = api ?: return
        val account = _uiState.value.neteaseStatus.account ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.setNeteaseListeningSync(ListeningSyncRequest(account, enabled)) }
                .onSuccess {
                    _uiState.update { st ->
                        st.copy(neteaseStatus = st.neteaseStatus.copy(syncEnabled = enabled))
                    }
                    showToast(if (enabled) "已开启网易云听歌打卡同步" else "已关闭网易云听歌同步")
                }
                .onFailure { showToast("同步设置更新失败") }
        }
    }

    fun refreshNeteaseStatus() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getNeteaseVisitorStatus() }
                .onSuccess { status -> _uiState.update { it.copy(neteaseStatus = status) } }
        }
    }

    fun startNeteaseQrLogin() {
        val roomApi = api ?: return
        qrPollJob?.cancel()
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { roomApi.startNeteaseQrLogin() }
            }.onSuccess { resp ->
                _uiState.update {
                    it.copy(qrBase64Image = resp.image, qrStatusMessage = "请使用网易云音乐 App 扫码登录")
                }
                startQrPolling()
            }.onFailure {
                showToast("无法获取二维码：${it.localizedMessage}")
            }
        }
    }

    private fun startQrPolling() {
        val roomApi = api ?: return
        qrPollJob?.cancel()
        qrPollJob = viewModelScope.launch {
            repeat(60) {
                delay(2500L)
                val poll = runCatching {
                    withContext(Dispatchers.IO) { roomApi.pollNeteaseQrLogin() }
                }.getOrNull() ?: return@repeat

                when (poll.state.lowercase()) {
                    "success", "authenticated", "ok" -> {
                        _uiState.update {
                            it.copy(qrBase64Image = null, qrStatusMessage = "已登录：${poll.name.orEmpty()}")
                        }
                        refreshNeteaseStatus()
                        loadMusicServicesAndBindInfo()
                        loadAutoPlay()
                        loadMyPlaylists("NeteaseCloudMusic", forceRefreshPreviews = true)
                        showToast("网易云登录成功")
                        return@launch
                    }
                    "expired" -> {
                        _uiState.update { it.copy(qrStatusMessage = "二维码已过期，请重新生成") }
                        return@launch
                    }
                    "confirming", "scanned" -> {
                        _uiState.update { it.copy(qrStatusMessage = "已扫码，请在网易云客户端确认登录") }
                    }
                }
            }
        }
    }

    fun dismissQrDialog() {
        qrPollJob?.cancel()
        _uiState.update { it.copy(qrBase64Image = null, qrStatusMessage = null) }
    }

    // --- Theme, Quality & WebView ---

    fun selectAccentPreset(hex: String) {
        prefs.setAccentPresetHex(hex)
        _uiState.update { it.copy(accentHex = hex) }
    }

    fun setDarkModeOverride(dark: Boolean?) {
        prefs.setDarkModeOverride(dark)
        _uiState.update { it.copy(darkModeOverride = dark) }
    }

    fun updateDisplayPrefs(transform: (DisplayPrefs) -> DisplayPrefs) {
        val next = transform(_uiState.value.displayPrefs)
        prefs.saveDisplayPrefs(next)
        _uiState.update { it.copy(displayPrefs = next) }
    }

    fun resetLyricPrefs() {
        updateDisplayPrefs {
            it.copy(lyricSize = 1.0f, showOriginal = true, showTranslation = true, showRoman = false, lyricOffsetSec = 0.0f)
        }
    }

    fun resetBackgroundPrefs() {
        updateDisplayPrefs {
            it.copy(backgroundIntensity = 1.0f, backgroundSpeed = 1.0f, glassBlur = 1.0f, reactive = false, animatedCover = true)
        }
    }

    fun loadAutoPlay() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getAutoPlay() }
                .onSuccess { ap ->
                    playbackController.setFadeSeconds(ap.fade)
                    _uiState.update { it.copy(autoPlayState = ap) }
                }
        }
    }

    fun updateAutoPlay(enabled: Boolean, radio: Boolean, fade: Int) {
        val roomApi = api ?: return
        playbackController.setFadeSeconds(fade)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.setAutoPlay(radio = radio, fade = fade, enabled = enabled) }
                .onSuccess { ap ->
                    playbackController.setFadeSeconds(ap.fade)
                    _uiState.update { it.copy(autoPlayState = ap) }
                }
                .onFailure { showToast("无法同步自动续播设置") }
        }
    }

    fun clearSearchHistory() {
        prefs.clearRecentSearches()
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    fun clearSelectedPlaylist() {
        _uiState.update {
            it.copy(
                selectedPlaylistId = null,
                selectedPlaylistType = null,
                selectedPlaylistTitle = "",
                selectedPlaylistSubtitle = "",
                selectedPlaylistSongs = emptyList(),
                selectedPlaylistPage = 1,
                selectedPlaylistHasMore = false,
                isPlaylistLoading = false,
                isPlaylistLoadingMore = false
            )
        }
    }

    fun markChatRead() {
        if (_uiState.value.unreadChatCount > 0) {
            _uiState.update { it.copy(unreadChatCount = 0) }
        }
    }

    fun enqueueBatch(songs: List<Pair<String, String>>, serviceName: String = "NeteaseCloudMusic") {
        val batch = songs.take(10)
        if (batch.isEmpty()) return
        viewModelScope.launch {
            var ok = 0
            for ((id, _) in batch) {
                val res = runCatching { hubClient.enqueueMusic(id, serviceName) }
                if (res.isSuccess) ok++
                delay(120L)
            }
            showToast("已批量加入待播 $ok / ${batch.size} 首")
        }
    }

    fun loadListeningReport(period: String) {
        val roomApi = api ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isReportLoading = true) }
            runCatching { withContext(Dispatchers.IO) { roomApi.getListeningReport(period) } }
                .onSuccess { rep -> _uiState.update { it.copy(isReportLoading = false, listeningReport = rep) } }
                .onFailure { _uiState.update { it.copy(isReportLoading = false) } }
        }
    }

    fun setUsbDacExclusive(enabled: Boolean) {
        prefs.setUsbDacExclusiveEnabled(enabled)
        app.usbDacManager.setExclusiveEnabled(enabled)
        showToast(if (enabled) "已开启小尾巴独占输出" else "已切回系统混音输出")
    }

    fun setAudioQuality(quality: AudioQuality) {
        prefs.setAudioQuality(quality)
        _uiState.update { it.copy(audioQuality = quality) }
        showToast("已切换首选音质：${quality.label}")
    }

    fun openWebView(path: String, title: String) {
        val base = _uiState.value.connectedBaseUrl ?: return
        app.cookieJar.syncAllToWebView(base)
        _uiState.update { it.copy(activeWebViewPath = path, activeWebViewTitle = title) }
    }

    fun closeWebView() {
        _uiState.update { it.copy(activeWebViewPath = null, activeWebViewTitle = "") }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        // 注意：不在此处断开 app.hubClient，保持后台房间长连接存活！
        playbackController.release()
    }
}
