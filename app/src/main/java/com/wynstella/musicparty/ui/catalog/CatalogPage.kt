package com.wynstella.musicparty.ui.catalog

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wynstella.musicparty.core.model.Playlist
import com.wynstella.musicparty.core.model.SearchSong
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.components.EditorialPageHeader
import com.wynstella.musicparty.ui.components.GlassPillTabs
import com.wynstella.musicparty.ui.components.GlassSearchInput
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import kotlin.math.abs

private enum class CollageLayout { STACK, GRID, FAN, RIBBON }

private data class CollageFrameSpec(
    val widthFraction: Float,
    val heightFraction: Float,
    val leftFraction: Float,
    val topFraction: Float,
    val rotation: Float
)

private val STACK_FRAMES = listOf(
    CollageFrameSpec(0.62f, 0.62f, 0.04f, 0.04f, -8f),
    CollageFrameSpec(0.62f, 0.62f, 0.36f, 0.04f, 7f),
    CollageFrameSpec(0.62f, 0.62f, 0.04f, 0.34f, 6f),
    CollageFrameSpec(0.62f, 0.62f, 0.36f, 0.34f, -5f)
)

private val GRID_FRAMES = listOf(
    CollageFrameSpec(0.52f, 0.52f, -0.02f, -0.02f, -4f),
    CollageFrameSpec(0.52f, 0.52f, 0.50f, -0.02f, 5f),
    CollageFrameSpec(0.52f, 0.52f, -0.02f, 0.50f, 4f),
    CollageFrameSpec(0.52f, 0.52f, 0.50f, 0.50f, -3f)
)

private val FAN_FRAMES = listOf(
    CollageFrameSpec(0.67f, 0.78f, -0.04f, 0.11f, -12f),
    CollageFrameSpec(0.67f, 0.78f, 0.16f, 0.05f, -4f),
    CollageFrameSpec(0.67f, 0.78f, 0.36f, 0.09f, 5f)
)

private val RIBBON_FRAMES = listOf(
    CollageFrameSpec(0.40f, 0.88f, -0.10f, 0.06f, -7f),
    CollageFrameSpec(0.40f, 0.88f, 0.18f, 0.06f, -2f),
    CollageFrameSpec(0.40f, 0.88f, 0.46f, 0.06f, 3f),
    CollageFrameSpec(0.40f, 0.88f, 0.74f, 0.06f, 7f)
)

private fun pickCollageLayout(seed: String): CollageLayout {
    var hash = 0
    for (ch in seed) {
        hash = hash * 31 + ch.code
    }
    val layouts = CollageLayout.entries
    return layouts[abs(hash) % layouts.size]
}

private data class PlaylistCardModel(
    val key: String,
    val id: String,
    val type: String, // "daily" | "radar" | "custom"
    val name: String,
    val subtitle: String,
    val coverKey: String,
    val count: Int?,
    val playlist: Playlist? = null
)

