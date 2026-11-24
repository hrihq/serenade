package com.serenade.app.ui.features.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.widget.Toast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.serenade.app.data.Lyrics
import com.serenade.app.data.LyricsApi
import com.serenade.app.data.Song
import com.serenade.app.ui.components.AnimatedLikeButton
import com.serenade.app.ui.components.PlayPauseIcon
import com.serenade.app.ui.components.formatDuration
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    onShareLyrics: (List<String>) -> Unit = {},
    doubleTapSeekEnabled: Boolean = true,
    sleepTimerSec: Int? = null,
    onSetSleepTimer: (Int) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
) {
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showQueue by remember { mutableStateOf(false) }
    var showSleepTimerMenu by remember { mutableStateOf(false) }
    var lyricOffsetMs by remember(song.videoId) { mutableLongStateOf(0L) }
    var seekRippleSide by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(seekRippleSide) {
        if (seekRippleSide != null) {
            delay(550)
            seekRippleSide = null
        }
    }

    var nextTrigger by remember { mutableIntStateOf(0) }
    var prevTrigger by remember { mutableIntStateOf(0) }
    var forcedDir by remember { mutableIntStateOf(slideDir) }
    val effectiveDir = remember(slideDir, forcedDir) { forcedDir }

    LaunchedEffect(slideDir) { forcedDir = slideDir }
    LaunchedEffect(nextTrigger) {
        if (nextTrigger > 0) {
            delay(140)
            nextTrigger = 0
        }
    }
    LaunchedEffect(prevTrigger) {
        if (prevTrigger > 0) {
            delay(140)
            prevTrigger = 0
        }
    }

    val nextScale by animateFloatAsState(
        targetValue = if (nextTrigger > 0) 1.22f else 1f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 420f),
        label = "nextScale",
    )
    val nextShiftX by animateFloatAsState(
        targetValue = if (nextTrigger > 0) 7f else 0f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 420f),
        label = "nextShift",
    )
    val prevScale by animateFloatAsState(
        targetValue = if (prevTrigger > 0) 1.22f else 1f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 420f),
        label = "prevScale",
    )
    val prevShiftX by animateFloatAsState(
        targetValue = if (prevTrigger > 0) -7f else 0f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 420f),
        label = "prevShift",
    )

    // Deteksi scroll ke bawah: jika user scroll lewat cover/header awal
    val isScrolledDown by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 150
        }
    }

    // Cache lirik lagu aktif
    var lyrics by remember(song.videoId) { mutableStateOf<Lyrics?>(null) }
    var loadingLyrics by remember(song.videoId) { mutableStateOf(true) }
    LaunchedEffect(song.videoId) {
        loadingLyrics = true
        lyrics = LyricsApi.fetch(song.title, song.artist)
        loadingLyrics = false
    }

    val syncedLines = lyrics?.synced.orEmpty()
    val effectiveLyricPos = (positionMs - lyricOffsetMs).coerceAtLeast(0L)
    val activeLyricIndex = remember(syncedLines, effectiveLyricPos) {
        syncedLines.indexOfLast { it.timeMs <= effectiveLyricPos }.coerceAtLeast(0)
    }

    // Auto-scroll lirik hanya jika user sedang melihat area lirik (sudah scroll ke bawah)
    LaunchedEffect(activeLyricIndex, isScrolledDown) {
        if (isScrolledDown && !showQueue && syncedLines.isNotEmpty()) {
            val targetIndex = (activeLyricIndex + 2).coerceIn(0, syncedLines.size + 1)
            listState.animateScrollToItem(targetIndex, scrollOffset = -220)
        }
    }

    // Cache lagu untuk animasi artwork keluar/masuk saat berganti track
    val songCache = remember { androidx.compose.runtime.mutableStateMapOf<String, Song>() }
    songCache[song.videoId] = song

    Box(Modifier.fillMaxSize()) {
        // Latar: artwork blur + scrim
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
        Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface.copy(alpha = 0.84f)))

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // ── Top Bar Animasi (berpindah ke atas seperti navbar saat scroll) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag > 60f) {
                                    totalDrag = 0f
                                    onClose()
                                }
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup",
                        tint = onSurface,
                        modifier = Modifier.size(30.dp),
                    )
                }

                AnimatedContent(
                    targetState = isScrolledDown && !showQueue,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .then(
                            if (isScrolledDown && !showQueue) {
                                Modifier.clickable { scope.launch { listState.animateScrollToItem(0) } }
                            } else Modifier
                        ),
                    transitionSpec = {
                        if (targetState) {
                            (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(200)))
                                .togetherWith(slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(160)))
                        } else {
                            (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 2 } + fadeIn(tween(200)))
                                .togetherWith(slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(160)))
                        }
                    },
                    label = "playerTopBarTransition",
                ) { scrolled ->
                    if (scrolled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (song.thumbnail.isNotBlank()) {
                                AsyncImage(
                                    model = song.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = onSurface,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = song.artist.ifBlank { "Unknown" },
                                    color = variant,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (showQueue) "Daftar antrian" else "Sedang diputar",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = variant,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isScrolledDown && !showQueue,
                    enter = fadeIn(tween(180)) + slideInHorizontally(tween(180)) { it / 2 },
                    exit = fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 2 },
                ) {
                    IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                        PlayPauseIcon(isPlaying = isPlaying, tint = onSurface, modifier = Modifier.size(24.dp))
                    }
                }

                Box {
                    IconButton(onClick = { showSleepTimerMenu = true }) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = "Timer Tidur",
                            tint = if (sleepTimerSec != null) primary else onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = showSleepTimerMenu,
                        onDismissRequest = { showSleepTimerMenu = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MiuixTheme.colorScheme.surfaceContainer,
                    ) {
                        val timerStatus = when {
                            sleepTimerSec == null -> "Timer Tidur: Nonaktif"
                            sleepTimerSec == -1 -> "Timer: Berhenti di akhir lagu"
                            else -> "Timer: ${sleepTimerSec / 60}m ${(sleepTimerSec % 60).toString().padStart(2, '0')}s tersisa"
                        }
                        DropdownMenuItem(
                            text = { Text(timerStatus, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primary) },
                            onClick = {},
                            enabled = false,
                        )
                        listOf(
                            15 to "15 Menit",
                            30 to "30 Menit",
                            45 to "45 Menit",
                            60 to "60 Menit",
                        ).forEach { (m, label) ->
                            DropdownMenuItem(
                                text = { Text(label, fontSize = 14.sp, color = onSurface) },
                                onClick = {
                                    showSleepTimerMenu = false
                                    onSetSleepTimer(m)
                                    Toast.makeText(context, "Timer tidur: $label", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Di akhir lagu ini", fontSize = 14.sp, color = onSurface) },
                            onClick = {
                                showSleepTimerMenu = false
                                onSetSleepTimerEndOfTrack()
                                Toast.makeText(context, "Berhenti di akhir lagu ini", Toast.LENGTH_SHORT).show()
                            },
                        )
                        if (sleepTimerSec != null) {
                            DropdownMenuItem(
                                text = { Text("Matikan timer", fontSize = 14.sp, color = MiuixTheme.colorScheme.error) },
                                onClick = {
                                    showSleepTimerMenu = false
                                    onSetSleepTimer(0)
                                    Toast.makeText(context, "Timer dimatikan", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }
                }

                IconButton(onClick = { showQueue = !showQueue }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Antrian",
                        tint = if (showQueue) primary else onSurface,
                    )
                }
            }

            // ── Konten Utama ──
            if (showQueue) {
                QueueView(
                    queue = queue,
                    queueIndex = queueIndex,
                    primary = primary,
                    variant = variant,
                    onJumpTo = onJumpTo,
                    onMoveInQueue = onMoveInQueue,
                    onRemoveFromQueue = onRemoveFromQueue,
                    modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Item 0: Panel Cover Art, Kontrol, Judul & Seekbar
                    item(key = "player_artwork_and_controls") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(Modifier.height(8.dp))
                            // Artwork
                            AnimatedContent(
                                targetState = song,
                                modifier = Modifier.fillMaxWidth(0.84f).aspectRatio(1f),
                                transitionSpec = {
                                    (
                                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { if (effectiveDir >= 0) it / 3 else -it / 3 } +
                                            fadeIn(tween(260))
                                    ).togetherWith(
                                        slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { if (effectiveDir >= 0) -it / 3 else it / 3 } +
                                            fadeOut(tween(220))
                                    )
                                },
                                label = "artwork",
                            ) { s ->
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(26.dp))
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
                                    if (doubleTapSeekEnabled) {
                                        Row(Modifier.fillMaxSize()) {
                                            Box(
                                                Modifier
                                                    .fillMaxHeight()
                                                    .weight(1f)
                                                    .pointerInput(Unit) {
                                                        detectTapGestures(
                                                            onDoubleTap = {
                                                                onSeek((positionMs - 10_000L).coerceAtLeast(0L))
                                                                seekRippleSide = -1
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (seekRippleSide == -1) {
                                                    Box(
                                                        Modifier
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .background(Color.Black.copy(alpha = 0.65f))
                                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                                            Text("-10s", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                            Box(
                                                Modifier
                                                    .fillMaxHeight()
                                                    .weight(1f)
                                                    .pointerInput(Unit) {
                                                        detectTapGestures(
                                                            onDoubleTap = {
                                                                onSeek((positionMs + 10_000L).coerceAtMost(durationMs))
                                                                seekRippleSide = 1
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (seekRippleSide == 1) {
                                                    Box(
                                                        Modifier
                                                            .clip(RoundedCornerShape(16.dp))
                                                            .background(Color.Black.copy(alpha = 0.65f))
                                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Text("+10s", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                            Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(20.dp))

                            // Judul, Artis & Like
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AnimatedContent(
                                    targetState = song,
                                    modifier = Modifier.weight(1f),
                                    transitionSpec = {
                                        (
                                            slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { if (effectiveDir >= 0) it / 5 else -it / 5 } +
                                                fadeIn(tween(240))
                                        ).togetherWith(
                                            slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (effectiveDir >= 0) -it / 5 else it / 5 } +
                                                fadeOut(tween(200))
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

                            // Seekbar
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
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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

                            // Kontrol Pemutaran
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
                                IconButton(
                                    onClick = {
                                        forcedDir = -1
                                        prevTrigger++
                                        onPrevious()
                                    },
                                    modifier = Modifier
                                        .size(52.dp)
                                        .graphicsLayer {
                                            scaleX = prevScale
                                            scaleY = prevScale
                                            translationX = prevShiftX.dp.toPx()
                                        },
                                ) {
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
                                IconButton(
                                    onClick = {
                                        forcedDir = 1
                                        nextTrigger++
                                        onNext()
                                    },
                                    modifier = Modifier
                                        .size(52.dp)
                                        .graphicsLayer {
                                            scaleX = nextScale
                                            scaleY = nextScale
                                            translationX = nextShiftX.dp.toPx()
                                        },
                                ) {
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

                            // Aksi tambahan
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = onAddToPlaylist) {
                                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Tambah ke playlist", tint = variant)
                                }
                                IconButton(onClick = onShareSong) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Bagikan lagu", tint = variant)
                                }
                                IconButton(onClick = { scope.launch { listState.animateScrollToItem(1) } }) {
                                    Icon(Icons.Rounded.Lyrics, contentDescription = "Lihat lirik", tint = variant)
                                }
                            }

                            // Indikator scroll ke lirik
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { scope.launch { listState.animateScrollToItem(1) } }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = variant, modifier = Modifier.size(16.dp))
                                Text("Scroll untuk lirik", color = variant, fontSize = 12.sp)
                            }

                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    // Item 1: Header Lirik
                    item(key = "lyrics_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    "Lirik Lagu",
                                    color = onSurface,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (syncedLines.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 4.dp),
                                    ) {
                                        Text("Offset:", fontSize = 11.sp, color = variant)
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                                .pressClickable(onClick = { lyricOffsetMs -= 500L })
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text("-0.5s", fontSize = 11.sp, color = onSurface, fontWeight = FontWeight.Medium)
                                        }
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (lyricOffsetMs != 0L) primary.copy(alpha = 0.15f) else Color.Transparent)
                                                .pressClickable(onClick = { lyricOffsetMs = 0L })
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            val offSec = lyricOffsetMs / 1000.0
                                            val offText = if (lyricOffsetMs == 0L) "0s" else String.format(java.util.Locale.US, "%+.1fs", offSec)
                                            Text(offText, fontSize = 11.sp, color = if (lyricOffsetMs != 0L) primary else variant, fontWeight = FontWeight.Bold)
                                        }
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                                .pressClickable(onClick = { lyricOffsetMs += 500L })
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text("+0.5s", fontSize = 11.sp, color = onSurface, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                            if (syncedLines.isNotEmpty()) {
                                Button(
                                    onClick = { onShareLyrics(syncedLines.map { it.text }) },
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text("Bagikan Lirik", fontSize = 12.sp)
                                }
                            } else if (lyrics?.plain?.isNotBlank() == true) {
                                Button(
                                    onClick = { onShareLyrics(lyrics!!.plain.lines().map(String::trim).filter(String::isNotEmpty)) },
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text("Bagikan Lirik", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Items: Baris Lirik
                    when {
                        loadingLyrics -> {
                            item(key = "lyrics_loading") {
                                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = primary)
                                }
                            }
                        }
                        syncedLines.isNotEmpty() -> {
                            itemsIndexed(syncedLines, key = { i, l -> "sync-$i-${l.timeMs}" }) { index, line ->
                                val dist = kotlin.math.abs(index - activeLyricIndex)
                                val isActive = dist == 0
                                val haptic = LocalHapticFeedback.current

                                var shown by remember(song.videoId) { mutableStateOf(false) }
                                LaunchedEffect(song.videoId) {
                                    shown = false
                                    delay(index.coerceAtMost(10) * 35L)
                                    shown = true
                                }
                                val enter by animateFloatAsState(if (shown) 1f else 0f, tween(360), label = "enter")
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1f else 0.94f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                                    label = "lineScale",
                                )
                                val sizeSp by animateFloatAsState(
                                    targetValue = if (isActive) 22f else if (dist == 1) 16.5f else 15f,
                                    animationSpec = tween(300),
                                    label = "lineSize",
                                )
                                val color by animateColorAsState(
                                    targetValue = if (isActive) primary else onSurface.copy(alpha = (0.75f - dist * 0.12f).coerceAtLeast(0.24f)),
                                    animationSpec = tween(300),
                                    label = "lineColor",
                                )

                                @OptIn(ExperimentalFoundationApi::class)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            alpha = enter
                                            translationY = (1f - enter) * 20f
                                        }
                                        .combinedClickable(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSeek((line.timeMs + lyricOffsetMs).coerceAtLeast(0L))
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                clipboardManager.setText(AnnotatedString(line.text))
                                                Toast.makeText(context, "Lirik disalin: \"${line.text}\"", Toast.LENGTH_SHORT).show()
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isActive) {
                                        Box(
                                            Modifier
                                                .matchParentSize()
                                                .drawBehind {
                                                    drawCircle(
                                                        brush = Brush.radialGradient(listOf(primary.copy(alpha = 0.18f), Color.Transparent)),
                                                        radius = size.minDimension / 1.5f,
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
                        lyrics?.plain?.isNotBlank() == true -> {
                            item(key = "lyrics_plain") {
                                @OptIn(ExperimentalFoundationApi::class)
                                Text(
                                    text = lyrics!!.plain,
                                    color = onSurface,
                                    fontSize = 15.sp,
                                    lineHeight = 26.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp)
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                clipboardManager.setText(AnnotatedString(lyrics!!.plain))
                                                Toast.makeText(context, "Lirik disalin", Toast.LENGTH_SHORT).show()
                                            },
                                        ),
                                )
                            }
                        }
                        else -> {
                            item(key = "lyrics_empty") {
                                Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                                    Text("Lirik tidak tersedia", color = variant, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueView(
    queue: List<Song>,
    queueIndex: Int,
    primary: Color,
    variant: Color,
    onJumpTo: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowPx = with(LocalDensity.current) { QueueRowHeight.toPx() }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var dragDelta by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                        .clickable { onJumpTo(index) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = "Geser urutan",
                        tint = variant,
                        modifier = Modifier
                            .size(28.dp)
                            .padding(4.dp)
                            .pointerInput(queue.size) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragIndex = myIndex
                                        dragDelta = 0f
                                    },
                                    onDragEnd = {
                                        dragIndex = -1
                                        dragDelta = 0f
                                    },
                                    onDragCancel = {
                                        dragIndex = -1
                                        dragDelta = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDelta += dragAmount.y
                                        val from = dragIndex
                                        val step = (dragDelta / rowPx).toInt()
                                        if (from != -1 && step != 0) {
                                            val to = (from + step).coerceIn(0, queue.lastIndex)
                                            if (to != from) {
                                                onMoveInQueue(from, to)
                                                dragIndex = to
                                                dragDelta -= step * rowPx
                                            }
                                        }
                                    },
                                )
                            },
                    )

                    Spacer(Modifier.width(8.dp))

                    if (s.thumbnail.isNotBlank()) {
                        AsyncImage(
                            model = s.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(
                        Modifier
                            .weight(1f)
                            .pointerInput(s.videoId) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, amount ->
                                        change.consume()
                                        offsetX = (offsetX + amount).coerceAtMost(0f)
                                    },
                                    onDragEnd = {
                                        if (offsetX < -rowPx * 1.4f) {
                                            swipeScope.launch {
                                                val remaining = -size.width.toFloat()
                                                val anim = androidx.compose.animation.core.Animatable(offsetX)
                                                anim.animateTo(remaining, tween(180))
                                                onRemoveFromQueue(myIndex)
                                            }
                                        } else {
                                            swipeScope.launch {
                                                val anim = androidx.compose.animation.core.Animatable(offsetX)
                                                anim.animateTo(0f, tween(140))
                                                offsetX = 0f
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        swipeScope.launch {
                                            val anim = androidx.compose.animation.core.Animatable(offsetX)
                                            anim.animateTo(0f, tween(120))
                                            offsetX = 0f
                                        }
                                    },
                                )
                            },
                    ) {
                        Text(
                            s.title,
                            color = if (current) primary else MiuixTheme.colorScheme.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            s.artist.ifBlank { "Unknown" },
                            color = variant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(onClick = { onRemoveFromQueue(index) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus dari antrian",
                            tint = variant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
