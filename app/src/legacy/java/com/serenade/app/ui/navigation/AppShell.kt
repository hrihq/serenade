package com.serenade.app.ui.navigation

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serenade.app.SerenadeApp
import com.serenade.app.data.LocalPlaylist
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import com.serenade.app.ui.VmFactory
import com.serenade.app.ui.components.AnimatedBackdrop
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.TrackNotificationCapsule
import com.serenade.app.ui.components.AppHeader
import com.serenade.app.ui.components.PlayPauseIcon
import com.serenade.app.ui.features.history.HistoryScreen
import com.serenade.app.ui.features.importer.ImportPlaylistScreen
import com.serenade.app.ui.features.home.HomeScreen
import com.serenade.app.ui.features.home.HomeViewModel
import com.serenade.app.ui.features.library.LibraryScreen
import com.serenade.app.ui.features.player.PlayerScreen
import com.serenade.app.ui.features.lyrics.LyricsShareEditor
import com.serenade.app.ui.features.search.SearchType
import com.serenade.app.ui.features.together.ListenTogetherScreen
import com.serenade.app.ui.features.playlist.LocalPlaylistScreen
import com.serenade.app.ui.features.playlist.PlaylistScreen
import com.serenade.app.ui.features.playlist.PlaylistViewModel
import com.serenade.app.ui.features.playlist.AddToPlaylistDialog
import com.serenade.app.ui.features.playlist.ConfirmDialog
import com.serenade.app.ui.features.playlist.NameInputDialog
import com.serenade.app.ui.features.recap.RecapScreen
import com.serenade.app.ui.features.recap.RecapStoryScreen
import com.serenade.app.ui.features.recap.SongShareImage
import com.serenade.app.ui.features.search.SearchScreen
import com.serenade.app.ui.features.search.SearchViewModel
import com.serenade.app.ui.features.settings.SettingsScreen
import com.serenade.app.ui.theme.LiquidMotion
import com.serenade.app.ui.theme.ThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class Tab(val title: String) {
    HOME("Beranda"),
    SEARCH("Cari"),
    SOCIAL("Teman"),
    LIBRARY("Koleksi"),
}

private sealed interface Overlay {
    data object Player : Overlay
    data object Settings : Overlay
    data object Recap : Overlay
    data object History : Overlay
    data object Import : Overlay
    data object LocalMusic : Overlay
    data object NetEase : Overlay
    data object ListenTogether : Overlay
    data class RecapStory(val period: com.serenade.app.data.RecapPeriod) : Overlay
    data class Playlist(val ref: PlaylistRef) : Overlay
    data class LocalPlaylist(val id: String) : Overlay
}

private val BarMargin = 16.dp
private val BarHeight = 64.dp
private val MiniHeight = 64.dp
private val BarPressedScale = 1.0f

/**
 * Struktur mengikuti liquid-miuix: layer pengambilan (backdrop) berisi latar +
 * konten halaman; nav bar kaca + mini player adalah sibling di luar layer itu
 * (kalau ikut ter-record, glass menyampling dirinya sendiri → rekursi render).
 */
