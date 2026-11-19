package com.serenade.app.ui.features.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.Song
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.SectionTitle
import com.serenade.app.ui.components.pressClickable
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Riwayat putar lengkap (bertimestamp), dikelompokkan per hari:
 * Hari ini / Kemarin / tanggal. Tap lagu → putar dari grup itu.
 */
@Composable
fun HistoryScreen(
    events: List<PlayEvent>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onClear: () -> Unit,
) {
    val groups = remember(events) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        val yesterdayStart = todayStart - 86_400_000L
        val dayFmt = SimpleDateFormat("d MMMM yyyy", Locale("id"))
        val timeFmt = SimpleDateFormat("HH:mm", Locale("id"))
        // events sudah urut terbaru dulu; groupBy mempertahankan urutan.
        val map = LinkedHashMap<String, MutableList<Pair<PlayEvent, String>>>()
        for (e in events.take(400)) {
            val label = when {
                e.atMs >= todayStart -> "Hari ini"
                e.atMs >= yesterdayStart -> "Kemarin"
                else -> dayFmt.format(e.atMs)
            }
            map.getOrPut(label) { mutableListOf() }.add(e to timeFmt.format(e.atMs))
        }
        map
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = MiuixTheme.colorScheme.onSurface)
            }
            Text("Riwayat putar", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            if (events.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = "Hapus riwayat",
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            EmptyState("Belum ada riwayat putar")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 40.dp),
            ) {
                groups.forEach { (label, items) ->
                    item(key = "h-$label") { SectionTitle(label) }
                    itemsIndexed(items, key = { i, pair -> "h-$label-$i-${pair.first.atMs}" }) { index, (event, time) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressClickable(onClick = { onPlay(items.map { it.first.song }, index) })
                                .padding(horizontal = 20.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Artwork(event.song.thumbnail, 44.dp, corner = 12.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    event.song.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    event.song.artist,
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                time,
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }
}