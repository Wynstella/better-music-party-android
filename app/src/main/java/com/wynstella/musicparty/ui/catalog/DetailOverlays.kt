package com.wynstella.musicparty.ui.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wynstella.musicparty.core.model.AlbumSummary
import com.wynstella.musicparty.core.model.SearchSong
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.ui.DetailDestination
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import androidx.compose.foundation.BorderStroke
import com.wynstella.musicparty.ui.components.GlassPillTabs
import com.wynstella.musicparty.ui.components.GlassSearchInput
import com.wynstella.musicparty.ui.theme.MusicPartyFonts

@Composable
fun DetailOverlayHost(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val current = state.detailStack.lastOrNull() ?: return

    BackHandler(enabled = true) {
        vm.popDetail()
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = if (isDark) 0.84f else 0.86f),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 精致磨砂悬浮详情顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.42f else 0.62f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { vm.popDetail() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", modifier = Modifier.size(19.dp))
                    }
                }
                Text(
                    text = when (current) {
                        is DetailDestination.Artist -> current.nameHint.ifBlank { "作者详情" }
                        is DetailDestination.Album -> current.nameHint.ifBlank { "专辑详情" }
                        is DetailDestination.Song -> current.nameHint.ifBlank { "歌曲详情" }
                    },
                    fontFamily = MusicPartyFonts.displaySerifBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (state.detailStack.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.42f else 0.62f),
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { vm.closeAllDetails() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭全部", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (state.isDetailLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                when (current) {
                    is DetailDestination.Artist -> ArtistDetailContent(state = state, isDark = isDark, vm = vm)
                    is DetailDestination.Album -> AlbumDetailContent(state = state, vm = vm)
                    is DetailDestination.Song -> SongDetailContent(state = state, vm = vm)
                }
            }
        }
    }
}

