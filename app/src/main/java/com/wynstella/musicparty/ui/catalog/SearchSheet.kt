package com.wynstella.musicparty.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.wynstella.musicparty.ui.RoomUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    state: RoomUiState,
    onSearch: (String) -> Unit,
    onLoadDaily: () -> Unit,
    onLoadPlaylists: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onEnqueue: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var keyword by remember { mutableStateOf("") }

    LaunchedEffect(tab) {
        if (tab == 1 && state.dailySongs.isEmpty()) onLoadDaily()
        if (tab == 2 && state.playlists.isEmpty()) onLoadPlaylists()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("搜索点歌") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("每日推荐") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("我的歌单") })
            }
            Spacer(Modifier.height(12.dp))

            when (tab) {
                0 -> {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        placeholder = { Text("输入歌名或歌手…") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { onSearch(keyword) }) {
                                Icon(Icons.Rounded.Search, contentDescription = "搜索")
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(keyword) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(20.dp))
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.height(360.dp)
                        ) {
                            items(state.searchResults, key = { it.id }) { song ->
                                SongRow(
                                    coverUrl = song.coverUrl,
                                    title = song.name,
                                    subtitle = "${song.displayArtists} · ${song.album}",
                                    onAdd = { onEnqueue(song.id, song.name) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(410.dp)
                    ) {
                        items(state.dailySongs, key = { it.id }) { song ->
                            SongRow(
                                coverUrl = song.coverUrl,
                                title = song.name,
                                subtitle = "${song.displayArtists} · ${song.album}",
                                onAdd = { onEnqueue(song.id, song.name) }
                            )
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(410.dp)
                    ) {
                        if (state.selectedPlaylistSongs.isNotEmpty()) {
                            items(state.selectedPlaylistSongs, key = { it.id }) { song ->
                                SongRow(
                                    coverUrl = song.coverUrl,
                                    title = song.name,
                                    subtitle = song.displayArtists,
                                    onAdd = { onEnqueue(song.id, song.name) }
                                )
                            }
                        } else {
                            items(state.playlists, key = { it.id }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectPlaylist(pl.id) }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SongRow(
    coverUrl: String?,
    title: String,
    subtitle: String,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(9.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onAdd) {
            Icon(Icons.Rounded.AddCircleOutline, contentDescription = "点歌")
        }
    }
}
