package com.wynstella.musicparty.ui.room

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import com.wynstella.musicparty.ui.components.FullscreenKaraokeLyrics
import com.wynstella.musicparty.ui.components.MiniKaraokeLyric
import com.wynstella.musicparty.ui.components.rememberInterpolatedPositionSec
import com.wynstella.musicparty.ui.profile.SettingsPage
import com.wynstella.musicparty.ui.queue.QueuePage
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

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

    // 安卓系统返回手势优先级：关闭详情层栈 -> 退出全屏歌词 -> 返回播放页
    BackHandler(enabled = state.detailStack.isNotEmpty() || showLyricsOnPlayer || rootPagerState.currentPage != 0) {
        when {
            state.detailStack.isNotEmpty() -> vm.popDetail()
            showLyricsOnPlayer -> showLyricsOnPlayer = false
            rootPagerState.currentPage != 0 -> scope.launch { rootPagerState.animateScrollToPage(0) }
        }
    }

    LaunchedEffect(rootPagerState.currentPage) {
        if (rootPagerState.currentPage == 3) {
            vm.markChatRead()
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    // 60/120fps 帧级插值播放时钟，驱动逐字歌词丝滑扫光
    val smoothPositionSec by rememberInterpolatedPositionSec(
        positionSec = state.positionSec,
        isPlaying = state.isPlaying && !state.roomPaused && !state.isLocalPaused,
        offsetSec = state.displayPrefs.lyricOffsetSec
    )

    val activeLyricIndex = remember(state.lyrics, smoothPositionSec) {
        LyricParser.findActiveIndex(state.lyrics, smoothPositionSec)
    }

    val statusDotColor by animateColorAsState(
        targetValue = when {
            state.isHubConnected -> Color(0xFF2ED573)
            state.isReconnecting -> Color(0xFFFFA502)
            else -> Color(0xFFFF4757)
        },
        animationSpec = tween(350),
        label = "statusDot"
    )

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
                // 1. 极简顶栏（平滑状态点、人数/昵称、DAC徽标、歌词切换与瞬时同步）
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
                            .background(statusDotColor)
                    )
                    Spacer(Modifier.width(7.dp))
                    MiniEqualizerBars(
                        active = state.isPlaying && !state.roomPaused && !state.isLocalPaused,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                    )
                    Spacer(Modifier.width(7.dp))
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
                                .springBounceClick { scope.launch { rootPagerState.animateScrollToPage(4) } }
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

                    AnimatedVisibility(
                        visible = rootPagerState.currentPage == 0,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.85f),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f)
                    ) {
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
                    val pageOffset = abs(
                        (rootPagerState.currentPage - page) + rootPagerState.currentPageOffsetFraction
                    ).coerceIn(0f, 1f)
                    val pageScale = 1f - 0.055f * pageOffset
                    val pageAlpha = 1f - 0.28f * pageOffset

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                                alpha = pageAlpha
                            }
                    ) {
                        when (page) {
                            0 -> PlayerPage(
                                state = state,
                                showLyrics = showLyricsOnPlayer,
                                smoothPositionSec = smoothPositionSec,
                                activeLyricIndex = activeLyricIndex,
                                onToggleLyrics = { showLyricsOnPlayer = !showLyricsOnPlayer },
                                vm = vm
                            )
                            1 -> CatalogPage(state = state, isDark = isDark, vm = vm, isPageActive = rootPagerState.currentPage == 1)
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
                }

                // 3. 底部五键悬浮通透玻璃胶囊导航栏（自然融入封面流体光晕）
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.36f else 0.48f),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.14f else 0.10f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        val slotWidth = maxWidth / 5f
                        val indicatorWidth = 52.dp
                        val pagerPos = (rootPagerState.currentPage + rootPagerState.currentPageOffsetFraction).coerceIn(0f, 4f)
                        val frac = pagerPos - pagerPos.toInt()
                        val stretchX = 1f + sin(frac * PI).toFloat() * 0.16f
                        val indicatorX = slotWidth * pagerPos + (slotWidth - indicatorWidth) / 2f

                        Box(
                            modifier = Modifier
                                .offset(x = indicatorX)
                                .size(width = indicatorWidth, height = 44.dp)
                                .graphicsLayer {
                                    scaleX = stretchX
                                    scaleY = 1f - (stretchX - 1f) * 0.25f
                                }
                                .clip(CircleShape)
                                .background(palette.glow)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomNavIcon(
                                selected = rootPagerState.currentPage == 0,
                                ink = palette.ink,
                                modifier = Modifier.weight(1f),
                                onClick = { scope.launch { rootPagerState.animateScrollToPage(0) } }
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = "播放")
                            }
                            BottomNavIcon(
                                selected = rootPagerState.currentPage == 1,
                                ink = palette.ink,
                                modifier = Modifier.weight(1f),
                                onClick = { scope.launch { rootPagerState.animateScrollToPage(1) } }
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "点歌")
                            }
                            BottomNavIcon(
                                selected = rootPagerState.currentPage == 2,
                                ink = palette.ink,
                                modifier = Modifier.weight(1f),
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
                                ink = palette.ink,
                                modifier = Modifier.weight(1f),
                                onClick = { scope.launch { rootPagerState.animateScrollToPage(3) } }
                            ) {
                                BadgedBox(badge = {
                                    if (state.unreadChatCount > 0 && rootPagerState.currentPage != 3) {
                                        Badge { Text("${state.unreadChatCount}") }
                                    }
                                }) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "动态")
                                }
                            }
                            BottomNavIcon(
                                selected = rootPagerState.currentPage == 4,
                                ink = palette.ink,
                                modifier = Modifier.weight(1f),
                                onClick = { scope.launch { rootPagerState.animateScrollToPage(4) } }
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = "设置")
                            }
                        }
                    }
                }
            }

            // 作者 / 专辑 / 歌曲详情全屏叠加层（平滑上滑入场动效）
            AnimatedVisibility(
                visible = state.detailStack.isNotEmpty(),
                enter = slideInVertically(
                    initialOffsetY = { it / 5 },
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(220)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 5 },
                    animationSpec = tween(180)
                ) + fadeOut(tween(160))
            ) {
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
    ink: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val fg by animateColorAsState(
        targetValue = if (selected) ink else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
        animationSpec = tween(220),
        label = "navFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.96f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "navScale"
    )

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = fg,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .springBounceClick(onClick = onClick)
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
    smoothPositionSec: Double,
    activeLyricIndex: Int,
    onToggleLyrics: () -> Unit,
    vm: RoomViewModel
) {
    val palette = LocalCoverPalette.current
    val paused = if (state.isRoomOwner) state.roomPaused else state.isLocalPaused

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
                transitionSpec = {
                    (fadeIn(tween(300)) + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    )) togetherWith (fadeOut(tween(200)) + scaleOut(targetScale = 0.96f))
                },
                label = "playerMode"
            ) { lyricsMode ->
                if (!lyricsMode) {
                    CoverStage(
                        state = state,
                        isPlayingActive = !paused && state.isPlaying,
                        activeLyric = state.lyrics.getOrNull(activeLyricIndex),
                        smoothPositionSec = smoothPositionSec,
                        onToggleLyrics = onToggleLyrics,
                        vm = vm
                    )
                } else {
                    FullscreenKaraokeLyrics(
                        lyrics = state.lyrics,
                        activeIndex = activeLyricIndex,
                        smoothPositionSec = smoothPositionSec,
                        prefs = state.displayPrefs,
                        canSeek = state.isRoomOwner,
                        onSeekTo = { vm.seekRoomTo(it) },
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

        // 播控栏（弹性按压微交互）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val likeTint by animateColorAsState(
                targetValue = if (state.hasLikedRoomSong) palette.glow else MaterialTheme.colorScheme.onBackground,
                animationSpec = tween(250),
                label = "likeTint"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                HaloPulseActionButton(
                    active = state.hasLikedRoomSong,
                    haloColor = palette.glow,
                    onClick = { vm.likeCurrentSong() }
                ) {
                    Icon(
                        imageVector = if (state.hasLikedRoomSong) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                        contentDescription = "点赞",
                        tint = likeTint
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

            val playBtnScale by animateFloatAsState(
                targetValue = if (paused) 0.96f else 1.03f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                label = "playScale"
            )
            FilledIconButton(
                onClick = {
                    if (state.isRoomOwner) vm.toggleRoomPlayback() else vm.toggleLocalPause()
                },
                modifier = Modifier
                    .size(58.dp)
                    .graphicsLayer {
                        scaleX = playBtnScale
                        scaleY = playBtnScale
                    },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = palette.glow,
                    contentColor = palette.ink
                )
            ) {
                AnimatedContent(
                    targetState = paused,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.78f)) togetherWith
                            (fadeOut(tween(140)) + scaleOut(targetScale = 0.78f))
                    },
                    label = "playIcon"
                ) { isPaused ->
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = "播放/暂停",
                        modifier = Modifier.size(29.dp)
                    )
                }
            }

            val skipNudge = remember { Animatable(0f) }
            val skipScope = rememberCoroutineScope()
            IconButton(
                onClick = {
                    skipScope.launch {
                        skipNudge.snapTo(0f)
                        skipNudge.animateTo(18f, tween(90))
                        skipNudge.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    }
                    vm.nextSong()
                },
                modifier = Modifier.graphicsLayer { translationX = skipNudge.value }
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "切歌", modifier = Modifier.size(28.dp))
            }

            val favTint by animateColorAsState(
                targetValue = if (state.isNeteaseFavorited) Color(0xFFFF4D6D) else MaterialTheme.colorScheme.onBackground,
                animationSpec = tween(250),
                label = "favTint"
            )
            HaloPulseActionButton(
                active = state.isNeteaseFavorited,
                haloColor = Color(0xFFFF4D6D),
                onClick = { vm.toggleNeteaseFavorite() }
            ) {
                Icon(
                    imageVector = if (state.isNeteaseFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "红心",
                    tint = favTint
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverStage(
    state: RoomUiState,
    isPlayingActive: Boolean,
    activeLyric: LyricLine?,
    smoothPositionSec: Double,
    onToggleLyrics: () -> Unit,
    vm: RoomViewModel
) {
    val music = state.nowPlaying
    val palette = LocalCoverPalette.current
    val baseUrl = state.connectedBaseUrl.orEmpty()
    val resolvedCover = MusicPartyApi.resolveRelativeUrl(baseUrl, music?.coverUrl)

    // 播放/暂停呼吸缩放与柔光投影动效（类 Apple Music / 网页端唱片呼吸感）
    val coverScale by animateFloatAsState(
        targetValue = if (isPlayingActive) 1.0f else 0.90f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "coverBreath"
    )
    val coverShadow by animateDpAsState(
        targetValue = if (isPlayingActive) 28.dp else 10.dp,
        animationSpec = tween(420),
        label = "coverShadow"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 2.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .widthIn(max = 268.dp)
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = coverScale
                    scaleY = coverScale
                }
                .shadow(
                    elevation = coverShadow,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = palette.glow.copy(alpha = 0.52f),
                    spotColor = palette.glow.copy(alpha = 0.52f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .springBounceClick(onClick = onToggleLyrics),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = resolvedCover,
                transitionSpec = {
                    (fadeIn(tween(380)) + scaleIn(initialScale = 0.93f, animationSpec = spring(dampingRatio = 0.82f))) togetherWith
                        (fadeOut(tween(240)) + scaleOut(targetScale = 1.04f))
                },
                label = "coverCrossfade"
            ) { url ->
                if (!url.isNullOrBlank()) {
                    AsyncImage(
                        model = url,
                        contentDescription = music?.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "♪",
                            fontSize = 58.sp,
                            fontFamily = MusicPartyFonts.displaySerifBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // 精致加粗衬线主标题（切歌时轻盈上浮显现，点击打开歌曲详情）
            AnimatedContent(
                targetState = music?.name ?: "等待点歌…",
                transitionSpec = {
                    (fadeIn(tween(300)) + slideInVertically(initialOffsetY = { 18 })) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -14 }))
                },
                label = "trackTitleMotion"
            ) { titleText ->
                Text(
                    text = titleText,
                    fontFamily = MusicPartyFonts.displaySerifBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    letterSpacing = (-0.35).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = music != null && music.id.isNotBlank()) {
                            music?.let { vm.openSongDetail(it.id, it.name) }
                        }
                )
            }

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
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.84f),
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
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.84f)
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

            if (state.enqueuerName.isNotBlank() || state.isRoomOwner) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.enqueuerName.isNotBlank()) {
                        Text(
                            text = "由 ${state.enqueuerName} 点播",
                            fontFamily = MusicPartyFonts.uiSans,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f)
                        )
                    }
                    if (state.isRoomOwner && music.id.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                                .clickable { vm.requestSongDownload(music.id, music.name) }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "存曲库",
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "存曲库",
                                fontFamily = MusicPartyFonts.uiSansSemiBold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
        }

        // 60/120fps 逐字扫光迷你歌词（轻点进入全屏逐字歌词）
        AnimatedContent(
            targetState = activeLyric,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(initialOffsetY = { 16 })) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -16 }))
            },
            label = "miniKaraokeLyric"
        ) { line ->
            MiniKaraokeLyric(
                line = line,
                smoothPositionSec = smoothPositionSec,
                prefs = state.displayPrefs,
                onClick = onToggleLyrics
            )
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
    val ink = MaterialTheme.colorScheme.onBackground

    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 7.dp else 4.5.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "progressHeight"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(isOwner, safeDuration) {
                    if (!isOwner || durationSec <= 0.0) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeek(frac * safeDuration)
                    }
                }
                .pointerInput(isOwner, safeDuration) {
                    if (!isOwner || durationSec <= 0.0) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragging = false
                            onSeek(dragFraction * safeDuration)
                        },
                        onDragCancel = {
                            dragging = false
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction.coerceIn(0f, 1f))
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = if (dragging) 0.92f else 0.76f))
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTime(if (dragging) dragFraction * safeDuration else positionSec),
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 11.5.sp,
                color = ink.copy(alpha = 0.68f)
            )
            Text(
                text = formatTime(durationSec),
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 11.5.sp,
                color = ink.copy(alpha = 0.68f)
            )
        }
    }
}

