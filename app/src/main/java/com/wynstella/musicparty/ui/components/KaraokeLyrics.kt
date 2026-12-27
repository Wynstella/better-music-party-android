package com.wynstella.musicparty.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wynstella.musicparty.core.lyrics.LyricLine
import com.wynstella.musicparty.core.lyrics.LyricWord
import com.wynstella.musicparty.core.model.DisplayPrefs
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import com.wynstella.musicparty.ui.theme.MusicPartyFonts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * 60/120fps 帧级插值播放时钟：
 * 锚定 PlaybackController 的 positionSec，并在播放中按 VSync 帧间隔线性推进，
 * 让逐字歌词扫光与上浮动画彻底告别阶梯跳变，丝滑贴合屏幕高刷。
 */
@Composable
fun rememberInterpolatedPositionSec(
    positionSec: Double,
    isPlaying: Boolean,
    offsetSec: Float
): State<Double> {
    val state = remember { mutableDoubleStateOf(positionSec + offsetSec) }

    LaunchedEffect(positionSec, isPlaying, offsetSec) {
        val anchorPos = positionSec + offsetSec
        state.doubleValue = anchorPos
        if (!isPlaying) return@LaunchedEffect

        var startNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (startNs == 0L) startNs = frameNs
                val elapsed = ((frameNs - startNs) / 1_000_000_000.0).coerceIn(0.0, 0.35)
                state.doubleValue = anchorPos + elapsed
            }
        }
    }
    return state
}

/**
 * 全屏双语 + 逐字流体扫光歌词舞台：
 * - 上下边缘柔和渐隐遮罩（对齐网页端 monet-lyrics）
 * - 当前行弹簧放大居中；支持手势自由浏览（手动滚动后暂停自动跟随 4 秒，并提供一键回中按钮）
 * - 底部内置快捷歌词控制胶囊（原 / 译 / 音 / 偏移 -0.5s / +0.5s），无需跳出到设置页
 * - 房主点按任意一行可直达跳转
 */
