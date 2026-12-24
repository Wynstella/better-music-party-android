package com.wynstella.musicparty.ui.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import com.wynstella.musicparty.ui.catalog.CatalogPage
import com.wynstella.musicparty.ui.catalog.DetailOverlayHost
import com.wynstella.musicparty.ui.chat.ChatPage
import com.wynstella.musicparty.ui.components.AmbientBackdrop
import com.wynstella.musicparty.ui.profile.SettingsPage
import com.wynstella.musicparty.ui.queue.QueuePage
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun RoomScreen(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val rootPagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    var showLyricsOnPlayer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val palette = LocalCoverPalette.current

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
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // 1. 极简顶栏（连接状态点、人数/昵称、DAC徽标、瞬时同步重连）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    state.isHubConnected -> Color(0xFF2ED573)
                                    state.isReconnecting -> Color(0xFFFFA502)
                                    else -> Color(0xFFFF4757)
                                }
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = buildString {
                            append("${max(1, state.onlineUsers.size)} · ${state.currentUser?.name.orEmpty()}")
                            if (!state.isHubConnected) append(if (state.isReconnecting) " · 重连中" else " · 已断开")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    state.usbDacState.compactBadge?.let { badge ->
                        Surface(
                            shape = CircleShape,
                            color = if (state.usbDacState.bitPerfectActive) {
                                palette.glow.copy(alpha = 0.24f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.30f)
                            },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { scope.launch { rootPagerState.animateScrollToPage(4) } }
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

                    if (rootPagerState.currentPage == 0) {
                        IconButton(onClick = { showLyricsOnPlayer = !showLyricsOnPlayer }) {
                            Icon(
                                imageVector = if (showLyricsOnPlayer) Icons.Rounded.Album else Icons.Rounded.Lyrics,
                                contentDescription = if (showLyricsOnPlayer) "返回封面" else "全屏歌词",
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    IconButton(onClick = { vm.resyncToRoom() }) {
                        Icon(Icons.Rounded.Sync, contentDescription = "同步并重连", modifier = Modifier.size(20.dp))
                    }
                }

                // 2. 五页横向滑动主容器（播放 | 点歌 | 队列 | 动态 | 设置）
                HorizontalPager(
                    state = rootPagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    when (page) {
                        0 -> PlayerPage(
                            state = state,
                            showLyrics = showLyricsOnPlayer,
                            activeLyricIndex = activeLyricIndex,
                            onToggleLyrics = { showLyricsOnPlayer = !showLyricsOnPlayer },
                            vm = vm
                        )
                        1 -> CatalogPage(state = state, isDark = isDark, vm = vm)
                        2 -> QueuePage(state = state, isDark = isDark, vm = vm)
                        3 -> ChatPage(state = state, isDark = isDark, vm = vm)
                        4 -> SettingsPage(
                            state = state,
                            isDark = isDark,
                            vm = vm,
                            onOpenWebView = { path, title -> vm.openWebView(path, title) }
                        )
                    }
                }

                // 3. 底部五键悬浮胶囊导航栏（点击横向平滑切换页面）
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.56f else 0.80f),
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomNavIcon(
                            selected = rootPagerState.currentPage == 0,
                            accent = palette.glow,
                            ink = palette.ink,
                            onClick = { scope.launch { rootPagerState.animateScrollToPage(0) } }
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = "播放")
                        }
                        BottomNavIcon(
                            selected = rootPagerState.currentPage == 1,
                            accent = palette.glow,
                            ink = palette.ink,
                            onClick = { scope.launch { rootPagerState.animateScrollToPage(1) } }
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "点歌")
                        }
                        BottomNavIcon(
                            selected = rootPagerState.currentPage == 2,
                            accent = palette.glow,
                            ink = palette.ink,
                            onClick = { scope.launch { rootPagerState.animateScrollToPage(2) } }
                        ) {
                            BadgedBox(badge = {
                                if (state.queue.isNotEmpty()) {
                                    Badge { Text("${state.queue.size}") }
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "队列")
                            }
                        }
                        BottomNavIcon(
                            selected = rootPagerState.currentPage == 3,
                            accent = palette.glow,
                            ink = palette.ink,
                            onClick = { scope.launch { rootPagerState.animateScrollToPage(3) } }
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "动态")
                        }
                        BottomNavIcon(
                            selected = rootPagerState.currentPage == 4,
                            accent = palette.glow,
                            ink = palette.ink,
                            onClick = { scope.launch { rootPagerState.animateScrollToPage(4) } }
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "设置")
                        }
                    }
                }
            }

            // 作者 / 专辑 / 歌曲详情全屏叠加层
            if (state.detailStack.isNotEmpty()) {
                DetailOverlayHost(state = state, isDark = isDark, vm = vm)
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 48.dp)
            )
        }
    }
}

