package com.wynstella.musicparty.ui.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wynstella.musicparty.core.lyrics.LyricLine
import com.wynstella.musicparty.core.lyrics.LyricParser
import com.wynstella.musicparty.core.network.MusicPartyApi
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.catalog.SearchSheet
import com.wynstella.musicparty.ui.chat.ChatSheet
import com.wynstella.musicparty.ui.components.AmbientBackdrop
import com.wynstella.musicparty.ui.profile.ProfileSheet
import com.wynstella.musicparty.ui.queue.QueueSheet
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import kotlinx.coroutines.launch
import kotlin.math.max

private enum class ActiveSheet { NONE, QUEUE, SEARCH, CHAT, PROFILE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val palette = LocalCoverPalette.current

    // 弹窗打开时主舞台轻微后退缩放，增强丝滑景深层次
    val stageScale by animateFloatAsState(
        targetValue = if (activeSheet == ActiveSheet.NONE) 1f else 0.955f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "stageScale"
    )

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val activeLyricIndex = remember(state.lyrics, state.positionSec, state.displayPrefs.lyricOffsetSec) {
        LyricParser.findActiveIndex(state.lyrics, state.positionSec + state.displayPrefs.lyricOffsetSec)
    }

    AmbientBackdrop(
        isDark = isDark,
        intensity = state.displayPrefs.backgroundIntensity,
        speedScale = state.displayPrefs.backgroundSpeed
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = stageScale
                        scaleY = stageScale
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                // 1. 极简顶栏（去冗余文字，仅保留状态点、人数/昵称、DAC徽标与纯图标操作）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.isHubConnected) Color(0xFF2ED573) else Color(0xFFFFA502))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${max(1, state.onlineUsers.size)} · ${state.currentUser?.name.orEmpty()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    state.usbDacState.compactBadge?.let { badge ->
                        Surface(
                            shape = CircleShape,
                            color = if (state.usbDacState.bitPerfectActive) {
                                palette.glow.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.28f)
                            },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { activeSheet = ActiveSheet.PROFILE }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Usb,
                                    contentDescription = "USB DAC",
                                    tint = if (state.usbDacState.bitPerfectActive) palette.glow else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(badge, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    IconButton(onClick = { vm.resyncToRoom() }) {
                        Icon(Icons.Rounded.Sync, contentDescription = "同步进度", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { vm.disconnectRoom() }) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "切换房间", modifier = Modifier.size(20.dp))
                    }
                }