@Composable
fun AppShell(app: SerenadeApp, themeState: ThemeState) {
    val engine = app.engine
    val library = app.library

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var lastOverlay by remember { mutableStateOf<Overlay?>(null) }
    if (overlay != null) lastOverlay = overlay

    val queue by engine.queue.collectAsState()
    val queueIndex by engine.index.collectAsState()
    val isPlaying by engine.isPlaying.collectAsState()
    val positionMs by engine.positionMs.collectAsState()
    val durationMs by engine.durationMs.collectAsState()
    val resolving by engine.resolving.collectAsState()
    val error by engine.error.collectAsState()
    val shuffle by engine.shuffle.collectAsState()
    val repeat by engine.repeat.collectAsState()
    val favorites by library.favorites.collectAsState()
    val history by library.history.collectAsState()
    val recentSearches by library.recentSearches.collectAsState()
    val playlists by library.playlists.collectAsState()
    val pinnedPlaylists by library.pinnedPlaylists.collectAsState()
    val lastSession by library.lastSession.collectAsState()
    val shakeToShuffle by app.effects.shakeToShuffle.collectAsState()
    val doubleTapSeek by app.effects.doubleTapSeek.collectAsState()
    val sleepTimerSec by engine.sleepTimerSec.collectAsState()
    val events by library.events.collectAsState()
    val listenMs by library.listenMs.collectAsState()
    val listenMonths by library.listenMonths.collectAsState()
    val favIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
    val currentSong: Song? = queue.getOrNull(queueIndex)

    androidx.compose.runtime.DisposableEffect(shakeToShuffle) {
        if (!shakeToShuffle) return@DisposableEffect onDispose {}
        val sensorManager = app.getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager
        val sensor = sensorManager?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        var lastShakeTime = 0L
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                val g = kotlin.math.sqrt((x * x + y * y + z * z).toDouble()) / android.hardware.SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 2.6 && now - lastShakeTime > 1200) {
                    lastShakeTime = now
                    if (!shuffle) engine.toggleShuffle()
                    engine.next()
                }
            }
            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
        }
        sensorManager?.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager?.unregisterListener(listener) }
    }

    val trackNotifEnabled by app.effects.trackChangeNotification.collectAsState()
    val nextSong = remember(queue, queueIndex, shuffle, repeat) { engine.peekNextSong() }
    val remainingMs = durationMs - positionMs

    // Notifikasi melayang saat lagu berganti
    var showTrackChangeNotif by remember { mutableStateOf(false) }
    var dismissedChangeSongId by remember { mutableStateOf<String?>(null) }
    val currentSongId = currentSong?.videoId
    LaunchedEffect(currentSongId) {
        if (currentSongId != null && trackNotifEnabled && isPlaying && overlay !is Overlay.Player) {
            showTrackChangeNotif = true
            kotlinx.coroutines.delay(3500)
            showTrackChangeNotif = false
        } else {
            showTrackChangeNotif = false
        }
    }

    // Notifikasi preview lagu berikutnya
    var dismissedNextSongId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentSongId) { dismissedNextSongId = null }
    val showUpcomingNotif = trackNotifEnabled && isPlaying && nextSong != null && durationMs > 18_000L && remainingMs in 1_000L..15_000L && overlay !is Overlay.Player && nextSong.videoId != dismissedNextSongId && !showTrackChangeNotif
    val isTrackNotifActive = ((showTrackChangeNotif && currentSong != null && currentSong.videoId != dismissedChangeSongId) || showUpcomingNotif) && overlay !is Overlay.Player

    val isPlayerOpen = overlay is Overlay.Player
    val playerPillCorner by animateDpAsState(
        targetValue = if (isPlayerOpen) 0.dp else 40.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 250f),
        label = "pillCorner",
    )
    val playerPillSidePad by animateDpAsState(
        targetValue = if (isPlayerOpen) 0.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 250f),
        label = "pillSide",
    )
    val playerPillBottomPad by animateDpAsState(
        targetValue = if (isPlayerOpen) 0.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 250f),
        label = "pillBottom",
    )

    // Arah slide animasi ganti lagu (berdasarkan perpindahan indeks antrian).
    var lastQueueIndex by remember { mutableIntStateOf(-1) }
    val slideDir = if (queueIndex >= lastQueueIndex) 1 else -1
    LaunchedEffect(queueIndex) { lastQueueIndex = queueIndex }

    // Dialog playlist.
    var addSongTarget by remember { mutableStateOf<Song?>(null) }
    var createPlaylistMode by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LocalPlaylist?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalPlaylist?>(null) }
    var songMenuPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }

    val context = LocalContext.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var lyricsShareTarget by remember { mutableStateOf<Pair<Song, List<String>>?>(null) }
    val haptics = LocalHapticFeedback.current

    // Izin notifikasi diminta saat pertama kali memutar (bukan saat buka app),
    // supaya konteksnya jelas: untuk kontrol media di notifikasi.
    var notifAsked by rememberSaveable { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(currentSong != null) {
        if (currentSong != null && !notifAsked) {
            notifAsked = true
            // Android 12L ke bawah: notifikasi tanpa izin runtime.
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val homeViewModel: HomeViewModel = viewModel(factory = VmFactory { HomeViewModel(context) })
    val searchViewModel: SearchViewModel = viewModel(factory = VmFactory { SearchViewModel(library::addSearch) })
    val home by homeViewModel.state.collectAsState()
    val search by searchViewModel.state.collectAsState()
    val social by app.social.state.collectAsState()

    // Kembali ke Beranda → segarkan rekomendasi personal bila ada putar baru.
    LaunchedEffect(tab) {
        if (tab == 0) homeViewModel.refreshIfStale()
    }

    val homeListState = rememberLazyListState()
    val screenHeightPx = with(LocalDensity.current) {
        LocalConfiguration.current.screenHeightDp.dp.roundToPx()
    }
    val shareAccent = MiuixTheme.colorScheme.primary.toArgb()
    var barPressed by remember { mutableStateOf(false) }
    val barScale by animateFloatAsState(
        targetValue = if (barPressed) BarPressedScale else 1f,
        animationSpec = LiquidMotion.press(),
        label = "barScale",
    )
    var navCollapsed by remember { mutableStateOf(false) }
    var wasNavCollapsed by remember { mutableStateOf(false) }
    LaunchedEffect(navCollapsed) { wasNavCollapsed = navCollapsed }
    val navScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -12f) navCollapsed = true
                else if (consumed.y > 12f) navCollapsed = false
                return Offset.Zero
            }
        }
    }
    val navWidthFraction by animateFloatAsState(
        targetValue = if (navCollapsed) 0.18f else 1f,
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "navWidth",
    )
    val navHeight by animateDpAsState(
        targetValue = if (navCollapsed) 58.dp else BarHeight,
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "navHeight",
    )

    BackHandler(enabled = overlay == null && tab != Tab.HOME.ordinal) { tab = Tab.HOME.ordinal }
    BackHandler(enabled = overlay != null) { overlay = null }

    val playSongs: (List<Song>, Int) -> Unit = { songs, index -> engine.playQueue(songs, index) }
    val shufflePlay: (List<Song>) -> Unit = { songs ->
        if (!engine.shuffle.value) engine.toggleShuffle()
        engine.playQueue(songs, 0)
    }
    val toggleFav: (Song) -> Unit = { library.toggleFavorite(it) }

    val miniVisible = currentSong != null
    val navBarsInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPad = navBarsInset + BarMargin * 2 + BarHeight + if (miniVisible) MiniHeight + 8.dp else 0.dp

    // Foto sampul playlist: pilih dari galeri → salin ke filesDir/covers.
    var coverPickerTarget by remember { mutableStateOf<String?>(null) }
    val uiScope = rememberCoroutineScope()
    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = coverPickerTarget
        if (uri != null && target != null) {
            uiScope.launch(Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(context.filesDir, "covers")
                    dir.mkdirs()
                    val f = java.io.File(dir, "$target.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        f.outputStream().use { input.copyTo(it) }
                    }
                    withContext(Dispatchers.Main) { library.setCover(target, f.absolutePath) }
                }
            }
        }
        coverPickerTarget = null
    }

    // Background aplikasi: pilih gambar → salin ke filesDir/background.jpg.
    val bgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            uiScope.launch(Dispatchers.IO) {
                runCatching {
                    val f = java.io.File(context.filesDir, "background.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        f.outputStream().use { input.copyTo(it) }
                    }
                    withContext(Dispatchers.Main) { themeState.selectBgImage(f.absolutePath) }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().nestedScroll(navScrollConnection)) {
        CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MiuixTheme.colorScheme.onSurface) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    val headerOffset by animateDpAsState(
                        targetValue = if (isTrackNotifActive) (-100).dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 240f),
                        label = "headerOffset",
                    )
                    val headerAlpha by animateFloatAsState(
                        targetValue = if (isTrackNotifActive) 0f else 1f,
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "headerAlpha",
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .offset(y = headerOffset)
                            .alpha(headerAlpha),
                    ) {
                        AnimatedContent(
                            targetState = miniVisible && navCollapsed,
                            transitionSpec = {
                                if (targetState) {
                                    (slideInVertically(spring(dampingRatio = 0.70f, stiffness = 220f)) { screenHeightPx } +
                                        scaleIn(spring(0.70f, 220f), initialScale = 0.88f) +
                                        fadeIn(spring(stiffness = 280f)))
                                        .togetherWith(slideOutVertically(spring(dampingRatio = 0.84f, stiffness = 280f)) { -it } +
                                            scaleOut(tween(180), targetScale = 0.92f) +
                                            fadeOut(tween(180)))
                                } else {
                                    (slideInVertically(spring(dampingRatio = 0.78f, stiffness = 260f)) { -it } +
                                        scaleIn(spring(0.78f, 260f), initialScale = 0.92f) +
                                        fadeIn(spring(stiffness = 260f)))
                                        .togetherWith(slideOutVertically(spring(dampingRatio = 0.82f, stiffness = 260f)) { screenHeightPx } +
                                            scaleOut(tween(200), targetScale = 0.88f) +
                                            fadeOut(tween(200)))
                                }
                            },
                            label = "topBarTransition",
                        ) { showMiniAtTop ->
                            if (showMiniAtTop) {
                                val song = currentSong
                                if (song != null) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(start = BarMargin, end = BarMargin, top = 6.dp, bottom = 6.dp),
                                    ) {
                                        LegacyMiniPlayer(
                                            song = song,
                                            isPlaying = isPlaying,
                                            positionMs = positionMs,
                                            durationMs = durationMs,
                                            onTogglePlay = { engine.togglePlay() },
                                            onNext = { engine.next() },
                                            onClick = { overlay = Overlay.Player },
                                        )
                                    }
                                }
                            } else {
                                val activeTab = Tab.entries.getOrElse(tab) { Tab.HOME }
                                AppHeader(
                                    title = activeTab.title,
                                    subtitle = when (activeTab) {
                                        Tab.HOME -> "Musik pilihan untukmu"
                                        Tab.SEARCH -> when {
                                            search.loading -> "Mencari musik…"
                                            search.type == SearchType.PLAYLISTS && search.playlistResults.isNotEmpty() -> "${search.playlistResults.size} playlist ditemukan"
                                            search.results.isNotEmpty() -> "${search.results.size} lagu ditemukan"
                                            else -> "Temukan lagu dan playlist"
                                        }
                                        Tab.SOCIAL -> if (social.enabled) "${social.friends.size} mengikuti" else "Musik lebih seru bersama teman"
                                        Tab.LIBRARY -> "${playlists.size} playlist · ${favorites.size} favorit"
                                    },
                                    onBack = { backDispatcher?.onBackPressed() },
                                    onSettings = { overlay = Overlay.Settings },
                                    onRecap = { overlay = Overlay.Recap },
                                    onHistory = { overlay = Overlay.History },
                                    onListenTogether = { overlay = Overlay.ListenTogether },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize()) {
                    // ── Layer pengambilan: latar + konten halaman ──
                    // PENUH sampai belakang top bar: window transparan, jadi
                    // kalau layer ini dipadding-top, area atas tampak hitam.
                    Box(Modifier.fillMaxSize()) {
                        AnimatedBackdrop(tabIndex = tab, imagePath = themeState.bgImage)
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val forward = targetState > initialState
                                val enter: (Int) -> Int = { if (forward) it else -it }
                                val exit: (Int) -> Int = { if (forward) -it else it }
                                (
                                    fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(300, easing = FastOutSlowInEasing), enter)
                                    ).togetherWith(
                                    fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(tween(300, easing = FastOutSlowInEasing), exit)
                                )
                            },
                            label = "page",
                        ) { index ->
                            Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                                when (Tab.entries.getOrElse(index) { Tab.HOME }) {
                                    Tab.HOME -> HomeScreen(
                                        state = home,
                                        favoritesCount = favorites.size,
                                        events = events,
                                        onPlaySongs = playSongs,
                                        onPlayFavorites = { if (favorites.isNotEmpty()) engine.playQueue(favorites, 0) },
                                        onOpenPlaylist = { overlay = Overlay.Playlist(it) },
                                        onRetry = homeViewModel::load,
                                        onMood = { query ->
                                            uiScope.launch {
                                                val mix = homeViewModel.moodMix(query)
                                                if (mix.isNotEmpty()) playSongs(mix, 0)
                                            }
                                        },
                                        bottomPadding = bottomPad,
                                        listState = homeListState,
                                        lastSession = lastSession,
                                        pinnedPlaylists = playlists.filter { it.id in pinnedPlaylists },
                                        onResumeSession = engine::resumeLastSession,
                                        onOpenLocalPlaylist = { overlay = Overlay.LocalPlaylist(it.id) },
                                    )
                                    Tab.SEARCH -> SearchScreen(
                                        state = search,
                                        currentVideoId = currentSong?.videoId,
                                        isPlaying = isPlaying,
                                        favorites = favIds,
                                        recentSearches = recentSearches,
                                        bottomPadding = bottomPad,
                                        onQueryChange = searchViewModel::setQuery,
                                        onTypeChange = searchViewModel::setType,
                                        onSearchNow = searchViewModel::searchNow,
                                        onPickQuery = searchViewModel::pickQuery,
                                        onClearRecent = library::clearSearches,
                                        onPlay = playSongs,
                                        onPickPlaylist = { overlay = Overlay.Playlist(it) },
                                        onToggleFavorite = toggleFav,
                                        onMore = { addSongTarget = it; songMenuPlaylist = null },
                                    )
                                    Tab.SOCIAL -> com.serenade.app.ui.features.social.SocialScreen(
                                        store = app.social,
                                        onPlay = { engine.playSong(it) },
                                    )
                                    Tab.LIBRARY -> LibraryScreen(
                                        favorites = favorites,
                                        history = history,
                                        playlists = playlists,
                                        currentVideoId = currentSong?.videoId,
                                        isPlaying = isPlaying,
                                        bottomPadding = bottomPad,
                                        onPlay = playSongs,
                                        onToggleFavorite = toggleFav,
                                        onClearHistory = library::clearHistory,
                                        onOpenLocalPlaylist = { overlay = Overlay.LocalPlaylist(it) },
                                        onCreatePlaylist = { createPlaylistMode = true },
                                        onOpenRecap = { overlay = Overlay.Recap },
                                        onOpenHistory = { overlay = Overlay.History },
                                        onOpenImport = { overlay = Overlay.Import },
                                        onOpenLocalMusic = { overlay = Overlay.LocalMusic },
                                        onOpenNetEase = { overlay = Overlay.NetEase },
                                        onMore = { addSongTarget = it; songMenuPlaylist = null },
                                    )
                                }
                            }
                        }
                    }

                    // ── Mini player + nav bar kaca (di luar layer pengambilan) ──
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = BarMargin, end = BarMargin, bottom = BarMargin),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(
                            visible = miniVisible && !navCollapsed,
                            enter = slideInVertically(spring(dampingRatio = 0.70f, stiffness = 220f)) { if (wasNavCollapsed) -screenHeightPx else it } +
                                scaleIn(spring(0.70f, 220f), initialScale = 0.88f) +
                                fadeIn(spring(stiffness = 280f)),
                            exit = slideOutVertically(spring(dampingRatio = 0.82f, stiffness = 260f)) { if (navCollapsed) -screenHeightPx else it } +
                                scaleOut(tween(200), targetScale = 0.88f) +
                                fadeOut(tween(200)),
                        ) {
                            val song = currentSong
                            if (song != null) {
                                LegacyMiniPlayer(
                                    song = song,
                                    isPlaying = isPlaying,
                                    positionMs = positionMs,
                                    durationMs = durationMs,
                                    onTogglePlay = { engine.togglePlay() },
                                    onNext = { engine.next() },
                                    onClick = { overlay = Overlay.Player },
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(navWidthFraction)
                                .align(Alignment.CenterHorizontally)
                                .height(navHeight)
                                .graphicsLayer {
                                    scaleX = barScale
                                    scaleY = barScale
                                }
                                .clip(RoundedCornerShape(50)),
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)),
                            )
                            Crossfade(
                                targetState = navCollapsed,
                                modifier = Modifier.fillMaxSize(),
                                label = "compactLegacyNav",
                            ) { compact ->
                                if (compact) {
                                    val item = listOf(
                                        Icons.Rounded.Home to Tab.HOME.title,
                                        Icons.Rounded.Search to Tab.SEARCH.title,
                                        Icons.Rounded.People to Tab.SOCIAL.title,
                                        Icons.Rounded.LibraryMusic to Tab.LIBRARY.title,
                                    )[tab.coerceIn(0, 3)]
                                    IconButton(
                                        onClick = {
                                            navCollapsed = false
                                            if (tab == Tab.HOME.ordinal) {
                                                uiScope.launch { homeListState.animateScrollToItem(0) }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Icon(item.first, "Buka navigasi ${item.second}", tint = MiuixTheme.colorScheme.primary)
                                    }
                                } else {
                                    LegacyNavBar(
                                        items = listOf(
                                            Icons.Rounded.Home to Tab.HOME.title,
                                            Icons.Rounded.Search to Tab.SEARCH.title,
                                            Icons.Rounded.People to Tab.SOCIAL.title,
                                            Icons.Rounded.LibraryMusic to Tab.LIBRARY.title,
                                        ),
                                        selectedIndex = tab,
                                        onSelect = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (tab == it && it == Tab.HOME.ordinal) {
                                                uiScope.launch { homeListState.animateScrollToItem(0) }
                                            }
                                            tab = it
                                            navCollapsed = false
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        onBarPressedChange = { barPressed = it },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Overlay: player penuh (mengembang elastis dari bentuk pill mini player) ──
        AnimatedVisibility(
            visible = isPlayerOpen,
            enter = slideInVertically(spring(dampingRatio = 0.74f, stiffness = 250f)) { it } +
                scaleIn(
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 250f),
                    initialScale = 0.38f,
                    transformOrigin = TransformOrigin(0.5f, 0.94f),
                ) +
                fadeIn(spring(stiffness = 300f)),
            exit = slideOutVertically(spring(dampingRatio = 0.84f, stiffness = 280f)) { it } +
                scaleOut(
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 280f),
                    targetScale = 0.38f,
                    transformOrigin = TransformOrigin(0.5f, 0.94f),
                ) +
                fadeOut(tween(200)),
        ) {
            val song = currentSong
            if (song != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f))) {
                    val safeSidePad = playerPillSidePad.coerceAtLeast(0.dp)
                    val safeBottomPad = playerPillBottomPad.coerceAtLeast(0.dp)
                    val safeCorner = playerPillCorner.coerceAtLeast(0.dp)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = safeSidePad)
                            .padding(bottom = safeBottomPad)
                            .clip(
                                RoundedCornerShape(
                                    topStart = if (safeCorner <= 0.5.dp) 28.dp else safeCorner,
                                    topEnd = if (safeCorner <= 0.5.dp) 28.dp else safeCorner,
                                    bottomStart = safeCorner,
                                    bottomEnd = safeCorner,
                                )
                            )
                    ) {
                        PlayerScreen(
                            song = song,
                            isPlaying = isPlaying,
                            resolving = resolving,
                            error = error,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            shuffle = shuffle,
                            repeat = repeat,
                            isFavorite = song.videoId in favIds,
                            queue = queue,
                            queueIndex = queueIndex,
                            onClose = { overlay = null },
                            onTogglePlay = engine::togglePlay,
                            onNext = engine::next,
                            onPrevious = engine::previous,
                            onSeek = engine::seekTo,
                            onToggleShuffle = engine::toggleShuffle,
                            onCycleRepeat = engine::cycleRepeat,
                            onToggleFavorite = { library.toggleFavorite(song) },
                            onJumpTo = engine::jumpTo,
                            onMoveInQueue = engine::moveInQueue,
                            onRemoveFromQueue = engine::removeFromQueue,
                            slideDir = slideDir,
                            onAddToPlaylist = { addSongTarget = song },
                            onShareLyrics = { lines -> lyricsShareTarget = song to lines },
                            onShareSong = {
                                val accent = shareAccent
                                uiScope.launch {
                                    val bmp = runCatching { SongShareImage.render(context, song, accent) }.getOrNull()
                                    if (bmp != null) com.serenade.app.ui.features.recap.RecapShareImage.share(context, bmp, null, "${song.title} — ${song.artist}")
                                }
                            },
                            doubleTapSeekEnabled = doubleTapSeek,
                            sleepTimerSec = sleepTimerSec,
                            onSetSleepTimer = engine::setSleepTimer,
                            onSetSleepTimerEndOfTrack = engine::setSleepTimerEndOfTrack,
                        )
                    }
                }
            }
        }

        lyricsShareTarget?.let { (target, lines) ->
            LyricsShareEditor(song = target, lines = lines, accent = shareAccent, onDismiss = { lyricsShareTarget = null })
        }

        AnimatedVisibility(
            visible = overlay is Overlay.ListenTogether,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 6 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { it / 6 },
        ) {
            ListenTogetherScreen(
                store = app.social,
                engine = engine,
                onClose = { overlay = null },
                onSettings = { overlay = Overlay.Settings },
            )
        }

        // ── Overlay: playlist ──
        AnimatedVisibility(
            visible = overlay is Overlay.Playlist,
            enter = slideInHorizontally(LiquidMotion.gentle()) { it } + fadeIn(LiquidMotion.snappy()),
            exit = slideOutHorizontally(LiquidMotion.snappy()) { it } + fadeOut(LiquidMotion.snappy()),
        ) {
            val current = lastOverlay
            if (current is Overlay.Playlist) {
                val vm: PlaylistViewModel = viewModel(
                    key = "playlist-${current.ref.browseId}",
                    factory = VmFactory { PlaylistViewModel(current.ref.browseId) },
                )
                val state by vm.state.collectAsState()
                PlaylistScreen(
                    state = state,
                    currentVideoId = currentSong?.videoId,
                    isPlaying = isPlaying,
                    favorites = favIds,
                    onClose = { overlay = null },
                    onPlay = playSongs,
                    onShufflePlay = shufflePlay,
                    onToggleFavorite = toggleFav,
                    onRetry = vm::load,
                )
            }
        }

        // ── Overlay: pengaturan ──
        AnimatedVisibility(
            visible = overlay is Overlay.Settings,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + slideInVertically(tween(200, easing = FastOutSlowInEasing)) { it / 6 },
            exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { it / 6 },
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(top = 20.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
                ) {
                    SettingsScreen(
                        themeState = themeState,
                        effects = app.effects,
                        offline = app.offline,
                        engine = app.engine,
                        onClose = { overlay = null },
                        onPickBackground = {
                            bgPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                        onClearBackground = {
                            themeState.selectBgImage("")
                            runCatching { java.io.File(context.filesDir, "background.jpg").delete() }
                        },
                    )
                }
            }
        }

        // ── Overlay: recap pendengaran ──
        AnimatedVisibility(
            visible = overlay is Overlay.Recap,
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            RecapScreen(
                events = events,
                listenMs = listenMs,
                listenMonths = listenMonths,
                onBack = { overlay = null },
                onPlay = playSongs,
                onOpenStory = { overlay = Overlay.RecapStory(it) },
            )
        }

        // ── Overlay: recap ala story ──
        AnimatedVisibility(
            visible = overlay is Overlay.RecapStory,
            enter = fadeIn(LiquidMotion.snappy()) + scaleIn(LiquidMotion.gentle(), initialScale = 0.96f),
            exit = fadeOut(LiquidMotion.snappy()) + scaleOut(LiquidMotion.snappy(), targetScale = 0.96f),
        ) {
            val current = lastOverlay
            if (current is Overlay.RecapStory) {
                RecapStoryScreen(
                    events = events,
                    period = current.period,
                    listenMs = listenMs,
                    listenMonths = listenMonths,
                    onClose = {
                        // Selesai/keluar dari recap: hentikan pemutaran highlight.
                        engine.stop()
                        overlay = null
                    },
                    onPlaySong = { song ->
                        // Setiap slide memutar lagunya sendiri (bukan hanya bila belum memutar).
                        if (engine.currentSong?.videoId != song.videoId) engine.playHighlight(song)
                    },
                )
            }
        }

        // ── Overlay: riwayat putar lengkap ──
        AnimatedVisibility(
            visible = overlay is Overlay.History,
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            HistoryScreen(
                events = events,
                onBack = { overlay = null },
                onPlay = playSongs,
                onClear = { library.clearEvents() },
            )
        }

        // ── Overlay: impor playlist ──
        AnimatedVisibility(
            visible = overlay is Overlay.Import,
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            ImportPlaylistScreen(
                library = library,
                offline = app.offline,
                onBack = { overlay = null },
                onOpenPlaylist = { overlay = Overlay.LocalPlaylist(it) },
            )
        }

        // ── Overlay: lagu lokal perangkat (FLAC dll) ──
        AnimatedVisibility(
            visible = overlay is Overlay.LocalMusic,
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            com.serenade.app.ui.features.local.LocalMusicScreen(
                currentVideoId = currentSong?.videoId,
                isPlaying = isPlaying,
                onClose = { overlay = null },
                onPlay = playSongs,
            )
        }

        // ── Overlay: NetEase FLAC ──
        AnimatedVisibility(
            visible = overlay is Overlay.NetEase,
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            com.serenade.app.ui.features.netease.NetEaseScreen(
                currentVideoId = currentSong?.videoId,
                isPlaying = isPlaying,
                favorites = favIds,
                onClose = { overlay = null },
                onPlay = playSongs,
                onToggleFavorite = toggleFav,
                onMore = { addSongTarget = it; songMenuPlaylist = null },
            )
        }

        // ── Overlay: playlist lokal ──
        AnimatedVisibility(
            visible = overlay is Overlay.LocalPlaylist,
            enter = slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(240)),
            exit = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(220)),
        ) {
            val current = lastOverlay
            if (current is Overlay.LocalPlaylist) {
                val pl = playlists.find { it.id == current.id }
                if (pl != null) {
                    LocalPlaylistScreen(
                        playlist = pl,
                        offline = app.offline,
                        currentVideoId = currentSong?.videoId,
                        isPlaying = isPlaying,
                        favorites = favIds,
                        onClose = { overlay = null },
                        onPlay = playSongs,
                        onShufflePlay = shufflePlay,
                        onToggleFavorite = toggleFav,
                        onMore = { song -> addSongTarget = song; songMenuPlaylist = pl },
                        onRename = { renameTarget = pl },
                        onDelete = { deleteTarget = pl },
                        onSetCover = {
                            coverPickerTarget = pl.id
                            coverPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                        isPinned = pl.id in pinnedPlaylists,
                        onTogglePin = { library.togglePinPlaylist(pl.id) },
                    )
                }
            }
        }

        // ── Dialog: tambah ke playlist ──
        val addTarget = addSongTarget
        if (addTarget != null) {
            AddToPlaylistDialog(
                song = addTarget,
                playlists = playlists,
                offline = app.offline,
                onAdd = { id ->
                    library.addToPlaylist(id, addTarget)
                    addSongTarget = null
                },
                onCreateNew = { createPlaylistMode = true },
                onDismiss = { addSongTarget = null; songMenuPlaylist = null },
                onPlayNext = {
                    engine.playNext(addTarget)
                    addSongTarget = null
                },
                onAddToQueue = {
                    engine.appendToQueue(listOf(addTarget))
                    addSongTarget = null
                },
                onRemove = songMenuPlaylist?.let { pl ->
                    {
                        library.removeFromPlaylist(pl.id, addTarget.videoId)
                        addSongTarget = null
                        songMenuPlaylist = null
                    }
                },
            )
        }

        // ── Dialog: buat playlist baru ──
        if (createPlaylistMode) {
            NameInputDialog(
                title = "Buat playlist",
                initial = "",
                confirmLabel = "Buat",
                onConfirm = { name ->
                    val id = library.createPlaylist(name)
                    createPlaylistMode = false
                    val pending = addSongTarget
                    if (pending != null) {
                        library.addToPlaylist(id, pending)
                        addSongTarget = null
                    }
                },
                onDismiss = { createPlaylistMode = false },
            )
        }

        // ── Dialog: ganti nama playlist ──
        val renTarget = renameTarget
        if (renTarget != null) {
            NameInputDialog(
                title = "Ganti nama playlist",
                initial = renTarget.name,
                confirmLabel = "Simpan",
                onConfirm = { name ->
                    library.renamePlaylist(renTarget.id, name)
                    renameTarget = null
                },
                onDismiss = { renameTarget = null },
            )
        }

        // ── Dialog: hapus playlist ──
        val delTarget = deleteTarget
        if (delTarget != null) {
            ConfirmDialog(
                title = "Hapus playlist?",
                text = "\"${delTarget.name}\" akan dihapus. Lagu di dalamnya tidak ikut terhapus.",
                confirmLabel = "Hapus",
                onConfirm = {
                    library.deletePlaylist(delTarget.id)
                    deleteTarget = null
                    overlay = null
                },
                onDismiss = { deleteTarget = null },
            )
        }

        // ── Notifikasi Melayang Ganti Lagu & Lagu Berikutnya ──
        AnimatedVisibility(
            visible = isTrackNotifActive,
            enter = slideInVertically(spring(dampingRatio = 0.76f, stiffness = 220f)) { -it * 2 } +
                scaleIn(spring(0.76f, 220f), initialScale = 0.86f) +
                fadeIn(tween(220, delayMillis = 40, easing = FastOutSlowInEasing)),
            exit = slideOutVertically(spring(dampingRatio = 0.82f, stiffness = 280f)) { -it * 2 } +
                scaleOut(tween(180), targetScale = 0.86f) +
                fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp)
                .zIndex(15f),
        ) {
            if (showUpcomingNotif && nextSong != null) {
                TrackNotificationCapsule(
                    song = nextSong,
                    isUpcoming = true,
                    secondsLeft = (remainingMs / 1000).toInt().coerceAtLeast(1),
                    onClick = { overlay = Overlay.Player },
                    onSkip = { engine.next() },
                    onDismiss = { dismissedNextSongId = nextSong.videoId },
                )
            } else if (currentSong != null) {
                TrackNotificationCapsule(
                    song = currentSong,
                    isUpcoming = false,
                    isPlaying = isPlaying,
                    shuffle = shuffle,
                    repeat = repeat,
                    onClick = { overlay = Overlay.Player },
                    onTogglePlay = { engine.togglePlay() },
                    onPrevious = { engine.previous() },
                    onNext = { engine.next() },
                    onToggleShuffle = { engine.toggleShuffle() },
                    onCycleRepeat = { engine.cycleRepeat() },
                    progress = if (durationMs > 0L) positionMs.toFloat() / durationMs else null,
                    onDismiss = {
                        dismissedChangeSongId = currentSong.videoId
                        showTrackChangeNotif = false
                    },
                )
            }
        }

        // ── Popup pembaruan / changelog (animasi, sekali per versi) ──
        com.serenade.app.ui.features.update.UpdatePopup()

    }
}

