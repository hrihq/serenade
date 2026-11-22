package com.serenade.app.ui.features.importer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.OfflineStore
import com.serenade.app.data.PlaylistImport
import com.serenade.app.ui.components.pressClickable
import com.serenade.app.ui.features.playlist.DownloadSelectionDialog
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SOURCES = listOf(
    "serenade" to "Serenade",
    "spotify" to "Spotify",
    "ytm" to "YT Music",
    "apple" to "Apple Music",
    "text" to "Teks",
)

/**
 * Impor playlist: tempel link (Serenade / Spotify / YT Music / Apple Music) atau
 * daftar lagu teks → dicocokkan ke katalog YouTube Music → jadi
 * playlist lokal. Playlist sumber harus publik.
 */
@Composable
fun ImportPlaylistScreen(
    library: LibraryStore,
    offline: OfflineStore,
    onBack: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val container = MiuixTheme.colorScheme.surfaceContainer

    var source by remember { mutableStateOf("spotify") }
    var input by remember { mutableStateOf("") }
    var phase by remember { mutableStateOf("idle") } // idle | loading | done | error
    var progress by remember { mutableStateOf(0 to 0) }
    var result by remember { mutableStateOf<PlaylistImport.ImportResult?>(null) }
    var createdId by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf("") }
    var showDownloadPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val saved by offline.saved.collectAsState()
    val batch by offline.progress.collectAsState()

    fun start() {
        if (input.isBlank()) {
            errorMsg = "Tempel link playlist atau daftar lagu dulu."
            phase = "error"
            return
        }
        phase = "loading"
        progress = 0 to 0
        scope.launch {
            try {
                val res = PlaylistImport.import(input.trim(), source) { done, total ->
                    progress = done to total
                }
                val id = library.createPlaylist(res.name)
                res.songs.forEach { library.addToPlaylist(id, it) }
                createdId = id
                result = res
                phase = "done"
            } catch (e: Exception) {
                errorMsg = e.message ?: "Impor gagal."
                phase = "error"
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = onSurface)
            }
            Text("Impor playlist", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                "Pindahkan playlist dari aplikasi lain ke Serenade. Lagu dicocokkan ke katalog YouTube Music — playlist sumber harus publik.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = variant,
            )
            Spacer(Modifier.height(16.dp))

            // Pilih sumber.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SOURCES.forEach { (key, label) ->
                    val selected = source == key
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) primary.copy(alpha = 0.16f) else container)
                            .pressClickable(onClick = { source = key })
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            label,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) primary else variant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth().height(if (source == "text") 160.dp else 110.dp),
                placeholder = {
                    Text(
                        when (source) {
                            "spotify" -> "https://open.spotify.com/playlist/…"
                            "ytm" -> "https://music.youtube.com/playlist?list=…"
                            "apple" -> "https://music.apple.com/id/playlist/…"
                            else -> "Judul - Artis\nJudul - Artis\n…"
                        },
                        fontSize = 13.sp,
                        color = variant,
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = variant.copy(alpha = 0.3f),
                    focusedTextColor = onSurface,
                    unfocusedTextColor = onSurface,
                    cursorColor = primary,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.5.sp),
            )
            Spacer(Modifier.height(16.dp))

            when (phase) {
                "loading" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(container).padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(color = primary, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Mencocokkan lagu…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                            Text(
                                if (progress.second > 0) "${progress.first} dari ${progress.second} lagu diproses" else "Membaca playlist sumber…",
                                fontSize = 12.sp,
                                color = variant,
                            )
                        }
                    }
                }
                "done" -> {
                    val res = result
                    val id = createdId
                    if (res != null && id != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(container).padding(18.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(38.dp).clip(CircleShape).background(primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Check, null, tint = primary, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(res.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = onSurface, maxLines = 1)
                                    Text("${res.songs.size} dari ${res.total} lagu cocok", fontSize = 12.sp, color = variant)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                                    .background(primary)
                                    .pressClickable(onClick = { onOpenPlaylist(id) })
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LibraryMusic, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Buka playlist", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onPrimary)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            val b = batch
                            val savedCount = res.songs.count { it.videoId in saved.keys }
                            val allSaved = res.songs.isNotEmpty() && savedCount == res.songs.size
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (allSaved) primary.copy(alpha = 0.14f)
                                        else MiuixTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .pressClickable(onClick = {
                                        when {
                                            b != null -> offline.cancel()
                                            !allSaved -> showDownloadPicker = true
                                        }
                                    })
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        when {
                                            b != null -> Icons.Rounded.Close
                                            allSaved -> Icons.Rounded.DownloadDone
                                            else -> Icons.Rounded.Download
                                        },
                                        null,
                                        tint = if (allSaved) primary else onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            b != null -> "Mengunduh ${b.done}/${b.total} • ${b.percent}% — ketuk untuk batal"
                                            allSaved -> "Tersimpan offline"
                                            else -> "Unduh offline"
                                        },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (allSaved) primary else onSurface,
                                    )
                                }
                            }
                            if (b != null) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { b.percent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = primary,
                                    trackColor = primary.copy(alpha = 0.15f),
                                )
                            }
                        }
                    }
                }
                "error" -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(container).padding(18.dp),
                    ) {
                        Text("Impor gagal", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                        Text(errorMsg, fontSize = 12.5.sp, lineHeight = 18.sp, color = variant)
                        Spacer(Modifier.height(6.dp))
                        Text("Tips: pastikan playlist di-set publik di aplikasi sumber.", fontSize = 12.sp, color = variant)
                    }
                }
            }

            if (phase != "loading") {
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(if (phase == "done") container else primary)
                        .pressClickable(onClick = {
                            if (phase == "done") {
                                phase = "idle"; input = ""; result = null; createdId = null
                            } else start()
                        })
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Download,
                            null,
                            tint = if (phase == "done") onSurface else MiuixTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (phase == "done") "Impor lagi" else "Impor playlist",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (phase == "done") onSurface else MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    val r = result
    if (showDownloadPicker && r != null) {
        DownloadSelectionDialog(
            songs = r.songs,
            savedIds = saved.keys,
            onDownload = { chosen ->
                showDownloadPicker = false
                offline.startDownload(chosen)
            },
            onDismiss = { showDownloadPicker = false },
        )
    }
}