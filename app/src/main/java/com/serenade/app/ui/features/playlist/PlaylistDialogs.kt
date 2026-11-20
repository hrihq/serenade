package com.serenade.app.ui.features.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.LocalPlaylist
import com.serenade.app.data.OfflineStore
import com.serenade.app.data.Song
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun NameInputDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        title = { Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("Nama playlist", fontSize = 14.sp) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(confirmLabel, color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        title = { Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface) },
        text = { Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MiuixTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        },
    )
}

@Composable
fun DownloadSelectionDialog(
    songs: List<Song>,
    savedIds: Set<String>,
    onDownload: (List<Song>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember {
        mutableStateOf(songs.filter { it.videoId !in savedIds }.map { it.videoId }.toSet())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        title = {
            Text("Pilih lagu untuk diunduh", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
        },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (selected.size == songs.count { it.videoId !in savedIds }) "Kosongkan pilihan" else "Pilih semua",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable {
                                val downloadable = songs.filter { it.videoId !in savedIds }.map { it.videoId }.toSet()
                                selected = if (selected.containsAll(downloadable)) emptySet() else downloadable
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    Text(
                        "${selected.size} dipilih",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 340.dp),
                ) {
                    itemsIndexed(songs, key = { i, s -> "dl-$i-${s.videoId}" }) { _, song ->
                        val already = song.videoId in savedIds
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !already) {
                                    selected = if (song.videoId in selected) selected - song.videoId else selected + song.videoId
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = already || song.videoId in selected,
                                onCheckedChange = null,
                                enabled = !already,
                                colors = androidx.compose.material3.CheckboxDefaults.colors(
                                    checkedColor = MiuixTheme.colorScheme.primary,
                                ),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (already) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    song.artist + if (already) " • sudah tersimpan" else "",
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onDownload(songs.filter { it.videoId in selected }) },
                enabled = selected.isNotEmpty(),
            ) {
                Text("Unduh (${selected.size})", color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<LocalPlaylist>,
    offline: OfflineStore,
    onAdd: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
) {
    val saved by offline.saved.collectAsState()
    val batch by offline.progress.collectAsState()
    val isSaved = song.videoId in saved.keys
    val isDownloading = batch != null
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        title = {
            Text("Opsi lagu", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
        },
        text = {
            Column {
                Text(
                    song.title,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                // Antrian: lagu ini diputar setelah lagu yang sedang jalan,
                // tanpa harus memutarnya sekarang.
                if (onPlayNext != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onPlayNext)
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            "Putar berikutnya",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (onAddToQueue != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onAddToQueue)
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            "Tambah ke antrian",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
                // Unduh / hapus offline.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when {
                                isDownloading -> offline.cancel()
                                isSaved -> offline.delete(listOf(song.videoId))
                                else -> offline.startDownload(listOf(song))
                            }
                        }
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        when {
                            isDownloading -> Icons.Rounded.Close
                            isSaved -> Icons.Rounded.DownloadDone
                            else -> Icons.Rounded.Download
                        },
                        contentDescription = null,
                        tint = if (isSaved) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        when {
                            isDownloading -> "Mengunduh… ${batch?.percent ?: 0}% — ketuk untuk batal"
                            isSaved -> "Hapus unduhan offline"
                            else -> "Unduh offline"
                        },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSaved) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    )
                }
                if (onRemove != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onRemove)
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.error,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            "Hapus dari playlist ini",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCreateNew)
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        "Buat playlist baru",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
                playlists.forEach { pl ->
                    val alreadyIn = pl.songs.any { it.videoId == song.videoId }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !alreadyIn) { onAdd(pl.id) }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = if (alreadyIn) MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f)
                            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(21.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                pl.name,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (alreadyIn) MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f)
                                else MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                if (alreadyIn) "Sudah ada di playlist ini" else "${pl.songs.size} lagu",
                                fontSize = 11.5.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        },
    )
}