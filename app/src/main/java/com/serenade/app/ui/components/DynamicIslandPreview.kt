package com.serenade.app.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.Song
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Konten Dynamic Island liquid glass yang mengapung di bagian atas layar
 * saat lagu yang sedang diputar hampir selesai, memberi tahu lagu berikutnya.
 * Mendukung swipe gesture untuk dismiss (geser ke atas atau ke samping).
 */
@Composable
fun DynamicIslandContent(
    song: Song,
    secondsLeft: Int,
    onClick: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .alpha((1f - (abs(dragX) / 260f) - (abs(dragY) / 100f)).coerceIn(0f, 1f))
            .pointerInput(song.videoId) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (!isDismissing) {
                            dragX += dragAmount.x
                            dragY = (dragY + dragAmount.y).coerceAtMost(12f)
                        }
                    },
                    onDragEnd = {
                        if (!isDismissing && (dragY < -26f || abs(dragX) > 60f)) {
                            isDismissing = true
                            scope.launch {
                                val targetX = if (dragX > 0) 400f else if (dragX < 0) -400f else 0f
                                val targetY = if (dragY < -12f) -220f else 0f
                                launch {
                                    androidx.compose.animation.core.animate(
                                        initialValue = dragX,
                                        targetValue = targetX,
                                        animationSpec = tween(140),
                                    ) { v, _ -> dragX = v }
                                }
                                if (targetY != 0f) {
                                    launch {
                                        androidx.compose.animation.core.animate(
                                            initialValue = dragY,
                                            targetValue = targetY,
                                            animationSpec = tween(140),
                                        ) { v, _ -> dragY = v }
                                    }
                                }
                                kotlinx.coroutines.delay(140)
                                onDismiss()
                            }
                        } else if (!isDismissing) {
                            scope.launch {
                                launch {
                                    androidx.compose.animation.core.animate(
                                        initialValue = dragX,
                                        targetValue = 0f,
                                        animationSpec = tween(160),
                                    ) { v, _ -> dragX = v }
                                }
                                launch {
                                    androidx.compose.animation.core.animate(
                                        initialValue = dragY,
                                        targetValue = 0f,
                                        animationSpec = tween(160),
                                    ) { v, _ -> dragY = v }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (!isDismissing) {
                            dragX = 0f
                            dragY = 0f
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.92f)
                .height(56.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onClick)
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(url = song.thumbnail, size = 38.dp, corner = 13.dp)
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "BERIKUTNYA • ${secondsLeft}d",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    letterSpacing = 0.5.sp,
                )
                Text(
                    text = song.title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onSkip,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Lewati sekarang",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
