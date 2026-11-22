package com.serenade.app.ui.features.poster

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
    var design by rememberSaveable(song.videoId) { mutableStateOf(PosterDesign.AESTHETIC) }
    var format by rememberSaveable(song.videoId) { mutableStateOf(PosterFormat.PORTRAIT) }
    var exportFormat by rememberSaveable(song.videoId) { mutableStateOf(ExportFormat.PNG) }
    var message by rememberSaveable(song.videoId) { mutableStateOf("") }
    var customPhotoUri by rememberSaveable(song.videoId) { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            customPhotoUri = uri.toString()
            if (design != PosterDesign.DEPTH) {
                design = PosterDesign.DEPTH
            }
        }
    }
    val options = PosterOptions(design, format, exportFormat, message, customPhotoUri)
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
            delay(220)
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

    val doSave = {
        ready?.let { bitmap ->
            exporting = true
            scope.launch {
                try {
                    SongPoster.save(context, bitmap, exportFormat)
                    notice = "Poster disimpan di Galeri / Pictures / Serenade."
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    notice = "Poster gagal disimpan. Coba lagi."
                } finally {
                    exporting = false
                }
            }
        }
    }

    val doShare = {
        ready?.let { bitmap ->
            exporting = true
            scope.launch {
                try {
                    SongPoster.share(context, bitmap, song, exportFormat)
                    notice = null
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    notice = "Poster gagal dibagikan. Coba lagi."
                } finally {
                    exporting = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = colors.onSurface)
                }
                Spacer(Modifier.width(4.dp))
                Text("Poster lagu", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Spacer(Modifier.weight(1f))
                FilledTonalButton(
                    onClick = { doSave() },
                    enabled = ready != null && !exporting,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(if (exporting) "Memproses…" else "Simpan", fontWeight = FontWeight.SemiBold)
                }
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val previewHeight = when (format) {
                    PosterFormat.SQUARE -> 230.dp
                    PosterFormat.PORTRAIT -> 280.dp
                    PosterFormat.STORY -> 330.dp
                }
                Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxHeight().aspectRatio(format.ratio)
                            .clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        rendered?.takeIf { it.first.format == format }?.second?.let { bitmap ->
                            Image(bitmap.asImageBitmap(), "Pratinjau poster ${song.title}", Modifier.fillMaxSize())
                        }
                        if (rendering || (rendered?.first != options && renderError == null)) {
                            CircularProgressIndicator(Modifier.size(32.dp), color = colors.primary)
                        }
                    }
                }
                if (renderError != null) {
                    Text(renderError.orEmpty(), color = colors.onSurface)
                    OutlinedButton(onClick = { retry += 1 }) { Text("Coba lagi") }
                }

                Text("Ukuran kanvas", fontWeight = FontWeight.SemiBold, color = colors.onSurface, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterFormat.entries.forEach { item ->
                        FilterChip(
                            selected = format == item,
                            onClick = { format = item },
                            enabled = !exporting,
                            label = { Text(item.label) },
                        )
                    }
                }

                Text("Gaya kartu", fontWeight = FontWeight.SemiBold, color = colors.onSurface, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterDesign.entries.forEach { item ->
                        FilterChip(
                            selected = design == item,
                            onClick = { design = item },
                            enabled = !exporting,
                            label = { Text(item.label) },
                        )
                    }
                }

                Text("Foto kustom (Latar / Wallpaper)", fontWeight = FontWeight.SemiBold, color = colors.onSurface, fontSize = 13.sp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !exporting,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (customPhotoUri != null) "Ganti foto" else "Pilih dari galeri", fontSize = 12.sp)
                    }
                    if (customPhotoUri != null) {
                        OutlinedButton(
                            onClick = { customPhotoUri = null },
                            enabled = !exporting,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus", fontSize = 12.sp)
                        }
                    }
                }

                Text("Format berkas", fontWeight = FontWeight.SemiBold, color = colors.onSurface, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { item ->
                        FilterChip(
                            selected = exportFormat == item,
                            onClick = { exportFormat = item },
                            enabled = !exporting,
                            label = { Text(item.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !exporting,
                    label = { Text("Pesan pribadi (opsional)") },
                    supportingText = { Text("${message.length}/120 · Teks ditampilkan di poster") },
                    maxLines = 2,
                    shape = RoundedCornerShape(16.dp),
                )

                Text(
                    "Ukuran: ${format.width} × ${format.height} px ${format.label.split(" ").last()}",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariantSummary,
                )

                notice?.let { Text(it, color = colors.primary, fontSize = 13.sp) }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = ready != null && !exporting,
                    onClick = { doSave() },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text("Simpan")
                }
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = ready != null && !exporting,
                    onClick = { doShare() },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Share, "Bagikan", Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (exporting) "Memproses…" else "Bagikan")
                }
            }
        }
    }
}
