package com.serenade.app.ui.features.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.RecapPeriod
import com.serenade.app.data.Song
import com.serenade.app.data.Stats
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SLIDE_MS = 6500
private val StoryBg = Color(0xFF0B0B0F)
private val StoryGray = Color(0xFF9A9A9E)
private val Peach = Color(0xFFF5A9A0)
private val PeachDim = Color(0xFFE2908A)
private val Lavender = Color(0xFFC8C4F5)

/**
 * Aksen dari tema bisa gelap (tema terang) sementara latar story selalu gelap →
 * teks aksen jadi hitam-di-hitam. Terangkan aksen sampai ambang luminansi aman.
 */
internal fun Color.brightOnDark(minLuminance: Float = 0.55f): Color {
    if (luminance() >= minLuminance) return this
    var r = red
    var g = green
    var b = blue
    var i = 0
    while (i < 8 && Color(r, g, b, alpha).luminance() < minLuminance) {
        r += (1f - r) * 0.28f
        g += (1f - g) * 0.28f
        b += (1f - b) * 0.28f
        i++
    }
    return Color(r, g, b, alpha)
}

/** Warna teks/ikon di atas tombol aksen solid agar selalu kontras. */
private fun Color.onFill(): Color = if (luminance() > 0.6f) StoryBg else Color.White

private sealed interface Slide {
    data object Intro : Slide
    data object Summary : Slide
    data object TopSongs : Slide
    data object TopArtist : Slide
    data object Outro : Slide
}

/** 9312 → "9.312" */
private fun Int.grouped(): String =
    toString().reversed().chunked(3).joinToString(".").reversed()

/**
 * Recap ala Wrapped: aurora gradient, kartu ringkasan dua kolom, daftar lagu
 * teratas dengan sampul, dan kartu artis teratas dengan pita "WRAPPED".
 */
@Composable
fun RecapStoryScreen(
    events: List<PlayEvent>,
    period: RecapPeriod,
    listenMs: Long,
    listenMonths: Map<String, Long>,
    onClose: () -> Unit,
    onPlaySong: (Song) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = Peach

    val filtered = remember(events, period) { Stats.filter(events, period) }
    val plays = Stats.totalPlays(filtered)
    val minutes = Stats.realMinutes(listenMs, listenMonths, period)
    val topSongs = remember(filtered) { Stats.topSongs(filtered, 5) }
    val topArtists = remember(filtered) { Stats.topArtists(filtered, 5) }
    val year = remember { Stats.currentYear() }

    val slides = remember(filtered) {
        buildList {
            add(Slide.Intro)
            add(Slide.Summary)
            if (topSongs.isNotEmpty()) add(Slide.TopSongs)
            if (topArtists.isNotEmpty()) add(Slide.TopArtist)
            add(Slide.Outro)
        }
    }

    var index by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(SLIDE_MS, easing = LinearEasing))
        if (index < slides.lastIndex) index++
    }

    // Recap didengar: slide lagu teratas memutar juara satu.
    LaunchedEffect(index) {
        if (slides[index] == Slide.TopSongs) topSongs.firstOrNull()?.let { onPlaySong(it.first) }
    }

    var sharing by remember { mutableStateOf(false) }
    fun shareStory(target: String?) {
        if (sharing) return
        sharing = true
        scope.launch {
            val bmp = runCatching {
                RecapShareImage.render(context, events, period, accent.toArgb(), listenMs, listenMonths)
            }.getOrNull()
            if (bmp != null) RecapShareImage.share(context, bmp, target)
            sharing = false
        }
    }

    Box(Modifier.fillMaxSize().background(StoryBg)) {
        AuroraBackdrop(Modifier.matchParentSize())

        // Zona tap: kiri = mundur, kanan = maju.
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(slides.size) {
                    detectTapGestures { off ->
                        if (off.x < size.width / 3f) {
                            if (index > 0) index--
                        } else if (index < slides.lastIndex) {
                            index++
                        }
                    }
                },
        )

        AnimatedContent(
            targetState = index,
            transitionSpec = {
                (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 1.03f))
            },
            label = "storySlide",
            modifier = Modifier.matchParentSize(),
        ) { i ->
            when (slides[i]) {
                Slide.Intro -> IntroSlide(plays, minutes, year)
                Slide.Summary -> SummarySlide(topArtists, topSongs, minutes, plays, year)
                Slide.TopSongs -> TopSongsSlide(topSongs)
                Slide.TopArtist -> TopArtistSlide(topArtists, topSongs, year)
                Slide.Outro -> OutroSlide(
                    minutes = minutes,
                    artists = topArtists.size,
                    accent = accent,
                    sharing = sharing,
                    onShare = { shareStory(null) },
                    onShareIg = { shareStory("com.instagram.android") },
                    onShareWa = { shareStory("com.whatsapp") },
                    onClose = onClose,
                )
            }
        }

        // ── Atas: progress segmen + brand + tutup ──
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                slides.forEachIndexed { i, _ ->
                    val frac = when {
                        i < index -> 1f
                        i == index -> progress.value
                        else -> 0f
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(frac)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Serenade", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("• wrapped $year", fontSize = 13.sp, color = StoryGray)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

/**
 * Latar aurora: beberapa blok radial berwarna yang bergerak pelan.
 * Digambar manual (tanpa library) supaya ringan di semua perangkat.
 */
@Composable
private fun AuroraBackdrop(modifier: Modifier = Modifier, intensity: Float = 1f) {
    val t = rememberInfiniteTransition(label = "aurora")
    val shift by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift",
    )
    Box(
        modifier.drawBehind {
            drawRect(StoryBg)
            val w = size.width
            val h = size.height
            fun blob(color: Color, cx: Float, cy: Float, r: Float, a: Float) {
                val center = Offset(w * cx, h * cy)
                val radius = size.minDimension * r
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = a * intensity), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            blob(Color(0xFF3BE08C), 0.10f + 0.06f * shift, 0.06f, 0.62f, 0.55f)
            blob(Color(0xFF3AA0FF), 0.92f - 0.07f * shift, 0.04f, 0.55f, 0.5f)
            blob(Color(0xFFFF5F5F), 0.02f, 0.22f + 0.06f * shift, 0.45f, 0.45f)
            blob(Color(0xFF9B5BFF), 0.95f, 0.34f, 0.5f, 0.34f)
            blob(Color(0xFF37E0D0), 0.55f, 0.10f, 0.45f, 0.28f)
            blob(Color(0xFFFFD84D), 0.45f, 1.02f, 0.6f, 0.16f)
        },
    )
}

/** Footer khas Wrapped: logo + tautan. */
@Composable
private fun WrappedFooter(year: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Peach), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = StoryBg, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(
            "SERENADE / WRAPPED $year",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Peach,
            letterSpacing = 1.6.sp,
        )
    }
}

