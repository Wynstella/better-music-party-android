package com.wynstella.musicparty.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.wynstella.musicparty.ui.theme.LocalCoverPalette

/**
 * 基于 OKLCH 4 通道封面色阶的平滑动态氛围背景：
 * 切歌时以 900ms 缓动过渡 4 个径向光晕与底色，既保留 Web 端取色质感，又兼顾移动端文字可读性。
 */
@Composable
fun AmbientBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalCoverPalette.current
    val ramp = if (isDark) palette.dark else palette.light

    val c0 by animateColorAsState(ramp.getOrElse(0) { Color(0xFF1A2220) }, tween(900), label = "c0")
    val c1 by animateColorAsState(ramp.getOrElse(1) { Color(0xFF23322E) }, tween(900), label = "c1")
    val c2 by animateColorAsState(ramp.getOrElse(2) { Color(0xFF2D403A) }, tween(900), label = "c2")
    val c3 by animateColorAsState(ramp.getOrElse(3) { Color(0xFF39524A) }, tween(900), label = "c3")
    val glow by animateColorAsState(palette.glow, tween(900), label = "glow")

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(c0, c1, c2)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = if (isDark) 0.58f else 0.52f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.16f),
                    radius = size.maxDimension * 0.65f
                ),
                radius = size.maxDimension * 0.65f,
                center = Offset(size.width * 0.15f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = if (isDark) 0.34f else 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.32f),
                    radius = size.maxDimension * 0.58f
                ),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * 0.85f, size.height * 0.32f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = if (isDark) 0.55f else 0.42f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.88f),
                    radius = size.maxDimension * 0.6f
                ),
                radius = size.maxDimension * 0.6f,
                center = Offset(size.width * 0.5f, size.height * 0.88f)
            )
        }
        content()
    }
}
