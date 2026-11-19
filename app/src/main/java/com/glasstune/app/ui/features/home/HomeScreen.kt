package com.glasstune.app.ui.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasstune.app.data.PlaylistRef
import com.glasstune.app.data.Song
import com.glasstune.app.ui.components.Artwork
import com.glasstune.app.ui.components.SectionTitle
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    state: HomeUiState,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onRetry: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    when {
        state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MiuixTheme.colorScheme.primary)
        }
        state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(state.error, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 14.sp)
                Button(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Coba lagi", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
        ) {
            val feed = state.feed ?: return@LazyColumn
            itemsIndexed(feed.shelves, key = { i, s -> "shelf-$i-${s.title}" }) { _, shelf ->
                SectionTitle(shelf.title)
                if (shelf.songs.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(shelf.songs, key = { i, s -> "s-$i-${s.videoId}" }) { index, song ->
                            SongCard(song = song, onClick = { onPlaySongs(shelf.songs, index) })
                        }
                    }
                }
                if (shelf.playlists.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(shelf.playlists, key = { i, p -> "p-$i-${p.browseId}" }) { _, pl ->
                            PlaylistCard(pl = pl, onClick = { onOpenPlaylist(pl) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
    ) {
        Artwork(song.thumbnail, 148.dp, corner = 16.dp)
        Text(
            text = song.title,
            modifier = Modifier.padding(top = 8.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaylistCard(pl: PlaylistRef, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(158.dp)
            .clickable(onClick = onClick),
    ) {
        Artwork(pl.thumbnail, 158.dp, corner = 16.dp)
        Text(
            text = pl.title,
            modifier = Modifier.padding(top = 8.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pl.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}