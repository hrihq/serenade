package com.glasstune.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glasstune.app.GlassTuneApp
import com.glasstune.app.data.PlaylistRef
import com.glasstune.app.data.Song
import com.glasstune.app.glass.GlassNavBarContent
import com.glasstune.app.glass.LocalGlassBackdrop
import com.glasstune.app.glass.glassNavBar
import com.glasstune.app.glass.liquidGlass
import com.glasstune.app.glass.rememberGlassBackdrop
import com.glasstune.app.ui.VmFactory
import com.glasstune.app.ui.components.AnimatedBackdrop
import com.glasstune.app.ui.components.Artwork
import com.glasstune.app.ui.features.home.HomeScreen
import com.glasstune.app.ui.features.home.HomeViewModel
import com.glasstune.app.ui.features.library.LibraryScreen
import com.glasstune.app.ui.features.player.PlayerScreen
import com.glasstune.app.ui.features.playlist.PlaylistScreen
import com.glasstune.app.ui.features.playlist.PlaylistViewModel
import com.glasstune.app.ui.features.search.SearchScreen
import com.glasstune.app.ui.features.search.SearchViewModel
import com.glasstune.app.ui.features.settings.SettingsScreen
import com.glasstune.app.ui.theme.LiquidMotion
import com.glasstune.app.ui.theme.ThemeState
import com.kyant.backdrop.backdrops.layerBackdrop
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class Tab(val title: String) {
    HOME("Beranda"),
    SEARCH("Cari"),
    LIBRARY("Library"),
}

private sealed interface Overlay {
    data object Player : Overlay
    data object Settings : Overlay
    data class Playlist(val ref: PlaylistRef) : Overlay
}

private val BarMargin = 16.dp
private val BarHeight = 64.dp
private val MiniHeight = 64.dp
private val BarPressedScale = 1.04f

/**
 * Struktur mengikuti liquid-miuix: layer pengambilan (backdrop) berisi latar +
 * konten halaman; nav bar kaca + mini player adalah sibling di luar layer itu
 * (kalau ikut ter-record, glass menyampling dirinya sendiri → rekursi render).
 */