@Composable
private fun BottomNavIcon(
    selected: Boolean,
    accent: Color,
    ink: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) accent else Color.Transparent,
        contentColor = if (selected) ink else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

@Composable
private fun PlayerPage(
    state: RoomUiState,
    showLyrics: Boolean,
    activeLyricIndex: Int,
    onToggleLyrics: () -> Unit,
    vm: RoomViewModel
) {
    val palette = LocalCoverPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "playerMode"
            ) { lyricsMode ->
                if (!lyricsMode) {
                    CoverStage(
                        state = state,
                        activeLyric = state.lyrics.getOrNull(activeLyricIndex),
                        onToggleLyrics = onToggleLyrics,
                        vm = vm
                    )
                } else {
                    LyricsStage(
                        lyrics = state.lyrics,
                        activeIndex = activeLyricIndex,
                        prefs = state.displayPrefs,
                        onTapExit = onToggleLyrics
                    )
                }
            }
        }

        // 进度条
        ProgressSection(
            positionSec = state.positionSec,
            durationSec = state.durationSec,
            isOwner = state.isRoomOwner,
            onSeek = { vm.seekRoomTo(it) }
        )

        Spacer(Modifier.height(6.dp))

        // 播控栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverStage(
    state: RoomUiState,
    activeLyric: LyricLine?,
    onToggleLyrics: () -> Unit,
    vm: RoomViewModel
) {
    val music = state.nowPlaying
    val baseUrl = state.connectedBaseUrl.orEmpty()
    val resolvedCover = MusicPartyApi.resolveRelativeUrl(baseUrl, music?.coverUrl)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
                .shadow(24.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onToggleLyrics),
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
                    fontSize = 58.sp,
                    fontFamily = MusicPartyFonts.displaySerifBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // 更大、真正加粗的衬线主标题（点击打开歌曲详情）
        Text(
            text = music?.name ?: "等待点歌…",
            fontFamily = MusicPartyFonts.displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 31.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = music != null && music.id.isNotBlank()) {
                    music?.let { vm.openSongDetail(it.id, it.name) }
                }
        )

        Spacer(Modifier.height(8.dp))

        // 可点击的作者 + 专辑链接行
        if (music != null) {
            val refs = music.artistRefs.orEmpty()
            FlowRow(
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (refs.isNotEmpty()) {
                    refs.forEachIndexed { idx, ref ->
                        Text(
                            text = ref.name,
                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { vm.openArtistDetail(ref.id, ref.name) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        if (idx < refs.lastIndex) {
                            Text(
                                text = " / ",
                                fontFamily = MusicPartyFonts.uiSans,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = music.displayArtists,
                        fontFamily = MusicPartyFonts.uiSansSemiBold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f)
                    )
                }

                if (!music.album.isNullOrBlank()) {
                    Text(
                        text = " · ",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = music.album,
                        fontFamily = MusicPartyFonts.uiSansSemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !music.albumId.isNullOrBlank()) {
                                music.albumId?.let { vm.openAlbumDetail(it, music.album) }
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 加粗的迷你同步歌词（点击进入全屏歌词）
        AnimatedContent(
            targetState = activeLyric,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "miniLyric"
        ) { line ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleLyrics)
            ) {
                if (line != null) {
                    if (state.displayPrefs.showOriginal) {
                        Text(
                            text = line.text,
                            fontFamily = MusicPartyFonts.uiSansBold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f)
                        )
                    }
                    if (state.displayPrefs.showTranslation && !line.translation.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = line.translation,
                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f)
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
    prefs: com.wynstella.musicparty.core.model.DisplayPrefs,
    onTapExit: () -> Unit
) {
    if (lyrics.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onTapExit),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "暂无歌词（点按返回封面）",
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onTapExit)
    ) {
        itemsIndexed(lyrics) { idx, line ->
            val isActive = idx == activeIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val scale = prefs.lyricSize
                if (prefs.showOriginal) {
                    Text(
                        text = line.text,
                        fontFamily = if (isActive) MusicPartyFonts.uiSansBold else MusicPartyFonts.uiSansSemiBold,
                        fontSize = (if (isActive) 25f else 18f).times(scale).sp,
                        lineHeight = (if (isActive) 34f else 26f).times(scale).sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (isActive) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.44f)
                    )
                }
                if (prefs.showTranslation && !line.translation.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = line.translation,
                        fontFamily = MusicPartyFonts.uiSansSemiBold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (if (isActive) 15.5f else 13.5f).times(scale).sp,
                        textAlign = TextAlign.Center,
                        color = if (isActive) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.86f)
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f)
                    )
                }
                if (prefs.showRoman && !line.roman.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = line.roman,
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = (12f * scale).sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f)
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
