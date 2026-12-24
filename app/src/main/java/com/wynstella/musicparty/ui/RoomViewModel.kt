package com.wynstella.musicparty.ui

import android.app.Application
import android.graphics.drawable.BitmapDrawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.wynstella.musicparty.MusicPartyApp
import com.wynstella.musicparty.core.lyrics.LyricLine
import com.wynstella.musicparty.core.lyrics.LyricParser
import com.wynstella.musicparty.core.model.AudioQuality
import com.wynstella.musicparty.core.model.AutoPlayState
import com.wynstella.musicparty.core.model.DisplayPrefs
import com.wynstella.musicparty.core.model.ListeningReportData
import com.wynstella.musicparty.core.model.Music
import com.wynstella.musicparty.core.model.MusicOrderAction
import com.wynstella.musicparty.core.model.NeteaseVisitorStatus
import com.wynstella.musicparty.core.model.PlayedSong
import com.wynstella.musicparty.core.model.Playlist
import com.wynstella.musicparty.core.model.RoomEvent
import com.wynstella.musicparty.core.model.RoomMember
import com.wynstella.musicparty.core.model.SavedRoom
import com.wynstella.musicparty.core.model.SearchSong
import com.wynstella.musicparty.core.model.User
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.core.signalr.HubSignal
import com.wynstella.musicparty.core.signalr.MusicHubClient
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
import kotlinx.coroutines.withContext

data class RoomUiState(
    val savedRooms: List<SavedRoom> = emptyList(),
    val lastRoomUrl: String = "",
    val forceLongPolling: Boolean = true,
    val trustSelfSignedCert: Boolean = true,
    val isConnecting: Boolean = false,
    val connectError: String? = null,

    val connectedBaseUrl: String? = null,
    val isHubConnected: Boolean = false,
    val currentUser: User? = null,
    val isRoomOwner: Boolean = false,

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
    val onlineUsers: List<RoomMember> = emptyList(),

    // Search & Catalog
    val searchResults: List<SearchSong> = emptyList(),
    val isSearching: Boolean = false,
    val dailySongs: List<SearchSong> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val selectedPlaylistSongs: List<Music> = emptyList(),

    // Netease Visitor & QR
    val neteaseStatus: NeteaseVisitorStatus = NeteaseVisitorStatus(),
    val qrBase64Image: String? = null,
    val qrStatusMessage: String? = null,

    // Appearance & Settings
    val accentHex: String = "#24997a",
    val darkModeOverride: Boolean? = null,
    val audioQuality: AudioQuality = AudioQuality.LOSSLESS,
    val usbDacState: UsbDacState = UsbDacState(),
    val displayPrefs: DisplayPrefs = DisplayPrefs(),
    val autoPlayState: AutoPlayState = AutoPlayState(),
    val listeningReport: ListeningReportData? = null,
    val isReportLoading: Boolean = false,

    // In-app WebView for Beta 3.0 Reports / Portrait
    val activeWebViewPath: String? = null,
    val activeWebViewTitle: String = "",

    val toastMessage: String? = null
)

class RoomViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MusicPartyApp
    private val prefs = app.preferences
    private val hubClient = MusicHubClient(app.cookieJar)
    private val playbackController = PlaybackController(app)

    private var api: MusicPartyApi? = null
    private var qrPollJob: Job? = null
    private var reportListeningJob: Job? = null

    private val _uiState = MutableStateFlow(
        RoomUiState(
            savedRooms = prefs.getSavedRooms(),
            lastRoomUrl = prefs.getLastRoomUrl(),
            forceLongPolling = prefs.isForceLongPolling(),
            trustSelfSignedCert = prefs.isTrustSelfSignedCert(),
            accentHex = prefs.getAccentPresetHex(),
            darkModeOverride = prefs.getDarkModeOverride(),
            audioQuality = prefs.getAudioQuality(),
            displayPrefs = prefs.getDisplayPrefs()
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
                // 关键：先调用 GET /api/profile 触发后端 IssueGuestIdentity 签发访客 Cookie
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

    fun disconnectRoom() {
        reportListeningJob?.cancel()
        qrPollJob?.cancel()
        hubClient.disconnect()
        playbackController.onPlaybackStopped()
        api = null
        _uiState.update {
            it.copy(
                connectedBaseUrl = null,
                isHubConnected = false,
                nowPlaying = null,
                lyrics = emptyList(),
                coverPalette = null,
                queue = emptyList(),
                history = emptyList(),
                roomEvents = emptyList(),
                onlineUsers = emptyList()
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
                val parsedLyrics = LyricParser.parse(
                    mainLrc = signal.music.lyrics,
                    translatedLrc = signal.music.translatedLyrics,
                    romanLrc = signal.music.romanLyrics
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
            }

            is HubSignal.QueueUpdated -> {
                _uiState.update { it.copy(queue = signal.entries) }
            }

            is HubSignal.HistoryUpdated -> {
                _uiState.update { it.copy(history = signal.entries) }
            }

            is HubSignal.RoomEventsBatch -> {
                _uiState.update { st ->
                    val merged = if (signal.isLive) {
                        (st.roomEvents + signal.events).distinctBy { it.id }.takeLast(120)
                    } else {
                        signal.events.takeLast(120)
                    }
                    st.copy(roomEvents = merged)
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

    fun toggleNeteaseFavorite() {
        val songId = _uiState.value.nowPlaying?.id ?: return
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                roomApi.toggleNeteaseLike(songId)
                _uiState.update { it.copy(isNeteaseFavorited = !it.isNeteaseFavorited) }
                showToast(if (_uiState.value.isNeteaseFavorited) "已同步红心到网易云" else "已取消网易云红心")
            }.onFailure { showToast("请先在个人页扫码绑定网易云账号") }
        }
    }

    fun topQueuedSong(actionId: String) {
        viewModelScope.launch {
            runCatching { hubClient.topSong(actionId) }
                .onFailure { showToast("置顶失败：${it.localizedMessage}") }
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

    // --- Catalog / Search ---

    fun searchSongs(keyword: String) {
        val roomApi = api ?: return
        val q = keyword.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            runCatching {
                withContext(Dispatchers.IO) { roomApi.searchNeteaseSongs(q, 0) }
            }.onSuccess { resp ->
                _uiState.update { it.copy(isSearching = false, searchResults = resp.songs) }
            }.onFailure { err ->
                _uiState.update { it.copy(isSearching = false) }
                showToast("搜索失败：${err.localizedMessage}")
            }
        }
    }

    fun loadDailyRecommendations() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getNeteaseDaily() }
                .onSuccess { resp -> _uiState.update { it.copy(dailySongs = resp.songs) } }
                .onFailure { showToast("获取日推需先扫码登录网易云") }
        }
    }

    fun loadMyPlaylists() {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getMyPlaylists("NeteaseCloudMusic") }
                .onSuccess { list -> _uiState.update { it.copy(playlists = list) } }
                .onFailure { showToast("读取歌单需先绑定网易云账号") }
        }
    }

    fun loadPlaylistSongs(playlistId: String) {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.getPlaylistMusics("NeteaseCloudMusic", playlistId, 1) }
                .onSuccess { songs -> _uiState.update { it.copy(selectedPlaylistSongs = songs) } }
                .onFailure { showToast("读取歌单曲目失败") }
        }
    }

    // --- Netease QR Login ---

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
                loadAutoPlay()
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
                .onSuccess { ap -> _uiState.update { it.copy(autoPlayState = ap) } }
        }
    }

    fun updateAutoPlay(enabled: Boolean, radio: Boolean, fade: Int) {
        val roomApi = api ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { roomApi.setAutoPlay(radio = radio, fade = fade, enabled = enabled) }
                .onSuccess { ap -> _uiState.update { it.copy(autoPlayState = ap) } }
                .onFailure { showToast("无法同步自动续播设置") }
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
        hubClient.disconnect()
        playbackController.release()
    }
}
