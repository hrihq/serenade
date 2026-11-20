package com.serenade.app.ui.features.story

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.data.DepthSegmenter
import com.serenade.app.data.InnerTube
import com.serenade.app.data.Song
import com.serenade.app.ui.components.pressClickable
import com.serenade.app.ui.features.recap.RecapShareImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * Tab Story: kartu musik melayang dengan efek DEPTH — objek/orang pada
 * foto otomatis berada DI DEPAN kartu (segmentasi ML Kit on-device).
 * Pilih foto, tambah 3–5 lagu, seret kartu untuk atur posisi, bagikan.
 */
@Composable
fun StoryScreen(
    currentSong: Song?,
    accent: Int,
    bottomPadding: Dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var photoPath by remember { mutableStateOf<String?>(null) }
    var base by remember { mutableStateOf<Bitmap?>(null) }
    var person by remember { mutableStateOf<Bitmap?>(null) }
    var segmenting by remember { mutableStateOf(false) }
    var segError by remember { mutableStateOf<String?>(null) }

    val cards = remember { mutableStateListOf<DepthCardRenderer.CardItem>() }
    val arts = remember { mutableStateMapOf<String, Bitmap>() }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var dragged by remember { mutableIntStateOf(-1) }

    var pickerOpen by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }

    var cardStyle by remember { mutableIntStateOf(0) } // 0=glow,1=glass,2=clean,3=accent

    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    // Latar placeholder bila belum pilih foto.
    val placeholder = remember {
        Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b)
            val p = android.graphics.Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, 1920f,
                    Color.parseColor("#1C1C26"), Color.parseColor("#0A0A0E"), Shader.TileMode.CLAMP)
            }
            c.drawRect(0f, 0f, 1080f, 1920f, p)
        }
    }
    val renderBase = base ?: placeholder

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val f = java.io.File(context.cacheDir, "story_photo.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        f.outputStream().use { input.copyTo(it) }
                    }
                    withContext(Dispatchers.Main) { photoPath = f.absolutePath }
                }
            }
        }
    }

    // Foto → crop 1080×1920 → segmentasi orang → overlay depth.
    LaunchedEffect(photoPath) {
        val path = photoPath
        if (path == null) {
            base = null; person = null; segError = null
            return@LaunchedEffect
        }
        segmenting = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, opts)
                var sample = 1
                while (opts.outWidth / sample > 1400 || opts.outHeight / sample > 2400) sample *= 2
                val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                val b = DepthCardRenderer.coverCrop(decoded, 1080, 1920)
                val seg = DepthSegmenter.personMask(b)
                when (seg) {
                    is DepthSegmenter.Result.Ok -> Triple(b, DepthCardRenderer.personOverlay(b, seg.mask), null)
                    is DepthSegmenter.Result.NoPerson -> Triple(
                        b, null,
                        "Objek orang tidak terdeteksi (${"%.1f".format(seg.coveragePct)}% luas). Coba foto dengan orang lebih jelas.",
                    )
                    is DepthSegmenter.Result.Error -> Triple(b, null, "Gagal segmentasi: ${seg.message}")
                }
            }.getOrNull()
        }
        if (result != null) {
            base = result.first
            person = result.second
            segError = result.third
        }
        segmenting = false
    }

    // Preview live: render ulang tiap posisi kartu / artwork berubah.
    LaunchedEffect(renderBase, person, cards, arts) {
        snapshotFlow { cards.map { it.cx to it.cy } to arts.keys.toList() }
            .collect {
                preview = withContext(Dispatchers.IO) {
                    runCatching {
                        DepthCardRenderer.render(renderBase, person, cards.toList(), arts.toMap(), accent, 540, 960, cardStyle)
                    }.getOrNull()
                }
            }
    }

    fun addSong(song: Song) {
        if (cards.size >= 5) return
        if (cards.any { it.song.videoId == song.videoId }) return
        val slot = DepthCardRenderer.SLOTS[cards.size]
        cards.add(DepthCardRenderer.CardItem(song, slot[0], slot[1], slot[2], slot[3]))
        scope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                Coil.imageLoader(context).execute(
                    ImageRequest.Builder(context)
                        .data(song.thumbnail)
                        .allowHardware(false)
                        .size(256)
                        .build(),
                ).drawable?.toBitmap()
            }.getOrNull()
            if (bmp != null) arts[song.videoId] = bmp
        }
    }

    fun hitTest(off: Offset, w: Float, h: Float): Int {
        val s = w / 1080f
        for (i in cards.indices.reversed()) {
            val card = cards[i]
            val hw = DepthCardRenderer.CARD_W / 2f * card.scale * s
            val hh = DepthCardRenderer.CARD_H / 2f * card.scale * s
            if (abs(off.x - card.cx * w) <= hw && abs(off.y - card.cy * h) <= hh) return i
        }
        return -1
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottomPadding + 16.dp),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Story", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = onSurface)
            Text(
                "Kartu musik melayang di fotomu — objek otomatis di depan kartu (efek depth).",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = variant,
            )
            Spacer(Modifier.height(14.dp))

            // Foto.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .pressClickable(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Image, null, tint = onSurface, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (photoPath == null) "Pilih foto" else "Ganti foto",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = onSurface,
                        )
                    }
                }
                if (photoPath != null) {
                    Text(
                        "Hapus",
                        fontSize = 12.5.sp,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier
                            .pressClickable(onClick = { photoPath = null })
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                }
                if (segmenting) {
                    CircularProgressIndicator(color = primary, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Mendeteksi objek…", fontSize = 11.5.sp, color = variant)
                }
            }
            if (noPerson) {
                Text(
                    "Objek orang tidak terdeteksi — kartu tampil di atas foto. Coba foto dengan orang lebih jelas.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = variant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (segError != null) {
                Text(
                    segError,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))

            // Templat kartu.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("Glow", "Glass", "Clean", "Aksen").forEachIndexed { i, t ->
                    Text(
                        t,
                        modifier = Modifier
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(20))
                            .background(if (cardStyle == i) primary else variant.copy(alpha = 0.25f))
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .pressClickable(onClick = { cardStyle = i }),
                        fontSize = 10.5.sp,
                        color = if (cardStyle == i) MiuixTheme.colorScheme.onPrimary else variant,
                        fontWeight = if (cardStyle == i) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            // Preview + drag.
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(280.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val p = preview
                if (p != null) {
                    Image(
                        bitmap = p.asImageBitmap(),
                        contentDescription = "Preview story",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(cards.size) {
                                detectDragGestures(
                                    onDragStart = { off -> dragged = hitTest(off, size.width.toFloat(), size.height.toFloat()) },
                                    onDrag = { change, amount ->
                                        if (dragged in cards.indices) {
                                            val card = cards[dragged]
                                            card.cx = (card.cx + amount.x / size.width).coerceIn(0.06f, 0.94f)
                                            card.cy = (card.cy + amount.y / size.height).coerceIn(0.06f, 0.94f)
                                            change.consume()
                                        }
                                    },
                                    onDragEnd = { dragged = -1 },
                                    onDragCancel = { dragged = -1 },
                                )
                            },
                    )
                }
                if (cards.isEmpty()) {
                    Text(
                        "Tambah lagu dulu,\nlalu seret kartunya",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = variant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Seret kartu untuk atur posisi • kartu otomatis di belakang objek",
                fontSize = 11.sp,
                color = variant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(14.dp))

            // Daftar lagu terpilih.
            if (cards.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cards.forEachIndexed { i, card ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .padding(start = 13.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                card.song.title,
                                fontSize = 12.sp,
                                color = onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus lagu",
                                tint = variant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .pressClickable(onClick = { cards.removeAt(i) }),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Tambah lagu.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .pressClickable(onClick = { if (cards.size < 5) pickerOpen = true })
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, null, tint = onSurface, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (cards.size >= 5) "Maksimal 5 lagu" else "Tambah lagu (${cards.size}/5)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // Bagikan.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(if (cards.isEmpty()) primary.copy(alpha = 0.4f) else primary)
                    .pressClickable(onClick = {
                        if (cards.isNotEmpty() && !sharing) {
                            sharing = true
                            scope.launch {
                                val bmp = withContext(Dispatchers.IO) {
                                    runCatching {
                                        DepthCardRenderer.render(renderBase, person, cards.toList(), arts.toMap(), accent, 1080, 1920, cardStyle)
                                    }.getOrNull()
                                }
                                if (bmp != null) {
                                    RecapShareImage.share(
                                        context, bmp, null,
                                        cards.joinToString(" • ") { it.song.title }.take(120),
                                    )
                                }
                                sharing = false
                            }
                        }
                    })
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Share, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (sharing) "Menyiapkan…" else "Bagikan gambar",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }

    if (pickerOpen) {
        SongPickerDialog(
            currentSong = currentSong,
            alreadyPicked = cards.map { it.song.videoId }.toSet(),
            onPick = { addSong(it) },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun SongPickerDialog(
    currentSong: Song?,
    alreadyPicked: Set<String>,
    onPick: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    fun search() {
        val q = query.trim()
        if (q.isBlank()) return
        loading = true
        scope.launch {
            results = runCatching { InnerTube.searchSongs(q) }.getOrDefault(emptyList())
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
        title = { Text("Pilih lagu", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = onSurface) },
        text = {
            Column {
                if (currentSong != null && currentSong.videoId !in alreadyPicked) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .pressClickable(onClick = { onPick(currentSong) })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = primary, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Sedang diputar: ${currentSong.title}", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(currentSong.artist, fontSize = 11.5.sp, color = variant, maxLines = 1)
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari judul / artis…", fontSize = 13.sp, color = variant) },
                    singleLine = true,
                    trailingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Cari",
                            tint = primary,
                            modifier = Modifier
                                .size(20.dp)
                                .pressClickable(onClick = { search() }),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primary,
                        unfocusedBorderColor = variant.copy(alpha = 0.3f),
                        focusedTextColor = onSurface,
                        unfocusedTextColor = onSurface,
                        cursorColor = primary,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.5.sp),
                )
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    CircularProgressIndicator(color = primary, modifier = Modifier.size(20.dp).align(Alignment.CenterHorizontally), strokeWidth = 2.dp)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    itemsIndexed(results, key = { i, s -> "pick-$i-${s.videoId}" }) { _, song ->
                        val picked = song.videoId in alreadyPicked
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressClickable(onClick = { if (!picked) onPick(song) })
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                if (picked) Icons.Rounded.Close else Icons.Rounded.Add,
                                null,
                                tint = if (picked) variant.copy(alpha = 0.5f) else primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(song.title, fontSize = 13.5.sp, color = if (picked) variant else onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, fontSize = 11.5.sp, color = variant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai", color = primary, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
