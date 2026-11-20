package com.serenade.app.ui.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SongRow
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val Moods = listOf(
    "Pop Indonesia", "Lo-fi", "Jazz", "K-Pop", "Akustik", "Rock", "R&B", "Dangdut",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    currentVideoId: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    recentSearches: List<String>,
    bottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSearchNow: () -> Unit,
    onPickQuery: (String) -> Unit,
    onClearRecent: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onMore: (Song) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .height(54.dp),
            placeholder = { Text("Cari lagu atau artis", fontSize = 14.5.sp) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(21.dp),
                )
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Bersihkan",
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MiuixTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MiuixTheme.colorScheme.surfaceContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = MiuixTheme.colorScheme.onSurface,
                unfocusedTextColor = MiuixTheme.colorScheme.onSurface,
                cursorColor = MiuixTheme.colorScheme.primary,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchNow() }),
        )

        when {
            state.loading && state.results.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MiuixTheme.colorScheme.primary, strokeWidth = 3.dp)
            }
            state.error != null && state.results.isEmpty() -> EmptyState("Pencarian gagal: ${state.error}")
            !state.searched && state.query.isBlank() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
            ) {
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent-head") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                "Pencarian terakhir",
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                "Hapus",
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .pressClickable(onClearRecent)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 12.5.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                    item(key = "recent-chips") {
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentSearches.forEach { q ->
                                QueryChip(text = q, onClick = { onPickQuery(q) })
                            }
                        }
                    }
                }
                item(key = "mood-head") {
                    Text(
                        "Jelajahi suasana",
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                item(key = "mood-chips") {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Moods.forEach { m ->
                            QueryChip(text = m, onClick = { onPickQuery(m) })
                        }
                    }
                }
            }
            state.results.isEmpty() -> EmptyState("Tidak ada hasil untuk \"${state.query}\"")
            else -> Column(Modifier.fillMaxSize()) {
                // Progress tipis di atas hasil lama: tidak ada kedip kosong.
                if (state.loading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        color = MiuixTheme.colorScheme.primary,
                        trackColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                    )
                }
                if (state.error != null) {
                    Text(
                        "Koneksi lambat — menampilkan hasil terakhir",
                        modifier = Modifier.padding(start = 20.dp, top = 6.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 20.dp),
                ) {
                    item(key = "result-head") {
                        Text(
                            text = "${state.results.size} hasil untuk \"${state.query}\"",
                            modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp),
                            fontSize = 12.5.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    itemsIndexed(state.results, key = { i, s -> "$i-${s.videoId}" }) { index, song ->
                        SongRow(
                            modifier = Modifier.animateItem(),
                            song = song,
                            isCurrent = song.videoId == currentVideoId,
                            isPlaying = isPlaying,
                            isFavorite = song.videoId in favorites,
                            onClick = { onPlay(state.results, index) },
                            onToggleFavorite = { onToggleFavorite(song) },
                            onMore = { onMore(song) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .pressClickable(onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}