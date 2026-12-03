package com.serenade.app.ui.features.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.tileMode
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.serenade.app.data.HomeShelf
import com.serenade.app.data.InnerTube
import com.serenade.app.data.LocalPlaylist
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import com.serenade.app.ui.components.Artwork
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

private val AuroraGradient = Brush.verticalGradient(
    listOf(
        Color(0xFF6366F9),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFFF472B6),
        Color(0xFFF87171),
        Color(0xFFFB923C),
        Color(0xFFEAB308),
        Color(0xFF84CC16),
    ),
    tileMode = androidx.compose.foundation.layout.tileMode.Repeat,
)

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
    MIXES("Mix"),
    MOODS("Suasana"),
    ARTISTS("Artis"),
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    favoritesCount: Int,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onPlayFavorites: () -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onRetry: () -> Unit,
    onMood: (String) -> Unit,
    bottomPadding: Dp,
    topPadding: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    pinnedPlaylists: List<LocalPlaylist> = emptyList(),
    onOpenLocalPlaylist: (LocalPlaylist) -> Unit = {},
) {
    var activeFolder by remember { mutableStateOf(HomeFolder.ALL) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 20.dp),
    ) {
        item(key = "header") { HomeHeader() }

        val feed = state.feed
        if (!state.loading && state.error == null && feed != null && feed.shelves.isNotEmpty()) {
            item(key = "hero") {
                Box(Modifier.animateItem()) {
                    val shelf = feed.shelves.first()
                    val song = shelf.songs.firstOrNull()
                    if (song != null) {
                        HomeHero(shelf = shelf, song = song, onPlay = { onPlaySongs(shelf.songs, 0) })
                    }
                }
            }
        }

        item(key = "quick") {
            QuickTiles(
                favoritesCount = favoritesCount,
                onPlayFavorites = onPlayFavorites,
                onShuffleAll = {
                    val all = feed?.shelves.orEmpty().flatMap { it.songs }
                        .distinctBy { it.videoId }
                        .shuffled()
                    if (all.isNotEmpty()) onPlaySongs(all, 0)
                },
            )
        }

        if (pinnedPlaylists.isNotEmpty()) {
            item(key = "pinned_playlists") {
                Box(Modifier.animateItem()) {
                    PinnedPlaylistsShelf(pinnedPlaylists, onOpenLocalPlaylist)
                }
            }
        }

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

        // ── Lagu artis: satu artis per buka aplikasi, bergilir ──
        if (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.ARTISTS) {
            item(key = "artist-shelf") {
                val artist = remember { ArtistRotator.next() }
                var artistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
                LaunchedEffect(artist) {
                    artistSongs = runCatching { InnerTube.searchSongs(artist) }.getOrDefault(emptyList()).take(12)
                }
                Column(Modifier.animateItem().animateContentSize()) {
                    ShelfHeading("Lagu artis", artist)
                    if (artistSongs.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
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

        // ── Mood discovery ──
        if (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MOODS) {
            item(key = "moods") {
                Column(Modifier.animateItem()) {
                    ShelfHeading("Suasana")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(MOODS, key = { i, m -> "mood-$i" }) { index, (label, query) ->
                            MoodCard(
                                label = label,
                                seed = index,
                                onClick = { onMood(query) },
                            )
                        }
                    }
                }
            }
        }

        if (feed != null && (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.MIXES)) {
            itemsIndexed(feed.shelves, key = { _, s -> "shelf-${s.title}" }) { index, shelf ->
                Column(Modifier.animateItem()) {
                    ShelfHeading(shelf.title, "${shelf.songs.size} lagu")
                    if (shelf.songs.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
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
private fun HomeHeader() {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..18 -> "Selamat sore"
        else -> "Selamat malam"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(AuroraGradient)
            .clip(RoundedCornerShape(32.dp))
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.End,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = greeting.uppercase(),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Mau dengar\napa hari ini?",
                fontSize = 30.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun QuickTiles(
    favoritesCount: Int,
    onPlayFavorites: () -> Unit,
    onShuffleAll: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QuickTile(
            title = "Favorit",
            subtitle = if (favoritesCount > 0) "$favoritesCount lagu" else "Belum ada",
            icon = Icons.Rounded.Favorite,
            onClick = onPlayFavorites,
            modifier = Modifier.weight(1f),
        )
        QuickTile(
            title = "Acak semua",
            subtitle = "Kejutan",
            icon = Icons.Rounded.Shuffle,
            onClick = onShuffleAll,
            modifier = Modifier.weight(1f),
            secondary = true,
        )
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val bg = if (secondary) {
        Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainer))
    } else {
        Brush.linearGradient(listOf(colors.primaryContainer, colors.secondaryContainer))
    }
    val fg = if (secondary) colors.onSurface else colors.onPrimaryContainer
    Row(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .pressClickable(onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(fg.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                subtitle,
                color = fg.copy(alpha = 0.7f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FolderCategoryTabs(
    active: HomeFolder,
    onSelect: (HomeFolder) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HomeFolder.entries.forEach { folder ->
            val isSelected = active == folder
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) colors.primary else Color.Transparent)
                    .pressClickable(onClick = { onSelect(folder) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    folder.label,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.onPrimary else colors.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ShelfHeading(title: String, subtitle: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.2).sp,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun MoodCard(label: String, seed: Int, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val auroraPalettes = listOf(
        listOf(Color(0xFF6366F9), Color(0xFF8B5CF6)),
        listOf(Color(0xFFEC4899), Color(0xFFF472B6)),
        listOf(Color(0xFFF87171), Color(0xFFFB923C)),
        listOf(Color(0xFFEAB308), Color(0xFF84CC16)),
    )
    val palette = auroraPalettes[seed % auroraPalettes.size]
    Box(
        modifier = Modifier
            .width(124.dp)
            .height(80.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(palette))
            .pressClickable(onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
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
        0 -> 158.dp
        1 -> 140.dp
        else -> 174.dp
    }
    val corner = when (variant) {
        0 -> 20.dp
        1 -> 32.dp
        else -> 26.dp
    }
    Column(
        modifier = modifier
            .width(158.dp)
            .padding(bottom = 4.dp)
            .pressClickable(onClick),
    ) {
        Artwork(song.thumbnail, 158.dp, corner = corner, height = artH)
        Text(
            text = song.title,
            modifier = Modifier.padding(top = 10.dp),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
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
private fun HomeHero(
    shelf: com.serenade.app.data.HomeShelf,
    song: Song,
    onPlay: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Artwork(song.thumbnail, 200.dp, corner = 32.dp, height = 200.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            fontSize = 14.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeShimmer() {
    Column(Modifier.fillMaxWidth()) {
        ShimmerBox(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(216.dp),
            corner = 28.dp,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(2) {
                ShimmerBox(Modifier.weight(1f).height(66.dp), corner = 20.dp)
            }
        }
        Spacer(Modifier.height(28.dp))
        ShimmerBox(Modifier.padding(start = 22.dp).width(140.dp).height(20.dp), corner = 8.dp)
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(3) {
                Column {
                    ShimmerBox(Modifier.size(158.dp), corner = 22.dp)
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.width(120.dp).height(12.dp), corner = 6.dp)
                    Spacer(Modifier.height(5.dp))
                    ShimmerBox(Modifier.width(80.dp).height(11.dp), corner = 6.dp)
                }
            }
        }
    }
}

@Composable
private fun PinnedPlaylistsShelf(
    playlists: List<LocalPlaylist>,
    onOpen: (LocalPlaylist) -> Unit,
) {
    Column(Modifier.padding(bottom = 2.dp)) {
        ShelfHeading("Playlist tersemat")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(playlists, key = { "pinned-${it.id}" }) { pl ->
                Column(
                    modifier = Modifier
                        .width(138.dp)
                        .pressClickable(onClick = { onOpen(pl) }),
                ) {
                    val cover = pl.coverPath.ifBlank { pl.songs.firstOrNull()?.thumbnail.orEmpty() }
                    Artwork(cover, 138.dp, corner = 22.dp, height = 138.dp)
                    Text(
                        text = pl.name,
                        modifier = Modifier.padding(top = 8.dp),
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${pl.songs.size} lagu",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}