private fun Modifier.springBounceClick(
    pressedScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "bounceClick"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

private fun formatTime(seconds: Double): String {
    val total = max(0, seconds.toInt())
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}


/**
 * 激活时触发弹性爆发缩放 + 同心光晕扩散环的触感微交互按钮
 */
@Composable
private fun HaloPulseActionButton(
    active: Boolean,
    haloColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val iconScale = remember { Animatable(1f) }
    val haloProgress = remember { Animatable(0f) }
    var prevActive by remember { mutableStateOf(active) }

    LaunchedEffect(active) {
        val justActivated = !prevActive && active
        prevActive = active
        if (justActivated) {
            iconScale.snapTo(0.84f)
            haloProgress.snapTo(0f)
            launch {
                iconScale.animateTo(1.26f, tween(130))
                iconScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
            }
            launch {
                haloProgress.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
                haloProgress.snapTo(0f)
            }
        }
    }

    IconButton(
        onClick = onClick,
        modifier = Modifier
            .drawBehind {
                val p = haloProgress.value
                if (p > 0.01f && p < 0.99f) {
                    val radius = size.minDimension * (0.36f + p * 0.44f)
                    drawCircle(
                        color = haloColor.copy(alpha = (1f - p) * 0.55f),
                        radius = radius,
                        style = Stroke(width = (3.dp.toPx()) * (1f - p * 0.6f))
                    )
                }
            }
            .graphicsLayer {
                scaleX = iconScale.value
                scaleY = iconScale.value
            }
    ) {
        content()
    }
}

/**
 * 顶栏 3 柱迷你实时律动均衡器（播放中柔和跳动，暂停时优雅收拢）
 */
@Composable
private fun MiniEqualizerBars(
    active: Boolean,
    color: Color
) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val b1 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(540, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(12.dp)
    ) {
        listOf(b1, b2, b3).forEach { level ->
            val targetH by animateFloatAsState(
                targetValue = if (active) level else 0.25f,
                animationSpec = tween(220),
                label = "eqBarH"
            )
            Box(
                modifier = Modifier
                    .width(2.4.dp)
                    .height((12f * targetH).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color.copy(alpha = if (active) 0.92f else 0.42f))
            )
        }
    }
}
