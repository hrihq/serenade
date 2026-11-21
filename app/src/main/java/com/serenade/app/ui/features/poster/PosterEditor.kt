package com.serenade.app.ui.features.poster

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.serenade.app.data.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PosterEditor(song: Song, accent: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var design by rememberSaveable(song.videoId) { mutableStateOf(PosterDesign.PASTEL) }
    var format by rememberSaveable(song.videoId) { mutableStateOf(PosterFormat.STORY) }
    var message by rememberSaveable(song.videoId) { mutableStateOf("") }
    val options = PosterOptions(design, format, message)
    var rendered by remember(song.videoId) { mutableStateOf<Pair<PosterOptions, Bitmap>?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var renderError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    LaunchedEffect(song, accent, options, retry) {
        rendering = true
        renderError = null
        notice = null
        try {
            delay(250)
            rendered = options to SongPoster.render(context, song, accent, options)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            renderError = "Poster gagal dibuat. Coba lagi."
        } finally {
            rendering = false
        }
    }
    val ready = rendered?.takeIf { it.first == options && !rendering && renderError == null }?.second
    val colors = MiuixTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Buat poster", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text("Jadikan lagu favoritmu sebuah cerita", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Tutup poster", tint = colors.onSurface) }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1080f / format.height)
                            .clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        rendered?.takeIf { it.first.format == format }?.second?.let { bitmap ->
                            Image(bitmap.asImageBitmap(), "Pratinjau poster ${song.title}", Modifier.fillMaxSize())
                        }
                        if (rendering || rendered?.first != options && renderError == null) {
                            CircularProgressIndicator(Modifier.size(32.dp), color = colors.primary)
                        }
                    }
                }
                if (renderError != null) {
                    Text(renderError.orEmpty(), color = colors.onSurface)
                    OutlinedButton(onClick = { retry += 1 }) { Text("Coba lagi") }
                }
                Text("Desain", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterDesign.entries.forEach { item ->
                        FilterChip(selected = design == item, onClick = { design = item }, enabled = !exporting, label = { Text(item.label) })
                    }
                }
                Text("Ukuran", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterFormat.entries.forEach { item ->
                        FilterChip(selected = format == item, onClick = { format = item }, enabled = !exporting, label = { Text(item.label) })
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !exporting,
                    label = { Text("Pesan pribadi (opsional)") },
                    supportingText = { Text("${message.length}/120 · Teks panjang dipersingkat di poster") },
                    maxLines = 3,
                )
                notice?.let { Text(it, color = colors.onSurface) }
            }
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    modifier = Modifier.weight(1f), enabled = ready != null && !exporting,
                    onClick = {
                        val bitmap = ready ?: return@OutlinedButton
                        exporting = true
                        scope.launch {
                            try {
                                SongPoster.save(context, bitmap)
                                notice = "Poster disimpan di Galeri / Pictures / Serenade."
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                notice = "Poster gagal disimpan. Periksa ruang penyimpanan dan coba lagi."
                            } finally {
                                exporting = false
                            }
                        }
                    },
                ) { Text("Simpan") }
                Button(
                    modifier = Modifier.weight(1f), enabled = ready != null && !exporting,
                    onClick = {
                        val bitmap = ready ?: return@Button
                        exporting = true
                        scope.launch {
                            try {
                                SongPoster.share(context, bitmap, song)
                                notice = null
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                notice = "Poster gagal dibagikan. Coba lagi."
                            } finally {
                                exporting = false
                            }
                        }
                    },
                ) { Text(if (exporting) "Memproses…" else "Bagikan") }
            }
        }
    }
}
