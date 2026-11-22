package com.serenade.app.ui.features.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.InnerTube
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.SectionTitle
import com.serenade.app.ui.components.ShimmerBox
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar

private object ArtistRotator {
    private val names = listOf(
        "Hindia", "Nadin Amizah", "Raisa", "Tulus", "Pamungkas", "Ardhito Pramono",
    )
    private var i = 0
    fun next(): String = names[i++ % names.size]
}

private val MOODS = listOf(
    "Santai" to "lagu santai akustik indonesia",
    "Semangat" to "lagu semangat pop rock indonesia",
    "Sedih" to "lagu sedih galau indonesia",
    "Fokus" to "lofi study beats instrumental",
    "Pesta" to "lagu pesta remix indonesia",
    "Romantis" to "lagu romantis indonesia",
)

enum class HomeFolder(val label: String) {
    ALL("Semua"),
    MIXES("Koleksi Mix"),
    MOODS("Suasana"),
    ARTISTS("Artis Pilihan"),
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    favoritesCount: Int,
    events: List<PlayEvent>,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onPlayFavorites: () -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onRetry: () -> Unit,
    onMood: (String) -> Unit,
    bottomPadding: Dp,
    topPadding: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
) {
    var activeFolder by remember { mutableStateOf(HomeFolder.ALL) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 20.dp),
    ) {
        item(key = "greeting") { GreetingHeader() }
        item(key = "streak_rewards") { Box(Modifier.animateItem()) { ListeningStreakRewardsCard(events) } }
        item(key = "folder_tabs") {
            FolderCategoryTabs(active = activeFolder, onSelect = { activeFolder = it })
        }

        if (state.loading) {
            item(key = "loading") { HomeShimmer() }
        } else if (state.error != null) {
            item(key = "error") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(32.dp),
                    ) {
                        Text(
                            "Tidak bisa memuat beranda",
                            color = MiuixTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            state.error,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                        )
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Coba lagi", modifier = Modifier.padding(start = 6.dp), fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (state.loading || state.error != null) return@LazyColumn

        val feed = state.feed

        // ── Stacked Cards Deck untuk Mix Utama ──
        if (feed != null && feed.shelves.isNotEmpty() && (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MIXES)) {
            val primaryShelf = feed.shelves.firstOrNull { it.songs.isNotEmpty() }
            if (primaryShelf != null) {
                item(key = "stacked-deck") {
                    StackedCardDeck(
                        songs = primaryShelf.songs,
                        onPlay = onPlaySongs,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        // ── Lagu artis: satu artis per buka aplikasi, bergilir ──
        if (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.ARTISTS) {
            item(key = "artist-shelf") {
                val artist = remember { ArtistRotator.next() }
                var artistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
                LaunchedEffect(artist) {
                    artistSongs = InnerTube.searchSongs(artist).take(12)
                }
                Column(Modifier.animateItem().animateContentSize()) {
                    SectionTitle("Lagu artis • $artist")
                    if (artistSongs.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(artistSongs, key = { _, s -> "as-${s.videoId}" }) { index, song ->
                                SongCard(
                                    song = song,
                                    onClick = { onPlaySongs(artistSongs, index) },
                                    modifier = Modifier.animateItem(),
                                    index = index,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Mood discovery: chip mood → langsung putar mix ──
        if (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MOODS) {
            item(key = "moods") {
                Column(Modifier.animateItem()) {
                    SectionTitle("Mood discovery")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(MOODS, key = { i, m -> "mood-$i" }) { _, (label, query) ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MiuixTheme.colorScheme.surfaceContainer)
                                    .pressClickable(onClick = { onMood(query) })
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    label,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (favoritesCount > 0 && (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MIXES)) {
            item(key = "fav-quick") {
                Box(Modifier.animateItem()) {
                    FavoritesQuickCard(count = favoritesCount, onClick = onPlayFavorites)
                }
            }
        }

        if (feed != null && (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MIXES)) {
            itemsIndexed(feed.shelves, key = { _, s -> "shelf-${s.title}" }) { index, shelf ->
                Column(Modifier.animateItem()) {
                    Spacer(Modifier.height(6.dp))
                    SectionTitle(shelf.title)
                    if (shelf.songs.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(shelf.songs, key = { _, s -> "s-${s.videoId}" }) { idx, song ->
                                SongCard(
                                    song = song,
                                    onClick = { onPlaySongs(shelf.songs, idx) },
                                    modifier = Modifier.animateItem(),
                                    index = idx,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCategoryTabs(
    active: HomeFolder,
    onSelect: (HomeFolder) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(HomeFolder.entries) { _, folder ->
            val isSelected = active == folder
            val colors = MiuixTheme.colorScheme
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(if (isSelected) colors.primary else colors.surfaceContainer)
                    .pressClickable(onClick = { onSelect(folder) })
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    folder.label,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun StackedCardDeck(
    songs: List<Song>,
    onPlay: (List<Song>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) return
    var topIndex by remember { mutableIntStateOf(0) }
    val displaySongs = remember(songs, topIndex) {
        val count = songs.size.coerceAtMost(3)
        List(count) { i -> songs[(topIndex + i) % songs.size] }
    }
    val currentSong = displaySongs.firstOrNull() ?: return
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val swipeThreshold = 130f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainer)
            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .padding(16.dp)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Koleksi Stacked",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                "${topIndex + 1}/${songs.size}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(14.dp))

        // 3D Overlapping Stack Deck with horizontal swipe
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
            contentAlignment = Alignment.Center,
        ) {
            // Layer 2 (back)
            if (displaySongs.size > 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .height(130.dp)
                        .offset(y = (-14).dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceContainerHighest.copy(alpha = 0.45f)),
                )
            }
            // Layer 1 (mid)
            if (displaySongs.size > 1) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.89f)
                        .height(140.dp)
                        .offset(y = (-7).dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceContainerHighest.copy(alpha = 0.75f)),
                )
            }
            // Layer 0 (top active card): swipeable & dynamically expands for multi-line title
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                    .graphicsLayer {
                        rotationZ = (dragOffsetX / 28f).coerceIn(-10f, 10f)
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerHigh)
                    .border(1.dp, colors.onSurface.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(14.dp)
                    .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                    .pointerInput(topIndex, songs.size) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount
                            },
                            onDragEnd = {
                                if (abs(dragOffsetX) > swipeThreshold) {
                                    topIndex = (topIndex + 1) % songs.size
                                    dragOffsetX = 0f
                                } else {
                                    scope.launch {
                                        androidx.compose.animation.core.animate(
                                            initialValue = dragOffsetX,
                                            targetValue = 0f,
                                        ) { v, _ -> dragOffsetX = v }
                                    }
                                }
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(
                    url = currentSong.thumbnail,
                    size = 94.dp,
                    corner = 14.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        currentSong.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        currentSong.artist,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.primary)
                            .clickable { onPlay(songs, topIndex) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = colors.onPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Putar Lagu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GreetingHeader() {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..18 -> "Selamat sore"
        else -> "Selamat malam"
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)) {
        Text(
            text = greeting,
            fontSize = 13.sp,
            letterSpacing = 0.4.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Mau dengar apa hari ini?",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun FavoritesQuickCard(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        MiuixTheme.colorScheme.primaryContainer,
                        MiuixTheme.colorScheme.secondaryContainer,
                    ),
                ),
            )
            .pressClickable(onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(MiuixTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                "Favorit Anda",
                color = MiuixTheme.colorScheme.onPrimaryContainer,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "$count lagu • putar semua",
                color = MiuixTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                fontSize = 12.5.sp,
            )
        }
        Icon(
            Icons.Rounded.Favorite,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SongCard(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
) {
    // Kartu lagu: artwork dengan tinggi/radius bervariasi + teks rata kiri.
    val variant = (song.title.hashCode() + index) % 3
    val artH = when (variant) {
        0 -> 150.dp
        1 -> 132.dp
        else -> 166.dp
    }
    val corner = when (variant) {
        0 -> 18.dp
        1 -> 30.dp
        else -> 24.dp
    }
    Column(
        modifier = modifier
            .width(150.dp)
            .padding(bottom = 4.dp)
            .pressClickable(onClick),
    ) {
        Artwork(song.thumbnail, 150.dp, corner = corner, height = artH)
        Text(
            text = song.title,
            modifier = Modifier.padding(top = 9.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeShimmer() {
    Column(
        Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, top = 12.dp)) {
            ShimmerBox(Modifier.width(110.dp).height(14.dp), corner = 7.dp)
            Spacer(Modifier.height(8.dp))
            ShimmerBox(Modifier.width(240.dp).height(26.dp), corner = 8.dp)
        }
        Spacer(Modifier.height(24.dp))
        ShimmerBox(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(74.dp), corner = 20.dp)
        Spacer(Modifier.height(24.dp))
        ShimmerBox(Modifier.padding(start = 20.dp).width(140.dp).height(18.dp), corner = 8.dp)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(3) {
                Column {
                    ShimmerBox(Modifier.size(150.dp), corner = 18.dp)
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.width(120.dp).height(12.dp), corner = 6.dp)
                    Spacer(Modifier.height(5.dp))
                    ShimmerBox(Modifier.width(80.dp).height(11.dp), corner = 6.dp)
                }
            }
        }
    }
}