/** Nav bar pill solid untuk Android 10–12 (tanpa efek kaca). */
@Composable
private fun LegacyNavBar(
    items: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onBarPressedChange: (Boolean) -> Unit = {},
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed) { onBarPressedChange(pressed) }
    val primary = MiuixTheme.colorScheme.primary
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = modifier.padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, (icon, title) ->
            val selected = i == selectedIndex
            val bg by animateColorAsState(
                if (selected) primary.copy(alpha = 0.16f) else Color.Transparent,
                tween(240), label = "navBg$i",
            )
            val tint by animateColorAsState(if (selected) primary else variant, tween(240), label = "navTint$i")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable(
                        interactionSource = interaction,
                        indication = androidx.compose.material3.ripple(),
                    ) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                    AnimatedVisibility(visible = selected) {
                        Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(MiniHeight)
            .clip(RoundedCornerShape(50))
            .border(1.dp, Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))), RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(50))
                .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)),
        )
        Row(
            modifier = Modifier.matchParentSize().padding(start = 12.dp, end = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Artwork(song.thumbnail, 40.dp, corner = 12.dp)
            Crossfade(
                targetState = song.videoId,
                modifier = Modifier.weight(1f),
                label = "miniTitle",
            ) { _ ->
                Column {
                    Text(
                        song.title,
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(40.dp)) {
                PlayPauseIcon(
                    isPlaying = isPlaying,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Berikutnya",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        val frac = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 22.dp, end = 22.dp, bottom = 4.dp)
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.18f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(MiuixTheme.colorScheme.primary, MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)))),
            )
        }
    }
}
