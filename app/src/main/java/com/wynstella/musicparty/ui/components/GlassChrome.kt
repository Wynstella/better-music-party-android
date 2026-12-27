package com.wynstella.musicparty.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wynstella.musicparty.ui.theme.LocalCoverPalette
import com.wynstella.musicparty.ui.theme.MusicPartyFonts

/**
 * 统一的高级感磨砂玻璃卡片（带细腻高光描边，取代生硬默认 Surface）
 */
@Composable
fun GlassCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: Dp = 15.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val bg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.34f else 0.56f)
    val border = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.13f else 0.09f)
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        shape = shape,
        color = bg,
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

/**
 * 统一的行级玻璃条目容器（用于歌曲行、歌单行、队列项等）
 */
@Composable
fun GlassRowSurface(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 17.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val bg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.32f else 0.54f)
    val border = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.11f else 0.08f)
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        shape = shape,
        color = bg,
        border = BorderStroke(0.7.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        content = content
    )
}

/**
 * 精致胶囊分段切换栏（取代所有笨重的默认 Material FilterChip）
 */
@Composable
fun GlassPillTabs(
    tabs: List<Pair<Int, String>>,
    selectedId: Int,
    isDark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCoverPalette.current
    val trackBg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.28f else 0.44f)
    val trackBorder = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.12f else 0.08f)

    Surface(
        shape = CircleShape,
        color = trackBg,
        border = BorderStroke(0.75.dp, trackBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (id, label) ->
                val active = id == selectedId
                val pillBg by animateColorAsState(
                    targetValue = if (active) palette.glow else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tabBg"
                )
                val pillFg by animateColorAsState(
                    targetValue = if (active) palette.ink else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.74f),
                    animationSpec = tween(220),
                    label = "tabFg"
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0.97f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                    label = "tabScale"
                )

                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    contentColor = pillFg,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .clip(CircleShape)
                        .clickable { onSelect(id) }
                ) {
                    Text(
                        text = label,
                        fontFamily = if (active) MusicPartyFonts.uiSansBold else MusicPartyFonts.uiSansSemiBold,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * 精致磨砂圆角搜索/输入框（无厚重外框标签）
 */
@Composable
fun GlassSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDark: Boolean,
    imeAction: ImeAction = ImeAction.Search,
    onSubmit: () -> Unit = {},
    showSearchIcon: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.34f else 0.56f)
    val border = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.14f else 0.10f)
    val ink = MaterialTheme.colorScheme.onBackground

    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showSearchIcon) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.56f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = 14.sp,
                        color = ink.copy(alpha = 0.48f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = MusicPartyFonts.uiSans,
                        fontSize = 14.5.sp,
                        color = ink
                    ),
                    cursorBrush = SolidColor(LocalCoverPalette.current.glow),
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onSearch = { onSubmit() },
                        onSend = { onSubmit() },
                        onDone = { onSubmit() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.10f))
                        .clickable { onValueChange("") }
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "清空",
                        tint = ink.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * 统一的编辑杂志风二级页面标题头
 */
@Composable
fun EditorialPageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            fontFamily = MusicPartyFonts.displaySerifBold,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            letterSpacing = (-0.3).sp
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontFamily = MusicPartyFonts.uiSansSemiBold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}