@Composable
fun CatalogPage(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel,
    isPageActive: Boolean = true
) {
    // 默认打开「我的歌单」（对齐网页端 beta3.0 歌单改版：今日日推 + 私人雷达 + 自定义歌单）
    var activeTab by remember { mutableIntStateOf(0) } // 0:我的歌单 1:搜索 2:本地传歌 3:下载中心
    var query by remember { mutableStateOf(state.searchKeyword) }
    var pickedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pickedLyricUri by remember { mutableStateOf<Uri?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedAudioUri = uri
    }
    val lyricPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedLyricUri = uri
    }

    val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.72f)
    val baseUrl = state.connectedBaseUrl.orEmpty()

    LaunchedEffect(activeTab, state.connectedBaseUrl) {
        if (state.connectedBaseUrl == null) return@LaunchedEffect
        when (activeTab) {
            0 -> {
                if (state.playlists.isEmpty() && state.dailySongs.isEmpty() && state.radarSongs.isEmpty()) {
                    vm.loadMyPlaylists(state.activePlaylistService)
                }
            }
            3 -> vm.loadDownloadsAndJobs()
        }
    }

    BackHandler(enabled = isPageActive && activeTab == 0 && state.selectedPlaylistId != null && state.detailStack.isEmpty()) {
        vm.clearSelectedPlaylist()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        EditorialPageHeader(title = "点歌与发现")

        val tabs = buildList {
            add(0 to "我的歌单")
            add(1 to "搜索")
            add(2 to "本地传歌")
            if (state.isRoomOwner) add(3 to "下载中心")
        }
        GlassPillTabs(
            tabs = tabs,
            selectedId = activeTab,
            isDark = isDark,
            onSelect = { activeTab = it }
        )

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            // 0: 我的歌单（双列拼贴卡片网格 + 置顶今日日推/私人雷达 + 歌单详情，带平滑切换动效）
            0 -> {
                AnimatedContent(
                    targetState = state.selectedPlaylistId != null,
                    transitionSpec = {
                        if (targetState) {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 10 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 14 })
                        } else {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -it / 10 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 14 })
                        }
                    },
                    label = "playlistGridDetailTransition",
                    modifier = Modifier.fillMaxSize()
                ) { inDetail ->
                    if (inDetail) {
                        PlaylistDetailSection(
                            state = state,
                            baseUrl = baseUrl,
                            cardBg = cardBg,
                            isDark = isDark,
                            vm = vm
                        )
                    } else {
                        PlaylistGridSection(
                            state = state,
                            baseUrl = baseUrl,
                            cardBg = cardBg,
                            isDark = isDark,
                            vm = vm
                        )
                    }
                }
            }

            // 1: 搜索
            1 -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassSearchInput(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索歌名、歌手或专辑…",
                        isDark = isDark,
                        imeAction = ImeAction.Search,
                        onSubmit = { vm.searchSongs(query, false) },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { vm.searchSongs(query, false) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "搜索")
                    }
                }
                if (state.recentSearches.isNotEmpty() && state.searchResults.isEmpty() && !state.isSearching) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("最近搜索", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { vm.clearSearchHistory() }) {
                            Text("清空", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.recentSearches.forEach { hist ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    query = hist
                                    vm.searchSongs(hist, false)
                                },
                                label = { Text(hist, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (state.isSearching && state.searchResults.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.searchResults, key = { idx, s -> "sr_${s.id}_$idx" }) { _, song ->
                            CatalogSongCard(
                                song = song,
                                baseUrl = baseUrl,
                                cardBg = cardBg,
                                onOpenSong = { vm.openSongDetail(song.id, song.name) },
                                onOpenArtist = song.artistRefs?.firstOrNull()?.let { ref ->
                                    { vm.openArtistDetail(ref.id, ref.name) }
                                },
                                onOpenAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { aid ->
                                    { vm.openAlbumDetail(aid, song.album) }
                                },
                                onDownload = if (state.isRoomOwner) { { vm.requestSongDownload(song.id, song.name) } } else null,
                                onEnqueue = { vm.enqueueSong(song.id, song.name) }
                            )
                        }
                        if (state.searchHasMore) {
                            item {
                                OutlinedButton(
                                    onClick = { vm.searchSongs(query, loadMore = true) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.isSearching) "加载中…" else "加载更多结果")
                                }
                            }
                        }
                    }
                }
            }

            // 2: 本地传歌 (POST /api/local-tracks)
            2 -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("上传本地音频直接加入待播", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 16.sp)
                        Text(
                            "支持 FLAC / MP3 / WAV / M4A / OGG（单曲最大 300MB），可选附带同名 .lrc 歌词文件。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (pickedAudioUri != null) "已选音频" else "选择音频")
                            }
                            OutlinedButton(
                                onClick = { lyricPicker.launch(arrayOf("text/*", "application/octet-stream")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (pickedLyricUri != null) "已选歌词" else "附加 .lrc")
                            }
                        }
                        Button(
                            onClick = {
                                pickedAudioUri?.let { audio ->
                                    vm.uploadLocalTrack(audio, pickedLyricUri)
                                    pickedAudioUri = null
                                    pickedLyricUri = null
                                }
                            },
                            enabled = pickedAudioUri != null && !state.isUploadingLocalTrack,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.isUploadingLocalTrack) "正在上传并加入待播…" else "上传并点播")
                        }
                    }
                }
            }

            // 3: 下载中心（房主）
            3 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("已下载曲库 (${state.downloadedSongs.size}) · 任务 (${state.downloadJobs.size})", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                    IconButton(onClick = { vm.loadDownloadsAndJobs() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (state.downloadJobs.isNotEmpty()) {
                        itemsIndexed(state.downloadJobs, key = { idx, j -> "job_${j.id}_$idx" }) { _, job ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cardBg,
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(job.name.ifBlank { job.id }, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                                        Text(job.error?.takeIf { it.isNotBlank() } ?: job.stage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(state.downloadedSongs, key = { idx, d -> "dl_${d.id}_$idx" }) { _, dl ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.openSongDetail(dl.id, dl.name) }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.name, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(dl.artists.joinToString(" / "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                IconButton(onClick = { vm.enqueueSong(dl.id, dl.name) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "点歌")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistGridSection(
    state: RoomUiState,
    baseUrl: String,
    cardBg: Color,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val activeSvc = state.activePlaylistService
    val isNetease = activeSvc == "NeteaseCloudMusic"

    // 组合置顶精选卡片（今日日推 + 私人雷达）与用户自定义歌单（过滤重复的私人雷达）
    val cards = remember(activeSvc, state.playlists, state.dailySongs.size, state.radarSongs.size) {
        buildList {
            if (isNetease) {
                add(
                    PlaylistCardModel(
                        key = "featured:daily",
                        id = "daily",
                        type = "daily",
                        name = "今日日推",
                        subtitle = "每日为你精选",
                        coverKey = "daily",
                        count = state.dailySongs.size.takeIf { it > 0 }
                    )
                )
                add(
                    PlaylistCardModel(
                        key = "featured:radar",
                        id = "radar",
                        type = "radar",
                        name = "私人雷达",
                        subtitle = "根据你的听歌偏好",
                        coverKey = "radar",
                        count = state.radarSongs.size.takeIf { it > 0 }
                    )
                )
            }
            val filtered = state.playlists.filterNot {
                it.name.replace("\\s".toRegex(), "").contains("私人雷达")
            }
            filtered.forEach { pl ->
                add(
                    PlaylistCardModel(
                        key = "custom:$activeSvc:${pl.id}",
                        id = pl.id,
                        type = "custom",
                        name = pl.name,
                        subtitle = if (isNetease) "我的网易云歌单" else "${activeSvc}歌单",
                        coverKey = "custom:$activeSvc:${pl.id}",
                        count = null,
                        playlist = pl
                    )
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.musicServices.size > 1) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.musicServices.forEach { svc ->
                        FilterChip(
                            selected = activeSvc == svc,
                            onClick = { vm.loadMyPlaylists(svc) },
                            label = {
                                Text(
                                    text = when (svc) {
                                        "NeteaseCloudMusic" -> "网易云音乐"
                                        "QQMusic" -> "QQ 音乐"
                                        else -> svc
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = "精选推荐与个人歌单",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { vm.loadMyPlaylists(activeSvc, forceRefreshPreviews = true) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "刷新歌单",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(cards, key = { it.key }) { card ->
                val covers = state.playlistPreviewCovers[card.coverKey].orEmpty()
                val isPreviewLoading = state.playlistPreviewLoading.contains(card.coverKey)
                PlaylistGridCard(
                    card = card,
                    covers = covers,
                    isPreviewLoading = isPreviewLoading,
                    baseUrl = baseUrl,
                    cardBg = cardBg,
                    isDark = isDark,
                    onClick = {
                        when (card.type) {
                            "daily" -> vm.openDailyPlaylist()
                            "radar" -> vm.openPrivateRadarPlaylist()
                            else -> card.playlist?.let { vm.openCustomPlaylist(it, activeSvc) }
                        }
                    }
                )
            }

            if (state.playlists.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isNetease) "暂未读取到个人歌单，可在设置页扫码登录或绑定网易云账号" else "暂未获取到 $activeSvc 歌单，请先在设置页绑定对应账号",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            FilledTonalButton(onClick = { vm.loadMyPlaylists(activeSvc, forceRefreshPreviews = true) }) {
                                Text("重新加载歌单", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistGridCard(
    card: PlaylistCardModel,
    covers: List<String>,
    isPreviewLoading: Boolean,
    baseUrl: String,
    cardBg: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playlistCardScale"
    )

    val statusHint = when {
        card.type == "custom" -> "点击查看歌曲"
        isPreviewLoading && card.count == null -> "正在读取封面…"
        card.count != null && card.count > 0 -> "${card.count} 首歌曲"
        else -> "打开后读取歌曲"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(
            width = 0.75.dp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.12f else 0.09f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                PlaylistCollageCover(
                    seed = "${card.type}:${card.id}:${card.name}",
                    covers = covers,
                    baseUrl = baseUrl,
                    isDark = isDark,
                    cornerRadius = 14.dp,
                    isLoading = isPreviewLoading && covers.isEmpty(),
                    modifier = Modifier.fillMaxSize()
                )
                if (card.type == "daily" || card.type == "radar") {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = if (isDark) 0.48f else 0.36f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = if (card.type == "daily") "日推" else "雷达",
                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = card.name,
                fontFamily = MusicPartyFonts.uiSansBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusHint,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                maxLines = 1,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * 精准移植网页端 featuredplaylists.tsx 的 4 种确定性多封面拼贴（stack / grid / fan / ribbon）
 */
@Composable
private fun PlaylistCollageCover(
    seed: String,
    covers: List<String>,
    baseUrl: String,
    isDark: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val resolved = remember(covers, baseUrl) {
        covers.mapNotNull { MusicPartyApi.resolveRelativeUrl(baseUrl, it) }.take(4)
    }
    val layout = remember(seed) { pickCollageLayout(seed) }
    val shape = RoundedCornerShape(cornerRadius)
    val baseTint = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.13f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        baseTint,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.52f else 0.72f)
                    )
                )
            )
    ) {
        when (resolved.size) {
            0 -> {
                val pulseAlpha = if (isLoading) {
                    val inf = rememberInfiniteTransition(label = "coverPulse")
                    inf.animateFloat(
                        initialValue = 0.28f,
                        targetValue = 0.72f,
                        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
                        label = "pulseAlpha"
                    ).value
                } else 0.55f
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha),
                    modifier = Modifier.size(30.dp)
                )
            }
            1 -> {
                AsyncImage(
                    model = resolved[0],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                // 底层虚化氛围图（opacity 0.34）
                AsyncImage(
                    model = resolved[0],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.34f)
                        .blur(12.dp)
                )
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val containerW = maxWidth
                    val containerH = maxHeight
                    val specs = when (layout) {
                        CollageLayout.STACK -> STACK_FRAMES
                        CollageLayout.GRID -> GRID_FRAMES
                        CollageLayout.FAN -> FAN_FRAMES
                        CollageLayout.RIBBON -> RIBBON_FRAMES
                    }
                    val frameRadius = if (containerW < 100.dp) 6.dp else 10.dp
                    val frameShape = RoundedCornerShape(frameRadius)

                    specs.forEachIndexed { idx, spec ->
                        val coverUrl = resolved[idx % resolved.size]
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = containerW * spec.leftFraction,
                                    y = containerH * spec.topFraction
                                )
                                .width(containerW * spec.widthFraction)
                                .height(containerH * spec.heightFraction)
                                .graphicsLayer { rotationZ = spec.rotation }
                                .shadow(
                                    elevation = if (containerW < 100.dp) 3.dp else 6.dp,
                                    shape = frameShape,
                                    clip = false
                                )
                                .clip(frameShape)
                                .border(
                                    width = if (containerW < 100.dp) 1.dp else 1.5.dp,
                                    color = Color.White.copy(alpha = if (isDark) 0.76f else 0.90f),
                                    shape = frameShape
                                )
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = coverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailSection(
    state: RoomUiState,
    baseUrl: String,
    cardBg: Color,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val type = state.selectedPlaylistType ?: "custom"
    val id = state.selectedPlaylistId.orEmpty()
    val apiName = if (type == "daily" || type == "radar") "NeteaseCloudMusic" else state.activePlaylistService
    val coverKey = vm.playlistCoverKey(type, id, apiName)
    val covers = state.playlistPreviewCovers[coverKey].orEmpty()
    var historyExpanded by remember(type) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部操作条
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { vm.clearSelectedPlaylist() },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("返回歌单", fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        when (type) {
                            "daily" -> vm.loadDailyRecommendations(silent = false)
                            "radar" -> vm.loadPrivateRadar(silent = false)
                            else -> state.playlists.find { it.id == id }?.let { vm.openCustomPlaylist(it, apiName) }
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", modifier = Modifier.size(18.dp))
                }
                if (state.selectedPlaylistSongs.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            vm.enqueueBatch(
                                state.selectedPlaylistSongs.map { it.id to it.name },
                                apiName
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("点前10首", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // 歌单头图卡片（对齐网页端 catalog-hero）
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PlaylistCollageCover(
                    seed = "$type:$id:${state.selectedPlaylistTitle}",
                    covers = covers,
                    baseUrl = baseUrl,
                    isDark = isDark,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(82.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.selectedPlaylistTitle.ifBlank { "歌单详情" },
                        fontFamily = MusicPartyFonts.displaySerifBold,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    val countSuffix = if (state.selectedPlaylistSongs.isNotEmpty()) " · ${state.selectedPlaylistSongs.size} 首歌曲" else ""
                    Text(
                        text = "${state.selectedPlaylistSubtitle}$countSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.isPlaylistLoading && state.selectedPlaylistSongs.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.selectedPlaylistSongs.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when (type) {
                                "daily" -> "暂未读取到今日日推（需先在设置页登录网易云）"
                                "radar" -> "暂未读取到私人雷达（需先在设置页登录网易云）"
                                else -> "该歌单暂无可读取曲目"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                when (type) {
                                    "daily" -> vm.loadDailyRecommendations(silent = false)
                                    "radar" -> vm.loadPrivateRadar(silent = false)
                                    else -> state.playlists.find { it.id == id }?.let { vm.openCustomPlaylist(it, apiName) }
                                }
                            }
                        ) {
                            Text("重新加载")
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(state.selectedPlaylistSongs, key = { idx, s -> "pld_${type}_${s.id}_$idx" }) { _, song ->
                        CatalogSongCard(
                            song = song,
                            baseUrl = baseUrl,
                            cardBg = cardBg,
                            onOpenSong = { vm.openSongDetail(song.id, song.name) },
                            onOpenArtist = song.artistRefs?.firstOrNull()?.let { ref ->
                                { vm.openArtistDetail(ref.id, ref.name) }
                            },
                            onOpenAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { aid ->
                                { vm.openAlbumDetail(aid, song.album) }
                            },
                            onDownload = if (state.isRoomOwner && apiName == "NeteaseCloudMusic") {
                                { vm.requestSongDownload(song.id, song.name) }
                            } else null,
                            onEnqueue = { vm.enqueueSong(song.id, song.name, apiName) }
                        )
                    }

                    // 自定义歌单分页加载（对齐网页端 catalogbrowser.tsx）
                    if (type == "custom") {
                        item(key = "pl_footer") {
                            if (state.selectedPlaylistHasMore) {
                                OutlinedButton(
                                    onClick = { vm.loadMorePlaylistSongs() },
                                    enabled = !state.isPlaylistLoadingMore,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                ) {
                                    Text(if (state.isPlaylistLoadingMore) "正在加载更多…" else "加载更多歌曲")
                                }
                            } else {
                                Text(
                                    text = "已加载全部歌曲",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    // 今日日推底部内嵌「往日推荐（历史日推）」折叠区（对齐网页端 catalogbrowser.tsx:328）
                    if (type == "daily") {
                        item(key = "daily_history_section") {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                historyExpanded = !historyExpanded
                                                if (historyExpanded && state.dailyHistoryDates.isEmpty()) {
                                                    vm.loadDailyHistoryDates()
                                                }
                                            }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text("往日推荐（历史日推）", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                                        }
                                        Icon(
                                            imageVector = if (historyExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = historyExpanded,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(modifier = Modifier.padding(top = 8.dp)) {
                                            if (state.dailyHistoryDates.isEmpty()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("暂无历史日推记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    TextButton(onClick = { vm.loadDailyHistoryDates() }) {
                                                        Text("刷新", fontSize = 12.sp)
                                                    }
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    state.dailyHistoryDates.forEach { d ->
                                                        FilterChip(
                                                            selected = state.selectedHistoryDate == d,
                                                            onClick = { vm.loadDailyHistorySongs(d) },
                                                            label = { Text(d, style = MaterialTheme.typography.labelSmall) }
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(8.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    state.dailyHistorySongs.forEach { song ->
                                                        CatalogSongCard(
                                                            song = song,
                                                            baseUrl = baseUrl,
                                                            cardBg = cardBg,
                                                            onOpenSong = { vm.openSongDetail(song.id, song.name) },
                                                            onOpenArtist = song.artistRefs?.firstOrNull()?.let { ref ->
                                                                { vm.openArtistDetail(ref.id, ref.name) }
                                                            },
                                                            onOpenAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { aid ->
                                                                { vm.openAlbumDetail(aid, song.album) }
                                                            },
                                                            onDownload = if (state.isRoomOwner) { { vm.requestSongDownload(song.id, song.name) } } else null,
                                                            onEnqueue = { vm.enqueueSong(song.id, song.name) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogSongCard(
    song: SearchSong,
    baseUrl: String,
    cardBg: Color,
    onOpenSong: () -> Unit,
    onOpenArtist: (() -> Unit)?,
    onOpenAlbum: (() -> Unit)?,
    onDownload: (() -> Unit)? = null,
    onEnqueue: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(17.dp),
        color = cardBg,
        border = BorderStroke(
            0.7.dp,
            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = MusicPartyApi.resolveRelativeUrl(baseUrl, song.coverUrl),
                contentDescription = song.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.name,
                    fontFamily = MusicPartyFonts.uiSansSemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.displayArtists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (onOpenArtist != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onOpenArtist != null) Modifier.clickable(onClick = onOpenArtist) else Modifier
                    )
                    if (song.album.isNotBlank()) {
                        Text(
                            text = " · ${song.album}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (onOpenAlbum != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .then(if (onOpenAlbum != null) Modifier.clickable(onClick = onOpenAlbum) else Modifier)
                        )
                    }
                }
            }
            if (onDownload != null) {
                IconButton(onClick = onDownload, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = "存曲库", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onEnqueue) {
                Icon(Icons.Rounded.Add, contentDescription = "加入待播")
            }
        }
    }
}
