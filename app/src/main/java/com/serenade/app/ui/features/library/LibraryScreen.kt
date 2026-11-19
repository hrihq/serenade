package com.serenade.app.ui.features.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SectionTitle
import com.serenade.app.ui.components.SongRow
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LibraryScreen(
    favorites: List<Song>,
    history: List<Song>,
    currentVideoId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onPlay: (List<Song>, Int) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onClearHistory: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item(key = "fav-header") {
            SectionTitle("Favorit (${favorites.size})")
        }
        if (favorites.isEmpty()) {
            item(key = "fav-empty") { EmptyState("Belum ada favorit — ketuk ikon hati di lagu mana pun") }
        } else {
            itemsIndexed(favorites, key = { i, s -> "fav-$i-${s.videoId}" }) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentVideoId,
                    isPlaying = isPlaying,
                    isFavorite = true,
                    onClick = { onPlay(favorites, index) },
                    onToggleFavorite = { onToggleFavorite(song) },
                )
            }
        }
        item(key = "hist-header") {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillParentMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                SectionTitle("Terakhir diputar", modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Bersihkan riwayat",
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
        if (history.isEmpty()) {
            item(key = "hist-empty") { EmptyState("Belum ada riwayat") }
        } else {
            itemsIndexed(history, key = { i, s -> "hist-$i-${s.videoId}" }) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentVideoId,
                    isPlaying = isPlaying,
                    isFavorite = favorites.any { it.videoId == song.videoId },
                    onClick = { onPlay(history, index) },
                    onToggleFavorite = { onToggleFavorite(song) },
                )
            }
        }
    }
}