@Composable
fun FullscreenKaraokeLyrics(
    lyrics: List<LyricLine>,
    activeIndex: Int,
    smoothPositionSec: Double,
    prefs: DisplayPrefs,
    canSeek: Boolean,
    onSeekTo: (Double) -> Unit,
    onTapExit: () -> Unit,
    onUpdatePrefs: ((DisplayPrefs) -> DisplayPrefs) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (lyrics.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTapExit
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "暂无歌词（轻点返回封面）",
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var userScrollingHold by remember { mutableStateOf(false) }

    // 手动滑动歌词时暂停自动居中 4 秒，防止跟用户抢滚动
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userScrollingHold = true
        } else if (userScrollingHold) {
            delay(4000L)
            userScrollingHold = false
        }
    }

    LaunchedEffect(activeIndex, userScrollingHold) {
        if (activeIndex >= 0 && !userScrollingHold) {
            listState.animateScrollToItem(index = max(0, activeIndex), scrollOffset = -210)
        }
    }

    val palette = LocalCoverPalette.current
    val baseInk = MaterialTheme.colorScheme.onBackground

    // 判断是否处于前奏或长间奏空白段（距离下一句 > 4.5s）
    val isInterlude = remember(lyrics, activeIndex, smoothPositionSec) {
        when {
            lyrics.isEmpty() -> false
            activeIndex < 0 -> smoothPositionSec < (lyrics.first().timeSec - 1.5)
            else -> {
                val cur = lyrics[activeIndex]
                val next = lyrics.getOrNull(activeIndex + 1)
                val lastWordEnd = cur.words.lastOrNull()?.let { it.startSec + it.durationSec } ?: (cur.timeSec + 3.0)
                next != null && (next.timeSec - lastWordEnd) > 4.5 && smoothPositionSec > (lastWordEnd + 0.8) && smoothPositionSec < (next.timeSec - 0.8)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 82.dp, bottom = 156.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.11f to Color.Black,
                            0.84f to Color.Black,
                            1.00f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timeSec}" }) { idx, line ->
                val isActive = idx == activeIndex
                val isPast = activeIndex >= 0 && idx < activeIndex

                val lineScale by animateFloatAsState(
                    targetValue = if (isActive) 1.0f else 0.92f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    label = "lyricScale"
                )
                val lineAlpha by animateFloatAsState(
                    targetValue = when {
                        isActive -> 1.0f
                        userScrollingHold -> 0.72f
                        isPast -> 0.44f
                        else -> 0.50f
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "lyricAlpha"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = lineScale
                            scaleY = lineScale
                            alpha = lineAlpha
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (canSeek) {
                                userScrollingHold = false
                                onSeekTo(line.timeSec)
                            } else {
                                onTapExit()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val scale = prefs.lyricSize
                    if (prefs.showOriginal) {
                        if (isActive && line.words.isNotEmpty()) {
                            KaraokeWordFlow(
                                words = line.words,
                                nowSec = smoothPositionSec,
                                fontSize = (26f * scale).sp,
                                lineHeight = (36f * scale).sp,
                                activeColor = baseInk,
                                glowTint = palette.glow,
                                inactiveColor = baseInk.copy(alpha = 0.34f)
                            )
                        } else {
                            Text(
                                text = line.text,
                                fontFamily = if (isActive) MusicPartyFonts.uiSansBold else MusicPartyFonts.uiSansSemiBold,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = (if (isActive) 26f else 19f).times(scale).sp,
                                lineHeight = (if (isActive) 36f else 27f).times(scale).sp,
                                textAlign = TextAlign.Center,
                                color = baseInk
                            )
                        }
                    }

                    if (prefs.showTranslation && !line.translation.isNullOrBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = line.translation,
                            fontFamily = MusicPartyFonts.uiSansSemiBold,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (if (isActive) 15.5f else 13.5f).times(scale).sp,
                            lineHeight = (if (isActive) 22f else 19f).times(scale).sp,
                            textAlign = TextAlign.Center,
                            color = baseInk.copy(alpha = if (isActive) 0.84f else 0.72f)
                        )
                    }

                    if (prefs.showRoman && !line.roman.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = line.roman,
                            fontFamily = MusicPartyFonts.uiSans,
                            fontSize = (12f * scale).sp,
                            textAlign = TextAlign.Center,
                            color = baseInk.copy(alpha = 0.56f)
                        )
                    }
                }
            }
        }

        // 手动浏览歌词时浮现“回到当前”快捷按钮
        AnimatedVisibility(
            visible = userScrollingHold && activeIndex >= 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 52.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.glow.copy(alpha = 0.90f),
                contentColor = palette.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        userScrollingHold = false
                        scope.launch {
                            listState.animateScrollToItem(index = max(0, activeIndex), scrollOffset = -210)
                        }
                    }
            ) {
                Text(
                    text = "回到当前",
                    fontFamily = MusicPartyFonts.uiSansSemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // 前奏 / 间奏三点呼吸律动指示器
        AnimatedVisibility(
            visible = isInterlude,
            enter = fadeIn(tween(380)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            InterludeBeatDots(tint = palette.glow)
        }

        // 底部歌词快捷工具胶囊（原 / 译 / 音 / 时间轴偏移微调）
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
            border = BorderStroke(0.7.dp, baseInk.copy(alpha = 0.12f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LyricPillChip("原", prefs.showOriginal, palette.glow, palette.ink) {
                    onUpdatePrefs { it.copy(showOriginal = !it.showOriginal) }
                }
                LyricPillChip("译", prefs.showTranslation, palette.glow, palette.ink) {
                    onUpdatePrefs { it.copy(showTranslation = !it.showTranslation) }
                }
                LyricPillChip("音", prefs.showRoman, palette.glow, palette.ink) {
                    onUpdatePrefs { it.copy(showRoman = !it.showRoman) }
                }
                LyricPillChip("-0.5s", false, palette.glow, palette.ink) {
                    onUpdatePrefs { it.copy(lyricOffsetSec = (it.lyricOffsetSec - 0.5f).coerceIn(-5f, 5f)) }
                }
                if (prefs.lyricOffsetSec != 0f) {
                    LyricPillChip("%+.1fs".format(prefs.lyricOffsetSec), true, palette.glow, palette.ink) {
                        onUpdatePrefs { it.copy(lyricOffsetSec = 0f) }
                    }
                }
                LyricPillChip("+0.5s", false, palette.glow, palette.ink) {
                    onUpdatePrefs { it.copy(lyricOffsetSec = (it.lyricOffsetSec + 0.5f).coerceIn(-5f, 5f)) }
                }
            }
        }
    }
}

@Composable
private fun LyricPillChip(
    label: String,
    active: Boolean,
    accent: Color,
    ink: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.88f) else Color.Transparent,
        contentColor = if (active) ink else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = MusicPartyFonts.uiSansSemiBold,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

/**
 * 封面舞台底部的迷你逐字扫光歌词
 */
@Composable
fun MiniKaraokeLyric(
    line: LyricLine?,
    smoothPositionSec: Double,
    prefs: DisplayPrefs,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCoverPalette.current
    val baseInk = MaterialTheme.colorScheme.onBackground

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
    ) {
        if (line != null) {
            if (prefs.showOriginal) {
                if (line.words.isNotEmpty()) {
                    KaraokeWordFlow(
                        words = line.words,
                        nowSec = smoothPositionSec,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        activeColor = baseInk,
                        glowTint = palette.glow,
                        inactiveColor = baseInk.copy(alpha = 0.36f),
                        maxLiftDp = 1.6f,
                        maxLines = 2
                    )
                } else {
                    Text(
                        text = line.text,
                        fontFamily = MusicPartyFonts.uiSansBold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = baseInk.copy(alpha = 0.96f)
                    )
                }
            }
            if (prefs.showTranslation && !line.translation.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = line.translation,
                    fontFamily = MusicPartyFonts.uiSansSemiBold,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = baseInk.copy(alpha = 0.68f)
                )
            }
        }
    }
}

