package com.serenade.app.ui.features.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.Song
import com.serenade.app.ui.components.Artwork
import com.serenade.app.ui.components.EmptyState
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Riwayat putar lengkap (bertimestamp), dikelompokkan per hari:
 * Hari ini / Kemarin / tanggal. Desain modern dengan kartu kaca dan ringkasan aktivitas.
 */
@Composable
fun HistoryScreen(
    events: List<PlayEvent>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onClear: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var isClearing by remember { mutableStateOf(false) }

    val handleClear = {
        if (!isClearing && events.isNotEmpty()) {
            scope.launch {
                isClearing = true
                delay(240)
                onClear()
                isClearing = false
            }
        }
    }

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
            .background(colors.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = colors.onSurface)
            }
            Text("Riwayat putar", fontSize = 18.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Spacer(Modifier.weight(1f))
            if (events.isNotEmpty()) {
                IconButton(onClick = { handleClear() }) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = "Hapus riwayat",
                        tint = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = groups.isEmpty() || isClearing,
            transitionSpec = {
                (fadeIn(tween(280)) + scaleIn(spring(dampingRatio = 0.78f, stiffness = 280f), initialScale = 0.92f))
                    .togetherWith(fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f))
            },
            label = "historyEmptyTransition",
        ) { isEmpty ->
            if (isEmpty) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.History, null, tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(32.dp))
                        }
                        Text("Belum ada riwayat putar", color = colors.onSurfaceVariantSummary, fontSize = 14.sp)
                    }
                }
            } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header badge ringkasan total lagu
                item(key = "history-summary") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Headphones, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${events.size} pemutaran tercatat",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                    }
                }

                groups.forEach { (label, items) ->
                    item(key = "h-section-$label") {
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }

                    item(key = "h-group-$label") {
                        val shape = RoundedCornerShape(20.dp)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colors.surfaceContainer)
                                .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape),
                        ) {
                            items.forEachIndexed { index, (event, time) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressClickable(onClick = { onPlay(items.map { it.first.song }, index) })
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Artwork(event.song.thumbnail, 46.dp, corner = 12.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            event.song.title,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            event.song.artist,
                                            fontSize = 12.5.sp,
                                            color = colors.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceContainerHigh)
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            time,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                if (index < items.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 14.dp),
                                        thickness = 0.5.dp,
                                        color = colors.onSurface.copy(alpha = 0.06f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}


