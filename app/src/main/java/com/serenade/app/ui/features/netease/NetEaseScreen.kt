package com.serenade.app.ui.features.netease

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.NetEase
import com.serenade.app.data.Song
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SongRow
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Cari & putar lagu dari NetEase Cloud Music — sumber FLAC/hi-res
 * (butuh cookie MUSIC_U VIP di Pengaturan; tanpa cookie MP3 320k).
 */
@Composable
fun NetEaseScreen(
    currentVideoId: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    onClose: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onMore: (Song) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    // idle | loading | done | error
    var phase by remember { mutableStateOf("idle") }
    var errorMsg by remember { mutableStateOf("") }

    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    fun doSearch() {
        val q = query.trim()
        if (q.isBlank()) return
        phase = "loading"
        scope.launch {
            try {
                results = NetEase.searchSongs(q)
                phase = if (results.isEmpty()) "idle" else "done"
                if (results.isEmpty()) errorMsg = "Tidak ada hasil untuk \"$q\"."
            } catch (e: Exception) {
                errorMsg = e.message ?: "Pencarian gagal."
                phase = "error"
            }
        }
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = onSurface)
            }
            Text("NetEase FLAC", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            if (!NetEase.hasCookie()) {
                Text(
                    "Tanpa cookie VIP: kualitas MP3 320k. Untuk FLAC/hi-res, tempel MUSIC_U akun VIP di Pengaturan → NetEase.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = variant,
                )
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Cari lagu atau artis…", fontSize = 13.5.sp, color = variant) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = variant, modifier = Modifier.size(19.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primary,
                    unfocusedBorderColor = variant.copy(alpha = 0.3f),
                    focusedTextColor = onSurface,
                    unfocusedTextColor = onSurface,
                    cursorColor = primary,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
            )
            Spacer(Modifier.height(12.dp))
            if (phase == "loading") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = primary, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Mencari di NetEase…", fontSize = 13.sp, color = variant)
                }
            }
            if (phase == "error" || (phase == "idle" && errorMsg.isNotBlank())) {
                Text(errorMsg, fontSize = 12.5.sp, lineHeight = 18.sp, color = MiuixTheme.colorScheme.error)
            }
        }

        if (phase == "done" && results.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item(key = "ne-play-all") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(primary)
                            .pressClickable(onClick = { onPlay(results, 0) })
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                "Putar semua (${results.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
                itemsIndexed(results, key = { i, s -> "ne-$i-${s.videoId}" }) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.videoId == currentVideoId,
                        isPlaying = isPlaying,
                        isFavorite = song.videoId in favorites,
                        onClick = { onPlay(results, index) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onMore = { onMore(song) },
                    )
                }
            }
        } else if (phase == "idle" && errorMsg.isBlank()) {
            EmptyState("Cari lagu di katalog NetEase — FLAC & hi-res dengan akun VIP")
        }
    }
}
