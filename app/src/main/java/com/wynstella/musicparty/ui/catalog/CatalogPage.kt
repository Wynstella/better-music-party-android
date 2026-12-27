package com.wynstella.musicparty.ui.catalog

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wynstella.musicparty.core.model.SearchSong
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.theme.MusicPartyFonts

@Composable
fun CatalogPage(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0:搜索 1:日推 2:历史日推 3:歌单 4:本地传歌 5:下载中心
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

    LaunchedEffect(activeTab) {
        when (activeTab) {
            1 -> if (state.dailySongs.isEmpty()) vm.loadDailyRecommendations()
            2 -> if (state.dailyHistoryDates.isEmpty()) vm.loadDailyHistoryDates()
            3 -> if (state.playlists.isEmpty()) vm.loadMyPlaylists(state.activePlaylistService)
            5 -> vm.loadDownloadsAndJobs()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "点歌与发现",
            fontFamily = MusicPartyFonts.displaySerifBold,
            fontSize = 24.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = buildList {
                add(0 to "搜索")
                add(1 to "今日日推")
                add(2 to "历史日推")
                add(3 to "我的歌单")
                add(4 to "本地传歌")
                if (state.isRoomOwner) add(5 to "下载中心")
            }
            tabs.forEach { (idx, label) ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 13.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            // 0: 搜索
            0 -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索歌名、歌手或专辑…") },
                        singleLine = true,
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清空", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.searchSongs(query, false) }),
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

            // 1: 今日日推
            1 -> {
                if (state.dailySongs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("暂未读取到每日推荐", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            FilledTonalButton(onClick = { vm.loadDailyRecommendations() }) {
                                Text("重新加载（需登录网易云）")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("今日推荐 (${state.dailySongs.size})", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 13.5.sp)
                        FilledTonalButton(
                            onClick = { vm.enqueueBatch(state.dailySongs.map { it.id to it.name }) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("批量点前10首", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.dailySongs, key = { idx, s -> "daily_${s.id}_$idx" }) { _, song ->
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

            // 2: 历史日推
            2 -> {
                if (state.dailyHistoryDates.isNotEmpty()) {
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
                }
                if (state.dailyHistorySongs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("暂无历史日推记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            FilledTonalButton(onClick = { vm.loadDailyHistoryDates() }) {
                                Text("刷新历史日推")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.dailyHistorySongs, key = { idx, s -> "dh_${state.selectedHistoryDate}_${s.id}_$idx" }) { _, song ->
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

            // 3: 我的歌单（支持多平台切换）
            3 -> {
                if (state.musicServices.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.musicServices.forEach { svc ->
                            FilterChip(
                                selected = state.activePlaylistService == svc,
                                onClick = { vm.loadMyPlaylists(svc) },
                                label = { Text(svc) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (state.selectedPlaylistId != null && state.selectedPlaylistSongs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "歌单曲目 (${state.selectedPlaylistSongs.size})",
                            fontFamily = MusicPartyFonts.uiSansBold,
                            fontSize = 14.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    vm.enqueueBatch(
                                        state.selectedPlaylistSongs.map { it.id to it.name },
                                        state.activePlaylistService
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("点前10首", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { vm.clearSelectedPlaylist() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("返回", fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.selectedPlaylistSongs, key = { idx, s -> "pls_${s.id}_$idx" }) { _, m ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.openSongDetail(m.id, m.name) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = MusicPartyApi.resolveRelativeUrl(baseUrl, m.coverUrl),
                                        contentDescription = m.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.name, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(m.displayArtists, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { vm.enqueueSong(m.id, m.name, state.activePlaylistService) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "点歌")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (state.playlists.isEmpty()) {
                            item {
                                Surface(shape = RoundedCornerShape(16.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("暂未获取到歌单，请先在设置页绑定对应平台账号", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(8.dp))
                                        FilledTonalButton(onClick = { vm.loadMyPlaylists(state.activePlaylistService) }) {
                                            Text("重新加载歌单")
                                        }
                                    }
                                }
                            }
                        }
                        itemsIndexed(state.playlists, key = { idx, p -> "pl_${p.id}_$idx" }) { _, pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.loadPlaylistSongs(pl.id, state.activePlaylistService) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    ) {
                                        Icon(
                                            Icons.Rounded.LibraryMusic,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = pl.name,
                                        fontFamily = MusicPartyFonts.uiSansSemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("查看", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // 4: 本地传歌 (POST /api/local-tracks)
            4 -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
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

            // 5: 下载中心（房主）
            5 -> {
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
                            Surface(shape = RoundedCornerShape(14.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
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
private fun CatalogSongCard(
    song: SearchSong,
    baseUrl: String,
    cardBg: androidx.compose.ui.graphics.Color,
    onOpenSong: () -> Unit,
    onOpenArtist: (() -> Unit)?,
    onOpenAlbum: (() -> Unit)?,
    onDownload: (() -> Unit)? = null,
    onEnqueue: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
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
