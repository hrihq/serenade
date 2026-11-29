package com.serenade.app.ui.features.recap

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.RecapPeriod
import com.serenade.app.data.Song
import com.serenade.app.data.Stats
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.RealisticFireAnimation
import com.serenade.app.ui.components.SectionTitle
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
private val MONTHS_FULL = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember",
)

/**
 * Recap pendengaran: total putar & menit, artis/lagu teratas, grafik
 * aktivitas bulanan. Periode: bulan ini / tahun ini / semua.
 */
@Composable
fun RecapScreen(
    events: List<PlayEvent>,
    listenMs: Long,
    listenMonths: Map<String, Long>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onOpenStory: (RecapPeriod) -> Unit,
) {
    var period by remember { mutableStateOf(RecapPeriod.MONTH) }
    val filtered = remember(events, period) { Stats.filter(events, period) }
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val container = MiuixTheme.colorScheme.surfaceContainer

    val plays = Stats.totalPlays(filtered)
    val minutes = Stats.realMinutes(listenMs, listenMonths, period)
    val artists = Stats.uniqueArtists(filtered)
    val topArtists = remember(filtered) { Stats.topArtists(filtered, 5) }
    val topSongs = remember(filtered) { Stats.topSongs(filtered, 5) }
    val year = Stats.currentYear()
    val months = remember(filtered) { Stats.monthly(filtered, year) }
    val bestMonth = Stats.mostActiveMonth(months)

    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val days = remember(events, zone) {
        events.mapTo(HashSet()) { Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate() }
    }
    val listenedToday = today in days
    val streak = remember(days, today) {
        var day = if (listenedToday) today else today.minusDays(1)
        var count = 0
        while (day in days) {
            count++
            day = day.minusDays(1)
        }
        count
    }
    val dayFormat = remember { DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("id-ID")) }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    // ── Bagikan sebagai gambar story (IG / WhatsApp / chooser) ──
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    fun shareRecap(target: String?) {
        if (sharing) return
        sharing = true
        scope.launch {
            val bmp = runCatching {
                RecapShareImage.render(context, events, period, primary.toArgb(), listenMs, listenMonths)
            }.getOrNull()
            if (bmp != null) RecapShareImage.share(context, bmp, target)
            sharing = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = onSurface)
            }
            Text("Recap Anda", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        }

        // ── Pemilih periode ──
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(50))
                .background(container)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                RecapPeriod.MONTH to "Bulan ini",
                RecapPeriod.YEAR to "Tahun ini",
                RecapPeriod.ALL to "Semua",
            ).forEach { (p, label) ->
                val selected = period == p
                val bg by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "chip")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(primary.copy(alpha = bg * 0.16f))
                        .pressClickable(onClick = { period = p })
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) primary else variant,
                    )
                }
            }
        }

        // ── Aksi: story & bagikan gambar ──
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(primary)
                    .pressClickable(onClick = { onOpenStory(period) })
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Putar story", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onPrimary)
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(container)
                    .pressClickable(onClick = { shareRecap(null) })
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (sharing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = primary)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Share, null, tint = onSurface, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = onSurface)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(container)
                    .pressClickable(onClick = { shareRecap("com.instagram.android") })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Instagram", fontSize = 12.5.sp, color = variant)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(container)
                    .pressClickable(onClick = { shareRecap("com.whatsapp") })
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("WhatsApp", fontSize = 12.5.sp, color = variant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (plays == 0) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 60.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(72.dp).clip(CircleShape).background(container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.BarChart, null, tint = variant, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Belum ada riwayat", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Putar beberapa lagu — recap Anda akan muncul di sini.",
                            fontSize = 13.sp,
                            color = variant,
                        )
                    }
                }
            } else {
                // ── Kartu hero: total putar ──
                item(key = "hero") {
                    val scale by animateFloatAsState(
                        if (entered) 1f else 0.92f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "hero",
                    )
                    val onPrimary = MiuixTheme.colorScheme.onPrimary
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (entered) 1f else 0f }
                            .clip(RoundedCornerShape(28.dp))
                            .background(Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.72f))))
                            .padding(24.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(onPrimary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = onPrimary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                when (period) {
                                    RecapPeriod.MONTH -> "Bulan ini"
                                    RecapPeriod.YEAR -> "Tahun $year"
                                    RecapPeriod.ALL -> "Sepanjang waktu"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = onPrimary.copy(alpha = 0.9f),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "$plays",
                            fontSize = 56.sp,
                            fontWeight = FontWeight.Black,
                            color = onPrimary,
                        )
                        Text("lagu diputar", fontSize = 14.sp, color = onPrimary.copy(alpha = 0.9f))
                    }
                }

                // ── Menit & artis ──
                item(key = "stats") {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        StatCard(Icons.Rounded.Timer, "$minutes", "menit didengar", Modifier.weight(1f))
                        StatCard(Icons.Rounded.Mic, "$artists", "artis berbeda", Modifier.weight(1f))
                    }
                }

                // ── Fitur Api: Streak Api Mendengarkan (Procedural Fire Canvas) ──
                item(key = "streak_flame") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(container)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RealisticFireAnimation(size = 85.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "$streak Hari Beruntun",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (listenedToday) "Api musikmu menyala membara hari ini! Terus jaga ritmemu."
                            else "Putar satu lagu hari ini agar api streak tidak padam.",
                            fontSize = 12.5.sp,
                            color = variant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            for (offset in 6L downTo 0L) {
                                val day = today.minusDays(offset)
                                val played = day in days
                                val label = if (offset == 0L) "Hari ini" else day.format(dayFormat)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .size(26.dp)
                                            .background(
                                                if (played) primary else onSurface.copy(alpha = 0.08f),
                                                CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (played) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                null,
                                                Modifier.size(15.dp),
                                                tint = MiuixTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                    Text(
                                        label,
                                        fontSize = 10.sp,
                                        color = if (played) primary else variant,
                                        fontWeight = if (played) FontWeight.Bold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Playlist & Koleksi Stats ──
                item(key = "playlist_stats") {
                    val uniqueTracks = filtered.map { it.song.videoId }.distinct().size
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        StatCard(Icons.Rounded.MusicNote, "$uniqueTracks", "lagu unik dikoleksi", Modifier.weight(1f))
                        StatCard(Icons.Rounded.BarChart, "${(plays / 5).coerceAtLeast(1)}", "sesi playlist diputar", Modifier.weight(1f))
                    }
                }

                // ── Grafik aktivitas bulanan ──
                item(key = "chart") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(container)
                            .padding(18.dp),
                    ) {
                        Text("Aktivitas $year", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                        Spacer(Modifier.height(14.dp))
                        val max = (months.maxOrNull() ?: 0).coerceAtLeast(1)
                        Row(
                            modifier = Modifier.fillMaxWidth().height(96.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            months.forEachIndexed { i, n ->
                                val frac by animateFloatAsState(
                                    if (entered) n.toFloat() / max else 0f,
                                    tween(600, delayMillis = 100 + i * 40),
                                    label = "bar$i",
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((72 * frac).dp.coerceAtLeast(3.dp))
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (i == bestMonth) primary else primary.copy(alpha = 0.35f),
                                            ),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MONTHS.forEach { m ->
                                Text(
                                    m,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.5.sp,
                                    color = variant,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (bestMonth >= 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Bulan teraktif: ${MONTHS_FULL[bestMonth]} (${months[bestMonth]} putar)",
                                fontSize = 12.sp,
                                color = variant,
                            )
                        }
                    }
                }

                // ── Artis teratas ──
                if (topArtists.isNotEmpty()) {
                    item(key = "artists-head") { SectionTitle("Artis teratas") }
                    item(key = "artists") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(container)
                                .padding(6.dp),
                        ) {
                            val max = topArtists.first().second.coerceAtLeast(1)
                            topArtists.forEachIndexed { i, (name, count) ->
                                val frac by animateFloatAsState(
                                    if (entered) count.toFloat() / max else 0f,
                                    tween(500, delayMillis = 150 + i * 60),
                                    label = "artistBar$i",
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${i + 1}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (i == 0) primary else variant,
                                        modifier = Modifier.width(24.dp),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            Modifier
                                                .fillMaxWidth(frac.coerceIn(0.04f, 1f))
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(primary.copy(alpha = 0.55f)),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text("$count×", fontSize = 12.5.sp, color = variant)
                                }
                            }
                        }
                    }
                }

                // ── Lagu teratas ──
                if (topSongs.isNotEmpty()) {
                    item(key = "songs-head") { SectionTitle("Lagu teratas") }
                    item(key = "songs") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(container)
                                .padding(6.dp),
                        ) {
                            topSongs.forEachIndexed { i, (song, count) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressClickable(onClick = { onPlay(topSongs.map { it.first }, i) })
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${i + 1}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (i == 0) primary else variant,
                                        modifier = Modifier.width(24.dp),
                                    )
                                    Artwork(song.thumbnail, 40.dp, corner = 10.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            song.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            song.artist,
                                            fontSize = 12.sp,
                                            color = variant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(primary.copy(alpha = 0.14f))
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text("$count×", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = primary)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "foot") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.MusicNote, null, tint = variant, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dari riwayat putar lokal Anda", fontSize = 11.5.sp, color = variant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val primary = MiuixTheme.colorScheme.primary
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape)
            .padding(18.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        Text(label, fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
    }
}