@Composable
private fun ArtistDetailContent(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val detail = state.artistDetail
    if (detail == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无作者信息", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val baseUrl = state.connectedBaseUrl.orEmpty()
    var tab by remember { mutableIntStateOf(0) } // 0: 热门歌曲, 1: 专辑
    var bioExpanded by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }

    val filteredSongs = remember(detail.songs, filterQuery) {
        if (filterQuery.isBlank()) detail.songs
        else detail.songs.filter {
            it.name.contains(filterQuery, ignoreCase = true) ||
                it.album.contains(filterQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val cover = MusicPartyApi.resolveRelativeUrl(baseUrl, detail.coverUrl)
                AsyncImage(
                    model = cover,
                    contentDescription = detail.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.name,
                        fontFamily = MusicPartyFonts.displaySerifBold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${detail.songCount} 首歌曲 · ${detail.albumCount} 张专辑",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { vm.toggleArtistFollow() },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            if (state.artistFollowed) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.artistFollowed) "已关注" else "关注作者")
                    }
                }
            }
        }

        if (detail.description.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { bioExpanded = !bioExpanded }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = detail.description,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (bioExpanded) "收起简介" else "展开简介",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("热门歌曲 (${detail.songs.size})") }
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("专辑 (${state.artistAlbums.size})") }
                )
            }
        }

        if (tab == 0) {
            item {
                GlassSearchInput(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = "筛选该作者的歌曲或专辑…",
                    isDark = isDark,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            itemsIndexed(filteredSongs) { index, song ->
                DetailSongRow(
                    index = index + 1,
                    song = song,
                    baseUrl = baseUrl,
                    onOpenSong = { vm.openSongDetail(song.id, song.name) },
                    onOpenAlbum = song.albumId?.takeIf { it.isNotBlank() }?.let { aid ->
                        { vm.openAlbumDetail(aid, song.album) }
                    },
                    onEnqueue = { vm.enqueueSong(song.id, song.name) }
                )
            }
        } else {
            val rows = state.artistAlbums.chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (album in pair) {
                        AlbumGridCard(
                            album = album,
                            baseUrl = baseUrl,
                            onClick = { vm.openAlbumDetail(album.id, album.name) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (state.artistAlbumsHasMore) {
                item {
                    OutlinedButton(
                        onClick = { vm.loadMoreArtistAlbums() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("加载更多专辑")
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumSummary,
    baseUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AsyncImage(
                model = MusicPartyApi.resolveRelativeUrl(baseUrl, album.coverUrl),
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = album.name,
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                album.formattedPublishDate,
                if (album.songCount > 0) "${album.songCount} 首" else null
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumDetailContent(
    state: RoomUiState,
    vm: RoomViewModel
) {
    val detail = state.albumDetail
    if (detail == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无专辑信息", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val baseUrl = state.connectedBaseUrl.orEmpty()
    val album = detail.album
    var descExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                AsyncImage(
                    model = MusicPartyApi.resolveRelativeUrl(baseUrl, album.coverUrl),
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        fontFamily = MusicPartyFonts.displaySerifBold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    val refs = album.artistRefs.orEmpty()
                    if (refs.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            refs.forEach { ref ->
                                AssistChip(
                                    onClick = { vm.openArtistDetail(ref.id, ref.name) },
                                    label = { Text(ref.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = album.displayArtists,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    album.formattedPublishDate?.let { pub ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "发行于 $pub",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { vm.toggleAlbumSubscription() },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            if (state.albumSubscribed) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.albumSubscribed) "已收藏专辑" else "收藏专辑")
                    }
                }
            }
        }

        if (detail.description.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { descExpanded = !descExpanded }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = detail.description,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (descExpanded) "收起简介" else "展开简介",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "专辑曲目 (${detail.songs.size})",
                fontFamily = MusicPartyFonts.uiSansBold,
                fontSize = 15.sp
            )
        }

        itemsIndexed(detail.songs) { idx, song ->
            DetailSongRow(
                index = idx + 1,
                song = song,
                baseUrl = baseUrl,
                onOpenSong = { vm.openSongDetail(song.id, song.name) },
                onOpenAlbum = null,
                onEnqueue = { vm.enqueueSong(song.id, song.name) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongDetailContent(
    state: RoomUiState,
    vm: RoomViewModel
) {
    val detail = state.songDetail
    if (detail == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无歌曲详情", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val baseUrl = state.connectedBaseUrl.orEmpty()
    val song = detail.song
    var noteDraft by remember(detail.song.id, detail.note) { mutableStateOf(detail.note) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                AsyncImage(
                    model = MusicPartyApi.resolveRelativeUrl(baseUrl, song.coverUrl),
                    contentDescription = song.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(108.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.name,
                        fontFamily = MusicPartyFonts.displaySerifBold,
                        fontSize = 23.sp,
                        lineHeight = 29.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    val refs = song.artistRefs.orEmpty()
                    if (refs.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            refs.forEach { ref ->
                                AssistChip(
                                    onClick = { vm.openArtistDetail(ref.id, ref.name) },
                                    label = { Text(ref.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = song.displayArtists,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!song.album.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(enabled = !song.albumId.isNullOrBlank()) {
                                song.albumId?.let { vm.openAlbumDetail(it, song.album) }
                            }
                        ) {
                            Icon(Icons.Rounded.Album, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = song.album,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!song.albumId.isNullOrBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 操作按钮 + 播放统计
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { vm.enqueueSong(song.id, song.name) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("加入待播")
                }
                FilledTonalButton(onClick = { vm.toggleNeteaseFavorite(song.id) }) {
                    Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("红心")
                }
                if (state.isRoomOwner) {
                    FilledTonalIconButton(onClick = { vm.requestSongDownload(song.id) }) {
                        Icon(Icons.Rounded.Download, contentDescription = "服务器端下载")
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("房间累计播放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${detail.count} 次", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 18.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("首次播放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = detail.first?.take(10) ?: "尚未记录",
                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // 演职员与版本信息
        if (detail.credits.isNotEmpty() || detail.versions.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (detail.versions.isNotEmpty()) {
                        Text("版本标签", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            detail.versions.forEach { v ->
                                AssistChip(onClick = {}, label = { Text(v, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                    }
                    if (detail.credits.isNotEmpty()) {
                        Text("制作信息", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                        detail.credits.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // 房间备注编辑器
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("房间备注", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        placeholder = { Text("为这首歌写下房间记忆或备注…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        FilledTonalButton(onClick = { vm.saveSongNote(song.id, noteDraft) }) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存备注")
                        }
                    }
                }
            }
        }

        // 屏蔽此曲开关
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("屏蔽此曲", fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp)
                        Text("自动续播 / 私人漫游时将跳过本曲", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = detail.blocked,
                        onCheckedChange = { vm.toggleSongBlock(song.id, it) }
                    )
                }
            }
        }

        // 相似歌曲
        if (detail.similar.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("相似推荐", fontFamily = MusicPartyFonts.uiSansBold, fontSize = 15.sp)
            }
            items(detail.similar) { sim ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.openSongDetail(sim.id, sim.name) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = MusicPartyApi.resolveRelativeUrl(baseUrl, sim.coverUrl),
                            contentDescription = sim.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sim.name, fontFamily = MusicPartyFonts.uiSansSemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sim.displayArtists, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.enqueueSong(sim.id, sim.name) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "点歌")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSongRow(
    index: Int,
    song: SearchSong,
    baseUrl: String,
    onOpenSong: () -> Unit,
    onOpenAlbum: (() -> Unit)?,
    onEnqueue: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$index",
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )
            if (!song.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = MusicPartyApi.resolveRelativeUrl(baseUrl, song.coverUrl),
                    contentDescription = song.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(10.dp))
            }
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (song.album.isNotBlank()) {
                        Text(
                            text = " · ${song.album}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (onOpenAlbum != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (onOpenAlbum != null) Modifier.clickable(onClick = onOpenAlbum) else Modifier
                        )
                    }
                }
            }
            IconButton(onClick = onEnqueue) {
                Icon(Icons.Rounded.Add, contentDescription = "加入待播")
            }
        }
    }
}