@Composable
private fun IntroSlide(plays: Int, minutes: Int, year: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); shown = true }
    val count = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(500)
        count.animateTo(minutes.toFloat(), tween(1400, easing = LinearEasing))
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 90.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val titleA by animateFloatAsState(if (shown) 1f else 0f, tween(620), label = "title")
        Text(
            "Wrapped",
            fontSize = 62.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            style = TextStyle(brush = Brush.linearGradient(listOf(Color.White, Peach))),
            modifier = Modifier.graphicsLayer { alpha = titleA; translationY = (1f - titleA) * 34f },
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Peach.copy(alpha = 0.16f))
                .padding(horizontal = 18.dp, vertical = 7.dp),
        ) {
            Text("$year", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Peach)
        }
        Spacer(Modifier.height(34.dp))
        Text(
            count.value.toInt().grouped(),
            fontSize = 84.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(brush = Brush.linearGradient(listOf(Peach, Color.White))),
        )
        Text("menit didengar • $plays putaran", fontSize = 16.sp, color = StoryGray)
        Spacer(Modifier.weight(1f))
        WrappedFooter(year)
    }
}

@Composable
private fun SummarySlide(
    topArtists: List<Pair<String, Int>>,
    topSongs: List<Pair<Song, Int>>,
    minutes: Int,
    plays: Int,
    year: Int,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(90); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(600), label = "sum")
    val hero = topSongs.firstOrNull()?.first

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 22.dp, end = 22.dp, top = 82.dp, bottom = 16.dp)
            .graphicsLayer { alpha = a },
    ) {
        // Header ala story: siapa + periode.
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = hero?.thumbnail.orEmpty(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
            )
            Spacer(Modifier.width(9.dp))
            Column {
                Text("kamu", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("wrapped $year", fontSize = 12.5.sp, color = StoryGray)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                repeat(2) {
                    Box(
                        Modifier
                            .padding(vertical = 2.dp)
                            .width(18.dp)
                            .height(1.5.dp)
                            .background(Color.White.copy(alpha = 0.85f)),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Sampul artis dengan halo aurora.
        Box(Modifier.fillMaxWidth().height(206.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(250.dp).drawBehind {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    listOf(
                        Triple(Color(0xFF3BE08C), 0.42f, 0.55f),
                        Triple(Color(0xFF3AA0FF), 0.30f, 0.45f),
                        Triple(Color(0xFFFF5F5F), 0.26f, 0.42f),
                    ).forEach { (col, rad, al) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(col.copy(alpha = al), Color.Transparent),
                                center = Offset(c.x - 40f, c.y - 20f),
                                radius = size.minDimension * rad,
                            ),
                            radius = size.minDimension * rad,
                            center = Offset(c.x - 40f, c.y - 20f),
                        )
                    }
                },
            )
            AsyncImage(
                model = hero?.thumbnail.orEmpty(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(186.dp).clip(RoundedCornerShape(2.dp)),
            )
        }

        Spacer(Modifier.height(10.dp))

        // Dua kolom: artis & lagu teratas.
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Artis Teratas", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PeachDim)
                Spacer(Modifier.height(6.dp))
                topArtists.forEachIndexed { i, (name, _) ->
                    RankRow(i, name, Peach, Color.White)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Lagu Teratas", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PeachDim)
                Spacer(Modifier.height(6.dp))
                topSongs.forEachIndexed { i, (song, _) ->
                    RankRow(i, song.title, Peach, Color.White)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Menit Mendengarkan", fontSize = 13.sp, color = PeachDim)
                Text(minutes.grouped(), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Peach)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Total Putar", fontSize = 13.sp, color = PeachDim)
                Text(plays.grouped(), fontSize = 40.sp, fontWeight = FontWeight.Black, color = Peach)
            }
        }

        Spacer(Modifier.weight(1f))
        WrappedFooter(year)
    }
}

@Composable
private fun RankRow(index: Int, text: String, numberColor: Color, textColor: Color) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${index + 1}",
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            color = numberColor,
            modifier = Modifier.width(18.dp),
        )
        Text(
            text,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TopSongsSlide(topSongs: List<Pair<Song, Int>>) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(90); shown = true }
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 92.dp, bottom = 16.dp),
    ) {
        Text(
            "Lagu Teratas Saya",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = Peach,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(26.dp))
        topSongs.forEachIndexed { i, (song, _) ->
            val a by animateFloatAsState(
                if (shown) 1f else 0f,
                tween(420, delayMillis = i * 110),
                label = "song$i",
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp)
                    .graphicsLayer { alpha = a; translationY = (1f - a) * 22f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${i + 1}",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Peach,
                    modifier = Modifier.width(42.dp),
                )
                AsyncImage(
                    model = song.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        song.artist,
                        fontSize = 14.sp,
                        color = PeachDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        WrappedFooter(Stats.currentYear())
    }
}

@Composable
private fun TopArtistSlide(
    topArtists: List<Pair<String, Int>>,
    topSongs: List<Pair<Song, Int>>,
    year: Int,
) {
    val name = topArtists.firstOrNull()?.first ?: return
    val plays = topArtists.firstOrNull()?.second ?: 0
    val total = topArtists.sumOf { it.second }.coerceAtLeast(1)
    val share = (plays * 100f / total).toInt().coerceIn(1, 100)
    val art = topSongs.firstOrNull { it.first.artist == name }?.first?.thumbnail
        ?: topSongs.firstOrNull()?.first?.thumbnail.orEmpty()

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(90); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(600), label = "artist")

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 88.dp, bottom = 16.dp),
    ) {
        Text(
            "Artis Teratas Saya",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Lavender,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))

        // Kartu: sampul bulat + pita WRAPPED.
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer { alpha = a; translationY = (1f - a) * 24f }
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF141317)),
        ) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = art,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(186.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232228)),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        name,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.16f)))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("% DARI PUTARAN", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.6f), letterSpacing = 0.6.sp)
                            Text("$share%", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("TOTAL PUTARAN", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.6f), letterSpacing = 0.6.sp)
                            Text(plays.grouped(), fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                        }
                    }
                }

                // Pita vertikal bergradasi.
                Box(
                    Modifier
                        .width(42.dp)
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF2E6BFF),
                                    Color(0xFF37C8D8),
                                    Color(0xFFFFD84D),
                                ),
                            ),
                        ),
                ) {
                    Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "${year}WRAPPED",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0C0C12),
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.rotate(90f),
                        )
                    }
                    Box(
                        Modifier.matchParentSize().padding(bottom = 16.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            "ARTIS TERATAS KE-1",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0C0C12).copy(alpha = 0.75f),
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.rotate(90f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        WrappedFooter(year)
    }
}

@Composable
private fun OutroSlide(
    minutes: Int,
    artists: Int,
    accent: Color,
    sharing: Boolean,
    onShare: () -> Unit,
    onShareIg: () -> Unit,
    onShareWa: () -> Unit,
    onClose: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(550), label = "outro")
    Column(
        Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 90.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 30f },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Total", fontSize = 21.sp, color = StoryGray)
            Text(
                minutes.grouped(),
                fontSize = 76.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(brush = Brush.linearGradient(listOf(Color.White, accent))),
            )
            Text("menit didengar • $artists artis", fontSize = 16.sp, color = StoryGray)
        }
        Spacer(Modifier.height(44.dp))
        Column(
            Modifier.fillMaxWidth().graphicsLayer { alpha = a },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .pressClickable(onClick = onShare)
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (sharing) {
                    CircularProgressIndicator(color = accent.onFill(), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Share, null, tint = accent.onFill(), modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bagikan gambar recap", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = accent.onFill())
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .pressClickable(onClick = onShareIg)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Instagram", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .pressClickable(onClick = onShareWa)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("WhatsApp", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .pressClickable(onClick = onClose)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text("Selesai", fontSize = 14.sp, color = StoryGray)
            }
        }
    }
}
