package com.serenade.app.ui.features.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.InnerTube
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.LocalPlaylist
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
    lastSession: LibraryStore.LastSession? = null,
    pinnedPlaylists: List<LocalPlaylist> = emptyList(),
    onResumeSession: () -> Unit = {},
    onOpenLocalPlaylist: (LocalPlaylist) -> Unit = {},
) {
    var activeFolder by remember { mutableStateOf(HomeFolder.ALL) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding + 20.dp),
    ) {
        item(key = "greeting") { GreetingHeader() }
        if (lastSession != null) {
            item(key = "resume_session") {
                Box(Modifier.animateItem()) {
                    ResumeSessionCard(lastSession, onResumeSession)
                }
            }
        }
        if (pinnedPlaylists.isNotEmpty()) {
            item(key = "pinned_playlists") {
                Box(Modifier.animateItem()) {
                    PinnedPlaylistsShelf(pinnedPlaylists, onOpenLocalPlaylist)
                }
            }
        }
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

        // ── Lagu artis: satu artis per buka aplikasi, bergilir ──
        if (activeFolder == HomeFolder.ALL || activeFolder == HomeFolder.ARTISTS) {
            item(key = "artist-shelf") {
                val artist = remember { ArtistRotator.next() }
                var artistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
                LaunchedEffect(artist) {
                    artistSongs = runCatching { InnerTube.searchSongs(artist) }.getOrDefault(emptyList()).take(12)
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

@Composable
private fun ResumeSessionCard(session: LibraryStore.LastSession, onResume: () -> Unit) {
    val sec = (session.positionMs / 1000).toInt()
    val timeStr = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .border(1.dp, MiuixTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .pressClickable(onClick = onResume)
            .padding(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Artwork(session.song.thumbnail, 48.dp, corner = 12.dp, height = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lanjutkan Mendengarkan",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary,
                )
                Text(
                    text = session.song.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${session.song.artist} • Posisi $timeStr",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Lanjutkan",
                    tint = MiuixTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PinnedPlaylistsShelf(
    playlists: List<LocalPlaylist>,
    onOpen: (LocalPlaylist) -> Unit,
) {
    Column(Modifier.padding(bottom = 6.dp)) {
        SectionTitle("Playlist Tersemat")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(playlists, key = { "pinned-${it.id}" }) { pl ->
                Column(
                    modifier = Modifier
                        .width(130.dp)
                        .pressClickable(onClick = { onOpen(pl) }),
                ) {
                    val cover = pl.coverPath.ifBlank { pl.songs.firstOrNull()?.thumbnail.orEmpty() }
                    Artwork(cover, 130.dp, corner = 18.dp, height = 130.dp)
                    Text(
                        text = pl.name,
                        modifier = Modifier.padding(top = 8.dp),
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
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