@Composable
fun AppShell(app: GlassTuneApp, themeState: ThemeState) {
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
    val favIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
    val currentSong: Song? = queue.getOrNull(queueIndex)

    val homeViewModel: HomeViewModel = viewModel(factory = VmFactory { HomeViewModel() })
    val searchViewModel: SearchViewModel = viewModel(factory = VmFactory { SearchViewModel() })
    val home by homeViewModel.state.collectAsState()
    val search by searchViewModel.state.collectAsState()

    val backdrop = rememberGlassBackdrop()
    var barPressed by remember { mutableStateOf(false) }
    val barScale by animateFloatAsState(
        targetValue = if (barPressed) BarPressedScale else 1f,
        animationSpec = LiquidMotion.press(),
        label = "barScale",
    )

    BackHandler(enabled = overlay != null) { overlay = null }

    val playSongs: (List<Song>, Int) -> Unit = { songs, index -> engine.playQueue(songs, index) }
    val shufflePlay: (List<Song>) -> Unit = { songs ->
        if (!engine.shuffle.value) engine.toggleShuffle()
        engine.playQueue(songs, 0)
    }
    val toggleFav: (Song) -> Unit = { library.toggleFavorite(it) }

    val miniVisible = currentSong != null
    val bottomPad = BarMargin * 2 + BarHeight + if (miniVisible) MiniHeight + 8.dp else 0.dp

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    SmallTopAppBar(
                        title = Tab.entries.getOrElse(tab) { Tab.HOME }.title,
                        color = Color.Transparent,
                        actions = {
                            IconButton(onClick = { overlay = Overlay.Settings }) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Pengaturan",
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        },
                    )
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                    // ── Layer pengambilan: latar + konten halaman ──
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        AnimatedBackdrop(tabIndex = tab)
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val forward = targetState > initialState
                                val enter: (Int) -> Int = { if (forward) it / 3 else -it / 3 }
                                val exit: (Int) -> Int = { if (forward) -it / 3 else it / 3 }
                                (
                                    fadeIn(LiquidMotion.snappy()) +
                                        slideInHorizontally(LiquidMotion.gentle(), enter) +
                                        scaleIn(initialScale = 0.94f, animationSpec = LiquidMotion.gentle())
                                    ).togetherWith(
                                    fadeOut(LiquidMotion.snappy()) +
                                        slideOutHorizontally(LiquidMotion.snappy(), exit) +
                                        scaleOut(targetScale = 0.94f, animationSpec = LiquidMotion.snappy()),
                                )
                            },
                            label = "page",
                        ) { index ->
                            Box(Modifier.fillMaxSize()) {
                                when (Tab.entries.getOrElse(index) { Tab.HOME }) {
                                    Tab.HOME -> HomeScreen(
                                        state = home,
                                        onPlaySongs = playSongs,
                                        onOpenPlaylist = { overlay = Overlay.Playlist(it) },
                                        onRetry = homeViewModel::load,
                                        bottomPadding = bottomPad,
                                    )
                                    Tab.SEARCH -> SearchScreen(
                                        state = search,
                                        currentVideoId = currentSong?.videoId,
                                        isPlaying = isPlaying,
                                        favorites = favIds,
                                        bottomPadding = bottomPad,
                                        onQueryChange = searchViewModel::setQuery,
                                        onSearchNow = searchViewModel::searchNow,
                                        onPlay = playSongs,
                                        onToggleFavorite = toggleFav,
                                    )
                                    Tab.LIBRARY -> LibraryScreen(
                                        favorites = favorites,
                                        history = history,
                                        currentVideoId = currentSong?.videoId,
                                        isPlaying = isPlaying,
                                        bottomPadding = bottomPad,
                                        onPlay = playSongs,
                                        onToggleFavorite = toggleFav,
                                        onClearHistory = library::clearHistory,
                                    )
                                }
                            }
                        }
                    }

                    // ── Mini player + nav bar kaca (di luar layer pengambilan) ──
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = BarMargin, end = BarMargin, bottom = BarMargin),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(
                            visible = miniVisible,
                            enter = slideInVertically(LiquidMotion.gentle()) { it / 2 } + fadeIn(LiquidMotion.snappy()),
                            exit = slideOutVertically(LiquidMotion.snappy()) { it / 2 } + fadeOut(LiquidMotion.snappy()),
                        ) {
                            val song = currentSong
                            if (song != null) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(MiniHeight)
                                        .clickable { overlay = Overlay.Player },
                                ) {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .liquidGlass(
                                                backdrop = backdrop,
                                                shape = RoundedCornerShape(20.dp),
                                                refractionHeight = 16.dp,
                                                refractionAmount = 24.dp,
                                            ),
                                    )
                                    Row(
                                        modifier = Modifier.matchParentSize().padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Artwork(song.thumbnail, 44.dp, corner = 12.dp)
                                        Column(Modifier.weight(1f)) {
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
                                        IconButton(onClick = { engine.togglePlay() }, modifier = Modifier.size(40.dp)) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Jeda" else "Putar",
                                                tint = MiuixTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                        IconButton(onClick = { engine.next() }, modifier = Modifier.size(40.dp)) {
                                            Icon(
                                                Icons.Rounded.SkipNext,
                                                contentDescription = "Berikutnya",
                                                tint = MiuixTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    // Progress tipis di dasar mini player.
                                    val frac = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
                                    LinearProgressIndicator(
                                        progress = { frac.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)),
                                        color = MiuixTheme.colorScheme.primary,
                                        trackColor = Color.Transparent,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BarHeight)
                                .graphicsLayer {
                                    scaleX = barScale
                                    scaleY = barScale
                                },
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .glassNavBar(backdrop = backdrop, shape = RoundedCornerShape(50)),
                            )
                            GlassNavBarContent(
                                items = listOf(
                                    Icons.Rounded.Home to Tab.HOME.title,
                                    Icons.Rounded.Search to Tab.SEARCH.title,
                                    Icons.Rounded.LibraryMusic to Tab.LIBRARY.title,
                                ),
                                selectedIndex = tab,
                                onSelect = { tab = it },
                                modifier = Modifier.matchParentSize(),
                                backdrop = backdrop,
                                contentHeight = BarHeight,
                                onBarPressedChange = { barPressed = it },
                            )
                        }
                    }
                }
            }
        }

        // ── Overlay: player penuh ──
        AnimatedVisibility(
            visible = overlay is Overlay.Player,
            enter = slideInVertically(LiquidMotion.gentle()) { it } + fadeIn(LiquidMotion.snappy()),
            exit = slideOutVertically(LiquidMotion.snappy()) { it } + fadeOut(LiquidMotion.snappy()),
        ) {
            val song = currentSong
            if (song != null) {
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
                )
            }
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
            enter = fadeIn(LiquidMotion.snappy()) + slideInVertically(LiquidMotion.gentle()) { it / 6 },
            exit = fadeOut(LiquidMotion.snappy()) + slideOutVertically(LiquidMotion.snappy()) { it / 6 },
        ) {
            SettingsScreen(themeState = themeState, onClose = { overlay = null })
        }
    }
}