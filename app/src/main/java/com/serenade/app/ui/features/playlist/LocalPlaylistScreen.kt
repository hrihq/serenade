package com.serenade.app.ui.features.playlist

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.LocalPlaylist
import com.serenade.app.data.OfflineStore
import com.serenade.app.data.PlaylistShare
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SongRow
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Layar playlist buatan pengguna: putar, acak, unduh offline, ganti nama, hapus. */
@Composable
fun LocalPlaylistScreen(
    playlist: LocalPlaylist,
    offline: OfflineStore,
    currentVideoId: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    onClose: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onMore: (Song) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onSetCover: () -> Unit,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var showDownloadPicker by remember { mutableStateOf(false) }
    val saved by offline.saved.collectAsState()
    val batch by offline.progress.collectAsState()
    val lastError by offline.lastError.collectAsState()
    val savedCount = playlist.songs.count { it.videoId in saved.keys }
    val allSaved = playlist.songs.isNotEmpty() && savedCount == playlist.songs.size

    val onSharePlaylist = {
        val shareUrl = PlaylistShare.encode(playlist)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_SUBJECT, "Playlist Serenade: ${playlist.name}")
            putExtra(Intent.EXTRA_TEXT, "Dengarkan playlist \"${playlist.name}\" (${playlist.songs.size} lagu) di Serenade:\n$shareUrl")
            type = "text/plain"
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan Playlist")
        context.startActivity(chooser)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = playlist.name,
                modifier = Modifier.weight(1f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onSharePlaylist) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = "Bagikan link playlist",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Opsi playlist",
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text("Bagikan link playlist", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                        },
                        onClick = { menuOpen = false; onSharePlaylist() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Lepas sematan dari Beranda" else "Sematkan ke Beranda", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                        },
                        onClick = { menuOpen = false; onTogglePin() },
                    )
                    DropdownMenuItem(
                        text = { Text("Ganti foto sampul", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                        },
                        onClick = { menuOpen = false; onSetCover() },
                    )
                    DropdownMenuItem(
                        text = { Text("Ganti nama", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                        },
                        onClick = { menuOpen = false; onRename() },
                    )
                    if (savedCount > 0) {
                        DropdownMenuItem(
                            text = { Text("Hapus unduhan offline", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                            },
                            onClick = { menuOpen = false; offline.delete(playlist.songs.map { it.videoId }) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Hapus playlist", fontSize = 14.sp, color = MiuixTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MiuixTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(110.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MiuixTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val cover = playlist.coverPath
                        val firstThumb = playlist.songs.firstOrNull()?.thumbnail.orEmpty()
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
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            color = MiuixTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${playlist.songs.size} lagu • playlist lokal",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 12.5.sp,
                        )
                        if (playlist.songs.isNotEmpty()) {
                            Row(
                                modifier = Modifier.padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onPlay(playlist.songs, 0) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MiuixTheme.colorScheme.primary,
                                        contentColor = MiuixTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Putar", fontSize = 13.sp)
                                }
                                Button(
                                    onClick = { onShufflePlay(playlist.songs) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MiuixTheme.colorScheme.onSurface,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Acak", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (playlist.songs.isNotEmpty()) {
                item(key = "offline") {
                    val b = batch
                    val downloading = b != null
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (allSaved) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MiuixTheme.colorScheme.surfaceContainerHigh,
                                )
                                .pressClickable(onClick = {
                                    when {
                                        downloading -> offline.cancel()
                                        !allSaved -> showDownloadPicker = true
                                    }
                                })
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(
                                imageVector = when {
                                    downloading -> Icons.Rounded.Close
                                    allSaved -> Icons.Rounded.DownloadDone
                                    else -> Icons.Rounded.Download
                                },
                                contentDescription = null,
                                tint = if (allSaved) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        downloading -> "Mengunduh ${b?.done ?: 0}/${b?.total ?: 0} • ${b?.percent ?: 0}% — ketuk untuk batal"
                                        allSaved -> "Semua lagu tersedia offline"
                                        savedCount > 0 -> "Unduh offline • $savedCount/${playlist.songs.size} tersimpan"
                                        else -> "Unduh offline (${playlist.songs.size} lagu)"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (allSaved) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (downloading) {
                                    Text(
                                        text = b?.current.orEmpty(),
                                        fontSize = 11.5.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (b?.percent ?: 0) / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = MiuixTheme.colorScheme.primary,
                                        trackColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    )
                                }
                            }
                        }
                        val err = lastError
                        if (err != null && !downloading) {
                            Text(
                                text = err,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            if (playlist.songs.isEmpty()) {
                item(key = "empty") {
                    EmptyState("Playlist masih kosong — tambahkan lagu lewat ikon titik tiga di lagu mana pun")
                }
            }
            itemsIndexed(playlist.songs, key = { i, s -> "$i-${s.videoId}" }) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.videoId == currentVideoId,
                    isPlaying = isPlaying,
                    isFavorite = song.videoId in favorites,
                    onClick = { onPlay(playlist.songs, index) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onMore = { onMore(song) },
                    isOffline = song.videoId in saved.keys,
                )
            }
        }
    }

    if (showDownloadPicker) {
        DownloadSelectionDialog(
            songs = playlist.songs,
            savedIds = saved.keys,
            onDownload = { chosen ->
                showDownloadPicker = false
                offline.startDownload(chosen)
            },
            onDismiss = { showDownloadPicker = false },
        )
    }
}