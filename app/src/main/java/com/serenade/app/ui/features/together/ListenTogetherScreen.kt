package com.serenade.app.ui.features.together

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.ListenTogetherState
import com.serenade.app.data.SocialStore
import com.serenade.app.data.Song
import com.serenade.app.playback.PlaybackEngine
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ListenTogetherScreen(
    store: SocialStore,
    engine: PlaybackEngine,
    onClose: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by store.togetherState.collectAsState()
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var username by rememberSaveable { mutableStateOf(state.username.ifBlank { store.state.value.name }) }
    var roomCode by rememberSaveable { mutableStateOf(state.roomCode) }
    var localError by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onClose)
    LaunchedEffect(state.roomCode, state.trackId, state.updatedAtMs, state.playing, state.isHost) {
        if (state.roomCode.isBlank() || state.isHost) return@LaunchedEffect
        if (state.trackId.isBlank()) {
            engine.setPlaying(false)
            return@LaunchedEffect
        }
        val remoteSong = Song(state.trackId, state.trackTitle, state.trackArtist)
        if (engine.currentSong?.videoId != remoteSong.videoId) {
            engine.playSong(remoteSong)
            for (attempt in 0 until 30) {
                if (!engine.resolving.value) break
                kotlinx.coroutines.delay(300)
            }
        }
        val elapsed = if (state.playing) (SystemClock.elapsedRealtime() - state.receivedAtElapsedMs).coerceAtLeast(0) else 0
        val target = (state.positionMs + elapsed).coerceAtLeast(0)
        if (kotlin.math.abs(engine.positionMs.value - target) > 2400) engine.seekTo(target)
        engine.setPlaying(state.playing)
    }

    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Listen Together", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text("Dengarkan lagu yang sama bersama teman", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Pengaturan", tint = colors.onSurface) }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Tutup", tint = colors.onSurface) }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.roomCode.isBlank()) {
                Text("Buat ruang atau masukkan room code temanmu.", color = colors.onSurfaceVariantSummary)
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(32); localError = null },
                    label = { Text("Username") },
                    supportingText = { Text("2–32 karakter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                )
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it.filter { char -> char.isLetterOrDigit() }.uppercase().take(6); localError = null },
                    label = { Text("Room code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                )
                Button(
                    onClick = { scope.launch { localError = null; store.createListenTogetherRoom(username) } },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.busy && username.trim().length in 2..32,
                ) {
                    if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.People, null)
                    Text("  Buat ruang")
                }
                OutlinedButton(
                    onClick = { scope.launch { localError = null; store.joinListenTogetherRoom(username, roomCode) } },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.busy && username.trim().length in 2..32 && roomCode.trim().length == 6,
                ) { Text("Gabung ruang") }
                (localError ?: state.error)?.let {
                    Text(it, color = colors.error, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                if (!store.configured) Text("Layanan ruang belum dikonfigurasi di build ini.", color = colors.onSurfaceVariantSummary)
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (state.isHost) "Ruangmu aktif" else "Kamu bergabung", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.roomCode, Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                            IconButton(onClick = { clipboard.setText(AnnotatedString(state.roomCode)) }) {
                                Icon(Icons.Rounded.ContentCopy, "Salin room code", tint = colors.primary)
                            }
                        }
                        Text("Bagikan room code ini ke teman. Host mengatur pemutaran bersama.", color = colors.onSurfaceVariantSummary)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.People, null, tint = colors.primary)
                            Text("  Pendengar (${state.members.size})", fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        state.members.forEach { member ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(member.name, Modifier.weight(1f), color = colors.onSurface)
                                Text(if (member.host) "Host" else "Mendengarkan", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, tint = colors.primary)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Sedang diputar", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
                            Text(
                                state.trackTitle.ifBlank { "Host belum memutar lagu" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            state.trackArtist.takeIf(String::isNotBlank)?.let {
                                Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
                            }
                        }
                        Text(if (state.playing) "LIVE" else "PAUSE", fontSize = 11.sp, color = colors.primary)
                    }
                }
                if (state.isHost && engine.currentSong?.let { it.localUri.isNotBlank() || it.videoId.startsWith("ne:") } == true) {
                    Text("Room hanya membagikan lagu YouTube yang dapat diputar semua peserta.", color = colors.onSurfaceVariantSummary)
                }
                OutlinedButton(
                    onClick = { scope.launch { store.leaveListenTogetherRoom() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isHost) "Tutup ruang" else "Keluar dari ruang") }
            }
            (localError ?: state.error)?.let { Text(it, color = colors.primary) }
            Spacer(Modifier.size(8.dp))
        }
    }
}