/**
 * 逐字/逐词流体渐变扫光 + 呼吸微抬渲染器
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeWordFlow(
    words: List<LyricWord>,
    nowSec: Double,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    activeColor: Color,
    glowTint: Color,
    inactiveColor: Color,
    maxLiftDp: Float = 2.6f,
    maxLines: Int = Int.MAX_VALUE
) {
    FlowRow(
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.Center,
        maxLines = maxLines,
        modifier = Modifier.fillMaxWidth()
    ) {
        words.forEach { w ->
            val dur = max(0.06, w.durationSec)
            val progress = ((nowSec - w.startSec) / dur).toFloat().coerceIn(0f, 1f)
            val isSinging = progress > 0f && progress < 1f
            val pulse = if (isSinging) sin(progress * PI).toFloat() else 0f
            val liftDp = -(pulse * maxLiftDp + if (progress >= 1f) maxLiftDp * 0.28f else 0f)
            val wordScale = 1f + pulse * 0.045f

            val style = when {
                progress <= 0.001f -> TextStyle(
                    fontFamily = MusicPartyFonts.uiSansBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = inactiveColor
                )
                progress >= 0.999f -> TextStyle(
                    fontFamily = MusicPartyFonts.uiSansBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = activeColor
                )
                else -> {
                    val feather = 0.24f
                    val lead = (progress - feather * 0.5f).coerceIn(0f, 0.998f)
                    val trail = (progress + feather * 0.5f).coerceIn(lead + 0.001f, 1f)
                    val highlight = androidx.compose.ui.graphics.lerp(activeColor, glowTint, 0.22f)
                    TextStyle(
                        fontFamily = MusicPartyFonts.uiSansBold,
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        brush = Brush.horizontalGradient(
                            0f to activeColor,
                            lead to highlight,
                            trail to inactiveColor,
                            1f to inactiveColor
                        )
                    )
                }
            }

            Text(
                text = w.text,
                style = style,
                modifier = Modifier.graphicsLayer {
                    translationY = liftDp.dp.toPx()
                    scaleX = wordScale
                    scaleY = wordScale
                }
            )
        }
    }
}


/**
 * Apple Music 风格前奏 / 间奏三点呼吸律动指示器
 */
@Composable
private fun InterludeBeatDots(tint: Color) {
    val transition = rememberInfiniteTransition(label = "interlude")
    val p0 by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse, initialStartOffset = StartOffset(0)),
        label = "dot0"
    )
    val p1 by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse, initialStartOffset = StartOffset(200)),
        label = "dot1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse, initialStartOffset = StartOffset(400)),
        label = "dot2"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(p0, p1, p2).forEach { v ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        val s = 0.72f + v * 0.42f
                        scaleX = s
                        scaleY = s
                        alpha = 0.35f + v * 0.65f
                    }
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}
