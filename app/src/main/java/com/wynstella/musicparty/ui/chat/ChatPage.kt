package com.wynstella.musicparty.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wynstella.musicparty.ui.RoomUiState
import com.wynstella.musicparty.ui.RoomViewModel
import com.wynstella.musicparty.ui.theme.MusicPartyFonts

@Composable
fun ChatPage(
    state: RoomUiState,
    isDark: Boolean,
    vm: RoomViewModel
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val cardBg = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.72f)

    LaunchedEffect(state.roomEvents.size) {
        if (state.roomEvents.isNotEmpty()) {
            listState.animateScrollToItem(state.roomEvents.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "房间动态 (${state.onlineUsers.size} 人在线)",
            fontFamily = MusicPartyFonts.displaySerifBold,
            fontSize = 24.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )

        if (state.onlineUsers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.onlineUsers.forEach { member ->
                    val mins = (member.listeningSeconds ?: 0L) / 60L
                    Surface(shape = CircleShape, color = cardBg) {
                        Text(
                            text = if (mins > 0) "${member.name} · ${mins}m" else member.name,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(state.roomEvents, key = { it.id.ifBlank { "${it.sequence}_${it.sentAt}" } }) { ev ->
                val clickableSongId = ev.songId?.takeIf { it.isNotBlank() }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when {
                                ev.kind == "chat" -> vm.reactChat(ev.id)
                                clickableSongId != null -> vm.openSongDetail(clickableSongId, ev.songName.orEmpty())
                            }
                        }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ev.name.ifBlank { "房间成员" },
                                fontFamily = MusicPartyFonts.uiSansSemiBold,
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if ((ev.reactions ?: 0) > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(3.dp))
                                    Text("${ev.reactions}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        val body = when (ev.kind) {
                            "chat" -> ev.content.orEmpty()
                            "order" -> "点了《${ev.songName.orEmpty()}》"
                            "like" -> "赞了《${ev.songName.orEmpty()}》"
                            "favorite" -> "红心收藏了《${ev.songName.orEmpty()}》"
                            "join" -> "进入了听歌房"
                            else -> ev.content ?: ev.songName ?: ev.kind
                        }
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("发一条聊天消息…") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (draft.isNotBlank()) {
                        vm.sendChat(draft)
                        draft = ""
                    }
                }),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        vm.sendChat(draft)
                        draft = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "发送")
            }
        }
    }
}
