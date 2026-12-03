package com.serenade.app.ui.features.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.LocalPlaylist
import com.serenade.app.ui.theme.LiquidAurora
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SectionTitle
import com.serenade.app.ui.components.SongRow
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LibraryScreen(
    favorites: List<Song>,
    history: List<Song>,
    playlists: List<LocalPlaylist>,
    currentVideoId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    topPadding: Dp = 0.dp,
    onPlay: (List<Song>, Int) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onClearHistory: () -> Unit,
    onOpenLocalPlaylist: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenRecap: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenNetEase: () -> Unit,
    onMore: (Song) -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val colors = MiuixTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 20.dp),
    ) {
        // ── Playlist lokal ──
        item(key = "pl-head") { SectionTitle("Playlist") }
        item(key = "pl-row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "pl-create") {
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .pressClickable(onCreatePlaylist),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Buat playlist",
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            "Buat baru",
                            modifier = Modifier.padding(top = 7.dp),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
                itemsIndexed(playlists, key = { i, p -> "pl-$i-${p.id}" }) { _, pl ->
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .pressClickable(onClick = { onOpenLocalPlaylist(pl.id) }),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MiuixTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            val cover = pl.coverPath
                            val firstThumb = pl.songs.firstOrNull()?.thumbnail.orEmpty()
                            when {
                                cover.isNotBlank() -> coil.compose.AsyncImage(
                                    model = java.io.File(cover),
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                firstThumb.isNotBlank() -> coil.compose.AsyncImage(
                                    model = firstThumb,
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                else -> Icon(
                                    Icons.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }
                        Text(
                            pl.name,
                            modifier = Modifier.padding(top = 7.dp),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${pl.songs.size} lagu",
                            fontSize = 11.5.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }

        // ── Favorit ──
        item(key = "fav-header") { SectionTitle("Favorit (${favorites.size})") }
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
                    onMore = { onMore(song) },
                )
            }
        }

        // ── Napak lagu party ──
        item(key = "recap-card") {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(LiquidAurora.gradient.copy(alpha = 0.15f))
                    .pressClickable(onOpenRecap)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "Napak lagu party",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                    Text(
                        "Ringkasan progres & lagu favorit minggu ini",
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariantSummary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // ── Impor playlist dari aplikasi lain ──
        item(key = "import-card") {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainer)
                    .pressClickable(onOpenImport)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "Impor playlist",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Dari Spotify, YT Music, atau Apple Music",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // ── Lagu lokal di perangkat (FLAC dll) ──
        item(key = "local-card") {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainer)
                    .pressClickable(onOpenLocalMusic)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "Lagu lokal",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "FLAC, MP3, M4A dari perangkat",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // ── NetEase FLAC ──
        item(key = "netease-card") {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainer)
                    .pressClickable(onOpenNetEase)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.HighQuality,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "NetEase FLAC",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Cari lagu FLAC & hi-res (VIP NetEase)",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // ── Riwayat ──
        item(key = "hist-header") {
            Row(
                modifier = Modifier.fillParentMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Terakhir diputar", modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    Text(
                        "Lihat semua",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .pressClickable(onClick = onOpenHistory)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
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
                    onMore = { onMore(song) },
                )
            }
        }
    }
}