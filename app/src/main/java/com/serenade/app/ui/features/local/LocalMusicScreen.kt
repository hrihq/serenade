package com.serenade.app.ui.features.local

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.LocalMusic
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Lagu lokal di perangkat (FLAC/MP3/M4A/OGG/OPUS/WAV) via MediaStore.
 * Butuh izin baca audio; ketuk lagu = putar lewat engine yang sama.
 */
@Composable
fun LocalMusicScreen(
    currentVideoId: String?,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<LocalMusic.Track>>(emptyList()) }
    // loading | needPermission | denied | ready | empty
    var state by remember { mutableStateOf("loading") }

    fun load() {
        state = "loading"
        scope.launch {
            tracks = runCatching { LocalMusic.scan(context) }.getOrDefault(emptyList())
            state = if (tracks.isEmpty()) "empty" else "ready"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) load() else state = "denied" }

    LaunchedEffect(Unit) {
        if (LocalMusic.hasPermission(context)) load() else state = "needPermission"
    }

    val songs = remember(tracks) { tracks.map { LocalMusic.toSong(it) } }
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = onSurface)
            }
            Text("Lagu lokal", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface, modifier = Modifier.weight(1f))
            if (state == "ready") {
                Text("${tracks.size} lagu", fontSize = 12.5.sp, color = variant, modifier = Modifier.padding(end = 14.dp))
            }
        }

        when (state) {
            "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = primary, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
            }
            "needPermission", "denied" -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.FolderOpen, null, tint = variant, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(14.dp))
                Text(
                    if (state == "denied") "Izin ditolak. Tanpa izin baca audio, lagu lokal tidak bisa ditampilkan."
                    else "Izinkan akses musik untuk menampilkan lagu di perangkat (FLAC, MP3, M4A, dll).",
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = variant,
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(primary)
                        .pressClickable(onClick = { permissionLauncher.launch(LocalMusic.permissionName()) })
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text("Izinkan akses", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onPrimary)
                }
            }
            "empty" -> EmptyState("Tidak ada file musik ditemukan di perangkat")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item(key = "play-all") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(primary)
                            .pressClickable(onClick = { onPlay(songs, 0) })
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Putar semua", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onPrimary)
                        }
                    }
                }
                itemsIndexed(tracks, key = { i, t -> "local-$i-${t.id}" }) { index, t ->
                    val isCurrent = "local:${t.id}" == currentVideoId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressClickable(onClick = { onPlay(songs, index) })
                            .padding(horizontal = 20.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (isCurrent && isPlaying) Icons.Rounded.MusicNote else Icons.Rounded.AudioFile,
                                null,
                                tint = if (isCurrent) primary else variant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                t.title,
                                fontSize = 15.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isCurrent) primary else onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${t.artist} • ${formatDur(t.durationMs)}",
                                fontSize = 12.5.sp,
                                color = variant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (t.format == "FLAC") primary.copy(alpha = 0.16f)
                                    else MiuixTheme.colorScheme.surfaceContainerHigh,
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                t.format,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (t.format == "FLAC") primary else variant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDur(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
