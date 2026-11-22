package com.serenade.app.ui.features.home

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.serenade.app.data.PlayEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ListeningStreakCard(events: List<PlayEvent>) {
    val (today, zone) = rememberLocalDay()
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
    val colors = MiuixTheme.colorScheme
    val dayFormat = remember { DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("id-ID")) }
    var showDetail by rememberSaveable { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "streakFire")
    val fireScale by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fireScale",
    )
    val fireRotation by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fireRotation",
    )
    val flameGlow by infiniteTransition.animateColor(
        initialValue = Color(0xFFFF9800),
        targetValue = Color(0xFFFF5722),
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flameGlow",
    )

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainer)
            .clickable { showDetail = true }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(42.dp).background(flameGlow.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    null,
                    Modifier.graphicsLayer {
                        scaleX = fireScale
                        scaleY = fireScale
                        rotationZ = fireRotation
                    },
                    tint = flameGlow,
                )
            }
            Column {
                Text("Streak dengar · $streak hari", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (listenedToday) "Target hari ini tercapai · Ketuk untuk detail" else "Selesaikan satu lagu hari ini · Ketuk untuk detail",
                    color = colors.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (offset in 6L downTo 0L) {
                val day = today.minusDays(offset)
                val played = day in days
                val label = if (offset == 0L) "Hari ini" else day.format(dayFormat)
                Column(
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (played) "$label, sudah mendengarkan" else "$label, belum mendengarkan"
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        Modifier.size(25.dp).background(
                            if (played) colors.primary else colors.onSurface.copy(alpha = 0.08f), CircleShape,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (played) Icon(Icons.Rounded.Check, null, Modifier.size(15.dp), tint = colors.onPrimary)
                    }
                    Text(day.format(dayFormat), color = colors.onSurfaceVariantSummary, fontSize = 10.sp)
                }
            }
        }
    }

    if (showDetail) {
        Dialog(
            onDismissRequest = { showDetail = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(colors.surfaceContainerHighest)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        Modifier.size(76.dp).background(flameGlow.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            null,
                            Modifier.size(46.dp).graphicsLayer {
                                scaleX = fireScale
                                scaleY = fireScale
                                rotationZ = fireRotation
                            },
                            tint = flameGlow,
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "$streak Hari Berturut-turut!",
                            color = colors.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (streak >= 7) "Konsistensi musikmu mengagumkan! Tetap putar lagu favoritmu setiap hari."
                            else if (listenedToday) "Target hari ini sudah tercapai! Kembali besok untuk menambah streak."
                            else "Putar satu lagu hari ini agar api streak musikmu tidak padam.",
                            color = colors.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (offset in 6L downTo 0L) {
                            val day = today.minusDays(offset)
                            val played = day in days
                            val label = if (offset == 0L) "Hari ini" else day.format(dayFormat)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    Modifier.size(32.dp).background(
                                        if (played) colors.primary else colors.onSurface.copy(alpha = 0.1f),
                                        CircleShape,
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (played) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = colors.onPrimary)
                                }
                                Text(label, color = colors.onSurfaceVariantSummary, fontSize = 11.sp)
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = { showDetail = false },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Text("Tutup", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLocalDay(): Pair<LocalDate, ZoneId> {
    val initialZone = ZoneId.systemDefault()
    val day by produceState(LocalDate.now(initialZone) to initialZone) {
        while (true) {
            val zone = ZoneId.systemDefault()
            value = LocalDate.now(zone) to zone
            delay(30_000)
        }
    }
    return day
}