                // 极简双点分页指示器（无文字干扰）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(2) { idx ->
                        val selected = pagerState.currentPage == idx
                        val w by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dotW")
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(5.dp)
                                .width(w)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
                                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f)
                                )
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                        )
                    }
                }

                // 2. 主舞台 Pager（唱片 <-> 全屏双语歌词）
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    if (page == 0) {
                        CoverStage(
                            state = state,
                            activeLyric = state.lyrics.getOrNull(activeLyricIndex)
                        )
                    } else {
                        LyricsStage(
                            lyrics = state.lyrics,
                            activeIndex = activeLyricIndex,
                            prefs = state.displayPrefs
                        )
                    }
                }

                // 3. 进度条与播控
                ProgressSection(
                    positionSec = state.positionSec,
                    durationSec = state.durationSec,
                    isOwner = state.isRoomOwner,
                    onSeek = { vm.seekRoomTo(it) }
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.likeCurrentSong() }) {
                            Icon(
                                imageVector = if (state.hasLikedRoomSong) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                                contentDescription = "点赞",
                                tint = if (state.hasLikedRoomSong) palette.glow else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (state.likeCount > 0) {
                            Text("${state.likeCount}", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    IconButton(onClick = { vm.toggleMute() }) {
                        Icon(
                            imageVector = if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "静音"
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            if (state.isRoomOwner) vm.toggleRoomPlayback() else vm.toggleLocalPause()
                        },
                        modifier = Modifier.size(62.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = palette.glow,
                            contentColor = palette.ink
                        )
                    ) {
                        val paused = if (state.isRoomOwner) state.roomPaused else state.isLocalPaused
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "播放/暂停",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(onClick = { vm.nextSong() }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "切歌", modifier = Modifier.size(28.dp))
                    }

                    IconButton(onClick = { vm.toggleNeteaseFavorite() }) {
                        Icon(
                            imageVector = if (state.isNeteaseFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "红心",
                            tint = if (state.isNeteaseFavorited) Color(0xFFFF4D6D) else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 4. 极简纯图标底部胶囊栏（去除多余文字标签）
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.52f else 0.76f),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { activeSheet = ActiveSheet.SEARCH }) {
                            Icon(Icons.Rounded.Search, contentDescription = "点歌")
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.QUEUE }) {
                            BadgedBox(badge = {
                                if (state.queue.isNotEmpty()) {
                                    Badge { Text("${state.queue.size}") }
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "队列")
                            }
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.CHAT }) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "动态")
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.PROFILE }) {
                            Icon(Icons.Rounded.PersonOutline, contentDescription = "设置")
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 50.dp)
            )
        }
    }

    when (activeSheet) {
        ActiveSheet.QUEUE -> QueueSheet(
            state = state,
            onTop = { vm.topQueuedSong(it) },
            onRemove = { vm.removeQueuedSong(it) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.SEARCH -> SearchSheet(
            state = state,
            onSearch = { vm.searchSongs(it) },
            onLoadDaily = { vm.loadDailyRecommendations() },
            onLoadPlaylists = { vm.loadMyPlaylists() },
            onSelectPlaylist = { vm.loadPlaylistSongs(it) },
            onEnqueue = { id, name -> vm.enqueueSong(id, name) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.CHAT -> ChatSheet(
            state = state,
            onSend = { vm.sendChat(it) },
            onReact = { vm.reactChat(it) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.PROFILE -> ProfileSheet(
            state = state,
            vm = vm,
            onOpenWebView = { path, title ->
                activeSheet = ActiveSheet.NONE
                vm.openWebView(path, title)
            },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.NONE -> Unit
    }
}

@Composable
private fun CoverStage(
    state: RoomUiState,
    activeLyric: LyricLine?
) {
    val music = state.nowPlaying
    val baseUrl = state.connectedBaseUrl.orEmpty()
    val resolvedCover = MusicPartyApi.resolveRelativeUrl(baseUrl, music?.coverUrl)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .aspectRatio(1f)
                .shadow(22.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!resolvedCover.isNullOrBlank()) {
                AsyncImage(
                    model = resolvedCover,
                    contentDescription = music?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "♪",
                    fontSize = 56.sp,
                    fontFamily = MusicPartyFonts.displaySerif,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = music?.name ?: "等待点歌…",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (music != null) {
                buildString {
                    append(music.displayArtists)
                    if (state.enqueuerName.isNotBlank()) append(" · ${state.enqueuerName}")
                }
            } else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(18.dp))

        AnimatedContent(
            targetState = activeLyric,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "miniLyric"
        ) { line ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (line != null) {
                    if (state.displayPrefs.showOriginal) {
                        Text(
                            text = line.text,
                            fontFamily = MusicPartyFonts.uiSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                        )
                    }
                    if (state.displayPrefs.showTranslation && !line.translation.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = line.translation,
                            fontFamily = MusicPartyFonts.uiSans,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsStage(
    lyrics: List<LyricLine>,
    activeIndex: Int,
    prefs: com.wynstella.musicparty.core.model.DisplayPrefs
) {
    if (lyrics.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无歌词", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem(max(0, activeIndex - 2))
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(lyrics) { idx, line ->
            val isActive = idx == activeIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val scale = prefs.lyricSize
                if (prefs.showOriginal) {
                    Text(
                        text = line.text,
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = (if (isActive) 22f else 16.5f).times(scale).sp,
                        lineHeight = (if (isActive) 31f else 24f).times(scale).sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = if (isActive) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                    )
                }
                if (prefs.showTranslation && !line.translation.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = line.translation,
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = (13.5f * scale).sp,
                        textAlign = TextAlign.Center,
                        color = if (isActive) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
                if (prefs.showRoman && !line.roman.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = line.roman,
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = (11.5f * scale).sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressSection(
    positionSec: Double,
    durationSec: Double,
    isOwner: Boolean,
    onSeek: (Double) -> Unit
) {
    val safeDuration = max(1.0, durationSec)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val displayFraction = if (dragging) dragFraction else (positionSec / safeDuration).toFloat().coerceIn(0f, 1f)
    val palette = LocalCoverPalette.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = displayFraction,
            onValueChange = {
                if (isOwner) {
                    dragging = true
                    dragFraction = it
                }
            },
            onValueChangeFinished = {
                if (isOwner && dragging) {
                    dragging = false
                    onSeek(dragFraction * safeDuration)
                }
            },
            enabled = isOwner && durationSec > 0,
            colors = SliderDefaults.colors(
                thumbColor = palette.glow,
                activeTrackColor = palette.glow
            )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatTime(if (dragging) dragFraction * safeDuration else positionSec), style = MaterialTheme.typography.labelSmall)
            Text(formatTime(durationSec), style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun formatTime(seconds: Double): String {
    val total = max(0, seconds.toInt())
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}
