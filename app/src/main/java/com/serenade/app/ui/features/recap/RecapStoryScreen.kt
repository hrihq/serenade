package com.serenade.app.ui.features.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val SLIDE_MS = 5200
private val StoryBg = Color(0xFF0B0B0F)
private val StoryGray = Color(0xFF9A9A9E)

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
    data object Artists : Slide
    data class Track(val rank: Int, val song: Song, val count: Int) : Slide
    data object Outro : Slide
}

/**
 * Recap ala story: slide fullscreen beranimasi — teks "Recap bulan ini"
 * muncul bertahap, lalu lagu-lagu teratas satu per satu, ditutup total
 * menit + tombol bagikan gambar. Auto-advance; tap kiri/kanan navigasi.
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
    val accent = MiuixTheme.colorScheme.primary.brightOnDark()

    val filtered = remember(events, period) { Stats.filter(events, period) }
    val plays = Stats.totalPlays(filtered)
    val minutes = Stats.realMinutes(listenMs, listenMonths, period)
    val artists = Stats.uniqueArtists(filtered)
    val topSongs = remember(filtered) { Stats.topSongs(filtered, 5) }
    val topArtists = remember(filtered) { Stats.topArtists(filtered, 5) }

    val slides = remember(filtered) {
        buildList {
            add(Slide.Intro)
            if (topArtists.isNotEmpty()) add(Slide.Artists)
            topSongs.forEachIndexed { i, (s, n) -> add(Slide.Track(i, s, n)) }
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

    // Recap DIDENGAR: tiap slide lagu memutar lagunya.
    LaunchedEffect(index) {
        val slide = slides[index]
        if (slide is Slide.Track) onPlaySong(slide.song)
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

    Box(
        Modifier
            .fillMaxSize()
            .background(StoryBg),
    ) {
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

        // Glow aksen lembut.
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        ),
                        radius = size.minDimension * 0.9f,
                        center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.22f),
                    )
                },
        )

        // Konten slide.
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 1.03f))
            },
            label = "storySlide",
            modifier = Modifier.matchParentSize(),
        ) { i ->
            when (val slide = slides[i]) {
                Slide.Intro -> IntroSlide(plays, period, accent)
                Slide.Artists -> ArtistsSlide(topArtists, accent)
                is Slide.Track -> TrackSlide(slide.rank, slide.song, slide.count, accent)
                Slide.Outro -> OutroSlide(
                    minutes = minutes,
                    artists = artists,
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
                Text("• recap", fontSize = 13.sp, color = StoryGray)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun IntroSlide(plays: Int, period: RecapPeriod, accent: Color) {
    val big = if (period == RecapPeriod.MONTH) "Recap" else "Wrapped"
    val sub = if (period == RecapPeriod.MONTH) "Bulan ini" else "${Stats.currentYear()}"
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); shown = true }
    val count = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(500)
        count.animateTo(plays.toFloat(), tween(1300, easing = LinearEasing))
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val titleA by animateFloatAsState(if (shown) 1f else 0f, tween(620), label = "title")
        Text(
            big,
            fontSize = 64.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            style = TextStyle(brush = Brush.linearGradient(listOf(Color.White, accent))),
            modifier = Modifier.graphicsLayer { alpha = titleA; translationY = (1f - titleA) * 36f },
        )
        val subA by animateFloatAsState(if (shown) 1f else 0f, tween(620, delayMillis = 180), label = "sub")
        Box(
            Modifier
                .graphicsLayer { alpha = subA }
                .clip(RoundedCornerShape(50))
                .background(accent.copy(alpha = 0.18f))
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(sub, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = accent)
        }
        Spacer(Modifier.height(40.dp))
        Text(
            "${count.value.toInt()}",
            fontSize = 96.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(brush = Brush.linearGradient(listOf(accent, Color.White))),
        )
        Text("lagu diputar", fontSize = 18.sp, color = StoryGray)
    }
}

@Composable
private fun ArtistsSlide(top: List<Pair<String, Int>>, accent: Color) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); shown = true }
    val max = top.firstOrNull()?.second ?: 1
    Column(
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Artis teratas", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White)
        Spacer(Modifier.height(28.dp))
        top.forEachIndexed { i, (name, n) ->
            val a by animateFloatAsState(
                if (shown) 1f else 0f,
                tween(480, delayMillis = i * 140),
                label = "artist$i",
            )
            val frac by animateFloatAsState(
                if (shown) n.toFloat() / max else 0f,
                tween(700, delayMillis = 200 + i * 140),
                label = "bar$i",
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 9.dp).graphicsLayer {
                    alpha = a
                    translationY = (1f - a) * 30f
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${i + 1}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (i == 0) accent else StoryGray,
                    modifier = Modifier.width(34.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(frac.coerceIn(0.05f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent.copy(alpha = 0.7f)),
                    )
                }
                Text("$n×", fontSize = 15.sp, color = StoryGray)
            }
        }
    }
}

@Composable
private fun TrackSlide(rank: Int, song: Song, count: Int, accent: Color) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(80); shown = true }
    val artScale by animateFloatAsState(
        if (shown) 1f else 0.8f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "art",
    )
    val textA by animateFloatAsState(if (shown) 1f else 0f, tween(500, delayMillis = 220), label = "text")
    Box(Modifier.fillMaxSize()) {
        // Latar artwork blur.
        AsyncImage(
            model = song.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(52.dp)
                .graphicsLayer { alpha = 0.35f },
        )
        Box(Modifier.fillMaxSize().background(StoryBg.copy(alpha = 0.55f)))
        Column(
            Modifier.fillMaxSize().padding(horizontal = 36.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.18f))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
                    .graphicsLayer { alpha = textA },
            ) {
                Text(
                    "#${rank + 1} paling sering diputar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
            }
            Spacer(Modifier.height(26.dp))
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(260.dp)
                    .graphicsLayer { scaleX = artScale; scaleY = artScale; alpha = if (shown) 1f else 0f }
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF2A2A2C)),
            )
            Spacer(Modifier.height(28.dp))
            Column(
                Modifier.graphicsLayer { alpha = textA; translationY = (1f - textA) * 26f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    song.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(song.artist, fontSize = 17.sp, color = StoryGray, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text("$count× diputar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }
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
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 30f },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Total", fontSize = 22.sp, color = StoryGray)
            Text(
                "$minutes",
                fontSize = 84.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(brush = Brush.linearGradient(listOf(Color.White, accent))),
            )
            Text("menit didengar • $artists artis", fontSize = 17.sp, color = StoryGray)
        }
        Spacer(Modifier.height(48.dp))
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
            Spacer(Modifier.height(18.dp))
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