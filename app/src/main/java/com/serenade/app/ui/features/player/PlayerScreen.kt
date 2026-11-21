package com.serenade.app.ui.features.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import kotlinx.coroutines.launch
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.serenade.app.data.Lyrics
import com.serenade.app.data.LyricsApi
import com.serenade.app.data.Song
import com.serenade.app.ui.components.AnimatedLikeButton
import com.serenade.app.ui.components.PlayPauseIcon
import com.serenade.app.ui.components.formatDuration
import com.serenade.app.ui.components.pressClickable
import com.serenade.app.ui.theme.LiquidMotion
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class PlayerMode { Artwork, Lyrics, Queue }

/** Tinggi baris antrian — dipakai untuk hitung posisi saat drag. */
private val QueueRowHeight = 60.dp

@Composable
fun PlayerScreen(
    song: Song,
    isPlaying: Boolean,
    resolving: Boolean,
    error: String?,
    positionMs: Long,
    durationMs: Long,
    shuffle: Boolean,
    repeat: Int,
    isFavorite: Boolean,
    queue: List<Song>,
    queueIndex: Int,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onJumpTo: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit = { _, _ -> },
    onRemoveFromQueue: (Int) -> Unit = {},
    slideDir: Int = 1,
    onAddToPlaylist: () -> Unit = {},
    onShareSong: () -> Unit = {},
    onCreatePoster: () -> Unit = {},
    onShareLyrics: (List<String>) -> Unit = {},
) {
    var mode by remember { mutableStateOf(PlayerMode.Artwork) }
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    // Cache lagu per videoId supaya konten lama tetap ter-render benar
    // selama animasi keluar saat ganti lagu.
    val songCache = remember { androidx.compose.runtime.mutableStateMapOf<String, Song>() }
    songCache[song.videoId] = song

    Box(Modifier.fillMaxSize()) {
        // Latar: artwork blur + scrim, supaya layar player terasa menyatu dengan lagunya.
        if (song.thumbnail.isNotBlank()) {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.25f; scaleY = 1.25f }
                    .blur(60.dp),
            )
        }
        Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface.copy(alpha = 0.82f)))

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            // ── Baris atas ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup", tint = onSurface, modifier = Modifier.size(30.dp))
                }
                Text(
                    text = "Sedang diputar",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = variant,
                )
                IconButton(onClick = { mode = if (mode == PlayerMode.Queue) PlayerMode.Artwork else PlayerMode.Queue }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Antrian",
                        tint = if (mode == PlayerMode.Queue) primary else onSurface,
                    )
                }
            }

            // ── Area tengah: artwork / lirik / antrian ──
            AnimatedContent(
                targetState = mode,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "playerMode",
            ) { m ->
                when (m) {
                    PlayerMode.Artwork -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = song,
                            modifier = Modifier.fillMaxWidth(0.82f).aspectRatio(1f),
                            transitionSpec = {
                                (
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { if (slideDir >= 0) it / 3 else -it / 3 } +
                                        fadeIn(tween(260))
                                    ).togetherWith(
                                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { if (slideDir >= 0) -it / 3 else it / 3 } +
                                        fadeOut(tween(220)),
                                )
                            },
                            label = "artwork",
                        ) { s ->
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (s.thumbnail.isNotBlank()) {
                                    AsyncImage(
                                        model = s.thumbnail,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = variant, modifier = Modifier.size(72.dp))
                                }
                                if (resolving) {
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                    PlayerMode.Lyrics -> LyricsPanel(song = song, positionMs = positionMs, onSeek = onSeek, onShare = onShareLyrics)
                    PlayerMode.Queue -> {
                        val rowPx = with(LocalDensity.current) { QueueRowHeight.toPx() }
                        var dragIndex by remember { mutableStateOf(-1) }
                        var dragDelta by remember { mutableFloatStateOf(0f) }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                        ) {
                            item {
                                Text(
                                    "Geser ikon di kiri untuk mengubah urutan, geser baris ke kiri untuk menghapus.",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = variant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            itemsIndexed(queue, key = { _, s -> "q-${s.videoId}" }) { index, s ->
                                val current = index == queueIndex
                                val dragging = index == dragIndex
                                val myIndex by rememberUpdatedState(index)
                                var offsetX by remember { mutableFloatStateOf(0f) }
                                val swipeScope = rememberCoroutineScope()
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(QueueRowHeight)
                                        .animateItem()
                                        .zIndex(if (dragging) 1f else 0f),
                                ) {
                                    // Petunjuk "geser untuk hapus": hanya warna tema, tanpa ikon
                                    // atau teks, dan hanya terlihat saat baris benar-benar digeser.
                                    val swipeProgress = (-offsetX / rowPx).coerceIn(0f, 1f)
                                    if (swipeProgress > 0.02f) {
                                        Box(
                                            Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(primary.copy(alpha = 0.28f * swipeProgress)),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(QueueRowHeight)
                                            .graphicsLayer {
                                                translationX = offsetX
                                                val lifted = if (dragging) 1.03f else 1f
                                                scaleX = lifted
                                                scaleY = lifted
                                                shape = RoundedCornerShape(12.dp)
                                                shadowElevation = if (dragging) 14.dp.toPx() else 0f
                                            }
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    current -> primary.copy(alpha = 0.12f)
                                                    dragging -> variant.copy(alpha = 0.10f)
                                                    else -> Color.Transparent
                                                },
                                            )
                                            .pointerInput(Unit) {
                                                detectHorizontalDragGestures(
                                                    onHorizontalDrag = { change, dx ->
                                                        change.consume()
                                                        offsetX = (offsetX + dx).coerceIn(-rowPx * 1.1f, 0f)
                                                    },
                                                    onDragEnd = {
                                                        swipeScope.launch {
                                                            if (offsetX < -rowPx * 0.3f) {
                                                                // Meluncur keluar dulu, baru dihapus dari antrian.
                                                                animate(offsetX, -rowPx * 1.15f) { v, _ -> offsetX = v }
                                                                onRemoveFromQueue(myIndex)
                                                            } else {
                                                                animate(offsetX, 0f) { v, _ -> offsetX = v }
                                                            }
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        swipeScope.launch { animate(offsetX, 0f) { v, _ -> offsetX = v } }
                                                    },
                                                )
                                            }
                                            .clickable(enabled = dragIndex < 0) { onJumpTo(index) }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DragHandle,
                                            contentDescription = "Geser untuk mengubah urutan",
                                            tint = if (dragging) primary else variant,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .pointerInput(Unit) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            dragIndex = myIndex
                                                            dragDelta = 0f
                                                        },
                                                        onDrag = { change, d ->
                                                            change.consume()
                                                            dragDelta += d.y
                                                            // Tukar posisi begitu geseran melewati
                                                            // separuh tinggi baris tetangga.
                                                            var from = dragIndex
                                                            if (from >= 0) {
                                                                while (dragDelta > rowPx * 0.6f && from < queue.lastIndex) {
                                                                    onMoveInQueue(from, from + 1)
                                                                    from++
                                                                    dragDelta -= rowPx
                                                                    dragIndex = from
                                                                }
                                                                while (dragDelta < -rowPx * 0.6f && from > 0) {
                                                                    onMoveInQueue(from, from - 1)
                                                                    from--
                                                                    dragDelta += rowPx
                                                                    dragIndex = from
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = { dragIndex = -1; dragDelta = 0f },
                                                        onDragCancel = { dragIndex = -1; dragDelta = 0f },
                                                    )
                                                },
                                        )
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 12.sp,
                                            color = if (current) primary else variant,
                                            modifier = Modifier.size(22.dp),
                                            textAlign = TextAlign.Center,
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                s.title,
                                                color = if (current) primary else onSurface,
                                                fontSize = 14.sp,
                                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(s.artist, color = variant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── Judul + favorit ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = song,
                        transitionSpec = {
                            (
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { if (slideDir >= 0) it / 5 else -it / 5 } +
                                    fadeIn(tween(240))
                                ).togetherWith(
                                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (slideDir >= 0) -it / 5 else it / 5 } +
                                    fadeOut(tween(200)),
                            )
                        },
                        label = "playerTitle",
                    ) { s ->
                        Column {
                            Text(
                                text = s.title,
                                color = onSurface,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = s.artist.ifBlank { "Unknown" },
                                color = variant,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                AnimatedLikeButton(
                    songKey = song.videoId,
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }

            if (error != null) {
                Text(
                    text = error,
                    color = MiuixTheme.colorScheme.error,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // ── Seekbar ──
            var scrub by remember { mutableStateOf<Float?>(null) }
            val dur = durationMs.coerceAtLeast(1L)
            val frac = (scrub ?: (positionMs.toFloat() / dur)).coerceIn(0f, 1f)
            Slider(
                value = frac,
                onValueChange = { scrub = it },
                onValueChangeFinished = {
                    scrub?.let { onSeek((it * dur).toLong()) }
                    scrub = null
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = SliderDefaults.colors(
                    thumbColor = primary,
                    activeTrackColor = primary,
                    inactiveTrackColor = variant.copy(alpha = 0.25f),
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(((scrub ?: (positionMs.toFloat() / dur)) * dur / 1000).toInt()), fontSize = 11.sp, color = variant)
                Text(formatDuration((dur / 1000).toInt()), fontSize = 11.sp, color = variant)
            }

            // ── Kontrol utama ──
            val shuffleTint by animateColorAsState(if (shuffle) primary else variant, tween(250), label = "shuffleTint")
            val repeatTint by animateColorAsState(if (repeat > 0) primary else variant, tween(250), label = "repeatTint")
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Acak",
                        tint = shuffleTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = onSurface, modifier = Modifier.size(36.dp))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(primary)
                        .pressClickable(onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (resolving) {
                        CircularProgressIndicator(color = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    } else {
                        PlayPauseIcon(
                            isPlaying = isPlaying,
                            tint = MiuixTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = onSurface, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (repeat == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Ulangi",
                        tint = repeatTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // ── Toggle lirik + tambah ke playlist ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(onClick = onAddToPlaylist) {
                    Icon(
                        Icons.Rounded.PlaylistAdd,
                        contentDescription = "Tambah ke playlist",
                        tint = variant,
                    )
                }
                IconButton(onClick = onShareSong) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Bagikan lagu",
                        tint = variant,
                    )
                }
                IconButton(onClick = onCreatePoster) {
                    Icon(
                        Icons.Rounded.Wallpaper,
                        contentDescription = "Buat poster",
                        tint = variant,
                    )
                }
                IconButton(onClick = { mode = if (mode == PlayerMode.Lyrics) PlayerMode.Artwork else PlayerMode.Lyrics }) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "Lirik",
                        tint = if (mode == PlayerMode.Lyrics) primary else variant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsPanel(song: Song, positionMs: Long, onSeek: (Long) -> Unit, onShare: (List<String>) -> Unit) {
    var lyrics by remember(song.videoId) { mutableStateOf<Lyrics?>(null) }
    var loading by remember(song.videoId) { mutableStateOf(true) }
    LaunchedEffect(song.videoId) {
        loading = true
        lyrics = LyricsApi.fetch(song.title, song.artist)
        loading = false
    }
    val primary = MiuixTheme.colorScheme.primary
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = primary)
        }
        lyrics == null || (lyrics!!.synced.isEmpty() && lyrics!!.plain.isBlank()) ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Lirik tidak ditemukan", color = variant, fontSize = 14.sp)
            }
        lyrics!!.synced.isNotEmpty() -> {
            val lines = lyrics!!.synced
            val active = lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
            val listState = rememberLazyListState()
            val onSurface = MiuixTheme.colorScheme.onSurface
            val haptic = LocalHapticFeedback.current
            LaunchedEffect(active) {
                listState.animateScrollToItem(active.coerceIn(0, lines.lastIndex), scrollOffset = -300)
            }
            // Fade tepi ASLI: alpha konten dihapus gradual (DstOut),
            // bukan kotak gradasi warna surface yang terlihat kaku.
            Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                0.14f to Color.Transparent,
                                0.86f to Color.Transparent,
                                1f to Color.Black,
                            ),
                            blendMode = BlendMode.DstOut,
                        )
                    },
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    itemsIndexed(lines, key = { i, l -> "$i-${l.timeMs}" }) { index, line ->
                        val dist = kotlin.math.abs(index - active)
                        val isActive = dist == 0
                        // Entrance stagger saat lirik dimuat.
                        var shown by remember(song.videoId) { mutableStateOf(false) }
                        LaunchedEffect(song.videoId) {
                            shown = false
                            delay(index.coerceAtMost(12) * 45L)
                            shown = true
                        }
                        val enter by animateFloatAsState(if (shown) 1f else 0f, tween(380), label = "enter")
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1f else 0.94f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "lineScale",
                        )
                        val sizeSp by animateFloatAsState(
                            targetValue = if (isActive) 23f else if (dist == 1) 17f else 15.5f,
                            animationSpec = tween(320),
                            label = "lineSize",
                        )
                        val color by animateColorAsState(
                            targetValue = if (isActive) primary
                            else onSurface.copy(alpha = (0.75f - dist * 0.12f).coerceAtLeast(0.22f)),
                            animationSpec = tween(320),
                            label = "lineColor",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = enter
                                    translationY = (1f - enter) * 24f
                                }
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeek(line.timeMs)
                                }
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Glow radial lembut di belakang baris aktif.
                            if (isActive) {
                                Box(
                                    Modifier
                                        .matchParentSize()
                                        .drawBehind {
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    listOf(primary.copy(alpha = 0.16f), Color.Transparent),
                                                ),
                                                radius = size.minDimension / 1.6f,
                                            )
                                        },
                                )
                            }
                            Text(
                                text = line.text,
                                color = color,
                                fontSize = sizeSp.sp,
                                fontWeight = if (isActive) FontWeight.Bold else if (dist == 1) FontWeight.Medium else FontWeight.Normal,
                                lineHeight = (sizeSp * 1.35f).sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Button(
                onClick = { onShare(lines.map { it.text }) },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            ) { Text("Pilih & bagikan lirik") }
            }
        }
        else -> Box(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 72.dp, bottom = 24.dp),
            ) {
                item {
                    Text(
                        text = lyrics!!.plain,
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 26.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Button(
                onClick = { onShare(lyrics!!.plain.lines().map(String::trim).filter(String::isNotEmpty)) },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            ) { Text("Pilih & bagikan lirik") }
        }
    }
}
