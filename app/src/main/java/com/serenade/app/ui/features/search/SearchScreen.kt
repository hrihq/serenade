package com.serenade.app.ui.features.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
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
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SongRow
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val Moods = listOf(
    "Pop Indonesia", "Lo-fi", "Jazz", "K-Pop", "Akustik", "Rock", "R&B", "Dangdut",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    currentVideoId: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    recentSearches: List<String>,
    bottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onTypeChange: (SearchType) -> Unit,
    onSearchNow: () -> Unit,
    onPickQuery: (String) -> Unit,
    onClearRecent: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onPickPlaylist: (PlaylistRef) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onMore: (Song) -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val colors = MiuixTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        TextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)
                .height(54.dp),
            placeholder = {
                Text(
                    when (state.type) {
                        SearchType.SONGS -> "Cari lagu atau artis"
                        SearchType.PLAYLISTS -> "Cari playlist publik"
                        SearchType.NETEASE -> "Cari lagu FLAC / Lossless (NetEase)"
                    },
                    fontSize = 14.5.sp,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariantSummary,
                    modifier = Modifier.size(21.dp),
                )
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Bersihkan",
                            tint = colors.onSurfaceVariantSummary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainer,
                unfocusedContainerColor = colors.surfaceContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = colors.onSurface,
                unfocusedTextColor = colors.onSurface,
                cursorColor = primary,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchNow() }),
        )

        // Tab Pill Pemilih: Lagu / Playlist Orang Lain
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isSongs = state.type == SearchType.SONGS
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSongs) primary.copy(alpha = 0.16f) else colors.surfaceContainer)
                    .pressClickable(onClick = { onTypeChange(SearchType.SONGS) })
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        null,
                        tint = if (isSongs) primary else colors.onSurfaceVariantSummary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Lagu",
                        fontSize = 12.5.sp,
                        fontWeight = if (isSongs) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSongs) primary else colors.onSurfaceVariantSummary,
                    )
                }
            }

            val isPlaylists = state.type == SearchType.PLAYLISTS
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isPlaylists) primary.copy(alpha = 0.16f) else colors.surfaceContainer)
                    .pressClickable(onClick = { onTypeChange(SearchType.PLAYLISTS) })
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        null,
                        tint = if (isPlaylists) primary else colors.onSurfaceVariantSummary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Playlist Orang Lain",
                        fontSize = 12.5.sp,
                        fontWeight = if (isPlaylists) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPlaylists) primary else colors.onSurfaceVariantSummary,
                    )
                }
            }

            val isNetEase = state.type == SearchType.NETEASE
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isNetEase) primary.copy(alpha = 0.16f) else colors.surfaceContainer)
                    .pressClickable(onClick = { onTypeChange(SearchType.NETEASE) })
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.HighQuality,
                        null,
                        tint = if (isNetEase) primary else colors.onSurfaceVariantSummary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "NetEase FLAC",
                        fontSize = 12.5.sp,
                        fontWeight = if (isNetEase) FontWeight.Bold else FontWeight.Medium,
                        color = if (isNetEase) primary else colors.onSurfaceVariantSummary,
                    )
                }
            }
        }

        val hasResults = if (state.type == SearchType.PLAYLISTS) state.playlistResults.isNotEmpty() else state.results.isNotEmpty()

        val displayPhase = when {
            state.loading && !hasResults -> 0
            state.error != null && !hasResults -> 1
            !state.searched && state.query.isBlank() -> 2
            !hasResults -> 3
            else -> 4
        }

        AnimatedContent(
            targetState = displayPhase,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(spring(dampingRatio = 0.78f, stiffness = 280f)) { it / 8 })
                    .togetherWith(fadeOut(tween(180)))
            },
            label = "searchPhaseAnim",
        ) { phase ->
            when (phase) {
                0 -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = primary, strokeWidth = 3.dp)
                }
                1 -> EmptyState("Pencarian gagal: ${state.error}")
                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
                ) {
                    item(key = "recent-section") {
                        AnimatedVisibility(
                            visible = recentSearches.isNotEmpty(),
                            enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(200)) + shrinkVertically(tween(240)),
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariantSummary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        "Pencarian terakhir",
                                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        "Hapus",
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .pressClickable(onClearRecent)
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 12.5.sp,
                                        color = primary,
                                    )
                                }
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
                    }
                    item(key = "mood-head") {
                        Text(
                            "Jelajahi suasana",
                            modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariantSummary,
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
                3 -> EmptyState("Tidak ada hasil untuk \"${state.query}\"")
                else -> Column(Modifier.fillMaxSize()) {
                if (state.loading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        color = primary,
                        trackColor = colors.surfaceContainerHigh,
                    )
                }
                if (state.error != null) {
                    Text(
                        "Koneksi lambat — menampilkan hasil terakhir",
                        modifier = Modifier.padding(start = 20.dp, top = 6.dp),
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
                if (state.type == SearchType.SONGS) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 20.dp),
                    ) {
                        item(key = "result-head") {
                            Text(
                                text = "${state.results.size} lagu ditemukan untuk \"${state.query}\"",
                                modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp),
                                fontSize = 12.5.sp,
                                color = colors.onSurfaceVariantSummary,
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
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 20.dp),
                    ) {
                        item(key = "playlist-head") {
                            Text(
                                text = "${state.playlistResults.size} playlist ditemukan untuk \"${state.query}\"",
                                modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp),
                                fontSize = 12.5.sp,
                                color = colors.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        itemsIndexed(state.playlistResults, key = { i, pl -> "$i-${pl.browseId}" }) { _, playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .pressClickable(onClick = { onPickPlaylist(playlist) })
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(54.dp)) {
                                    Artwork(playlist.thumbnail, 54.dp, corner = 14.dp)
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.QueueMusic,
                                            null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        playlist.title,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (playlist.subtitle.isNotBlank()) {
                                        Text(
                                            playlist.subtitle,
                                            fontSize = 12.5.sp,
                                            color = colors.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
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