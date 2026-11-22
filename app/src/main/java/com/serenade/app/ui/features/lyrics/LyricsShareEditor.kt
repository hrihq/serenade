package com.serenade.app.ui.features.lyrics

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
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
fun LyricsShareEditor(song: Song, lines: List<String>, accent: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MiuixTheme.colorScheme
    var rangeStart by rememberSaveable(song.videoId) { mutableIntStateOf(0) }
    var rangeEnd by rememberSaveable(song.videoId) { mutableIntStateOf(3) }
    var choosingEnd by rememberSaveable(song.videoId) { mutableStateOf(false) }
    var format by rememberSaveable(song.videoId) { mutableStateOf(LyricsShareFormat.STORY) }
    var font by rememberSaveable(song.videoId) { mutableStateOf(LyricsShareFont.IOS) }
    var background by rememberSaveable(song.videoId) { mutableStateOf(LyricsShareBackground.LIQUID_MIUIX) }
    var rendered by remember(song.videoId) { mutableStateOf<Pair<LyricsShareOptions, Bitmap>?>(null) }
    var rendering by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val shareLines = remember(lines) { lines.map(String::trim).filter(String::isNotEmpty) }
    LaunchedEffect(lines.size) {
        if (shareLines.isNotEmpty()) {
            rangeStart = 0
            rangeEnd = minOf(shareLines.lastIndex, if (format == LyricsShareFormat.STORY) 7 else 4)
            choosingEnd = false
        }
    }
    val start = rangeStart.coerceIn(0, shareLines.lastIndex.coerceAtLeast(0))
    val end = rangeEnd.coerceIn(0, shareLines.lastIndex.coerceAtLeast(0))
    val selectedLines = if (shareLines.isEmpty()) emptyList() else shareLines.subList(minOf(start, end), maxOf(start, end) + 1)
    val options = LyricsShareOptions(format, font, background)
    LaunchedEffect(selectedLines, options, song, accent) {
        if (selectedLines.isEmpty()) {
            rendered = null
            return@LaunchedEffect
        }
        rendering = true
        message = null
        try {
            delay(180)
            val bitmap = LyricsShareImage.render(context, song, selectedLines, accent, options)
            rendered = options to bitmap
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            message = "Pratinjau gagal dibuat."
        } finally {
            rendering = false
        }
    }
    val ready = rendered?.takeIf { it.first == options && !rendering }?.second
    val ratio = if (format == LyricsShareFormat.STORY) 9f / 16f else 1f
    val previewHeight = if (format == LyricsShareFormat.STORY) 270.dp else 210.dp
    val previewWidth = if (format == LyricsShareFormat.STORY) 152.dp else 210.dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bagikan lirik", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text(song.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariantSummary)
                }
                IconButton(onClick = onDismiss, enabled = !sharing) { Icon(Icons.Rounded.Close, "Tutup", tint = colors.onSurface) }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.widthIn(max = previewWidth).fillMaxHeight().aspectRatio(ratio)
                            .clip(RoundedCornerShape(24.dp)).background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        ready?.let { Image(it.asImageBitmap(), "Pratinjau lirik", Modifier.fillMaxSize()) }
                        if (rendering || ready == null && selectedLines.isNotEmpty()) CircularProgressIndicator(Modifier.size(30.dp), color = colors.primary)
                        if (selectedLines.isEmpty()) Text("Lirik belum tersedia", color = colors.onSurfaceVariantSummary)
                    }
                }
                when {
                    shareLines.isEmpty() -> Text("Lirik lagu ini belum tersedia untuk dibagikan.", color = colors.onSurfaceVariantSummary)
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (choosingEnd) "Pilih baris akhir" else "Pilih rentang lirik",
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Text(
                                if (choosingEnd) "Awal dipilih · baris ${rangeStart + 1}"
                                else "Pilih baris awal, lalu baris akhir",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariantSummary,
                            )
                        }
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 170.dp).clip(RoundedCornerShape(18.dp))
                                .background(colors.surfaceContainer).verticalScroll(rememberScrollState()).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            shareLines.forEachIndexed { index, line ->
                                val selected = index in minOf(start, end)..maxOf(start, end)
                                Text(
                                    line,
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) colors.primary.copy(alpha = 0.15f) else colors.surfaceContainerHigh.copy(alpha = 0.30f))
                                        .clickable(enabled = !sharing) {
                                            if (choosingEnd) {
                                                rangeEnd = index
                                                choosingEnd = false
                                            } else {
                                                rangeStart = index
                                                rangeEnd = index
                                                choosingEnd = true
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text("Gaya huruf", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        OptionChips(LyricsShareFont.entries, font, LyricsShareFont::label, !sharing) { font = it }
                        Text("Ukuran kartu", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        OptionChips(LyricsShareFormat.entries, format, LyricsShareFormat::label, !sharing) { format = it }
                        Text("Latar", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        OptionChips(LyricsShareBackground.entries, background, LyricsShareBackground::label, !sharing) { background = it }
                    }
                }
                message?.let { Text(it, color = colors.onSurfaceVariantSummary) }
                Spacer(Modifier.size(4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = ready != null && !sharing,
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        val bitmap = ready ?: return@OutlinedButton
                        sharing = true
                        scope.launch {
                            try {
                                saveLyricToGallery(context, bitmap)
                                message = "Kartu lirik disimpan di Galeri / Pictures / Serenade."
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                message = "Gagal menyimpan lirik. Coba lagi."
                            } finally {
                                sharing = false
                            }
                        }
                    },
                ) { Text("Simpan") }
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = ready != null && !sharing,
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        val bitmap = ready ?: return@Button
                        sharing = true
                        scope.launch {
                            try {
                                LyricsShareImage.share(context, bitmap, song.title, song.artist)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                message = "Lirik gagal dibagikan. Coba lagi."
                            } finally {
                                sharing = false
                            }
                        }
                    },
                ) { Text(if (sharing) "Memproses…" else "Bagikan") }
            }
        }
    }
}

@Composable
private fun <T> OptionChips(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, enabled = enabled, label = { Text(label(value), fontSize = 12.sp) })
        }
    }
}

private suspend fun saveLyricToGallery(context: android.content.Context, bitmap: Bitmap) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val resolver = context.contentResolver
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "Serenade-lyric-${java.util.UUID.randomUUID()}.png")
        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_PICTURES}/Serenade")
        put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        val ready = android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }
        check(resolver.update(uri, ready, null, null) > 0)
    } catch (error: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw error
    }
}
