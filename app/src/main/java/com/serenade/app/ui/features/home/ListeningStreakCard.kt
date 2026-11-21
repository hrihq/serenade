package com.serenade.app.ui.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
            .background(colors.surfaceContainer, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(42.dp).background(colors.primary.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = colors.primary)
            }
            Column {
                Text("Streak dengar · $streak hari", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (listenedToday) "Target hari ini tercapai" else "Selesaikan satu lagu hari ini",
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
