package com.serenade.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
 * Dynamic Island Miuix Liquid Glass yang mengapung di bagian atas layar.
 * Saat musik diputar, ia tampil sebagai kapsul melayang yang dapat diperbesar
 * untuk mengontrol pemutaran (skip, prev, play/pause, seek) atau ditepuk untuk
 * membuka layar pemutar penuh.
 */
@Composable
fun DynamicIslandPlayer(
    song: Song,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenFullPlayer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var isExpanded by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    // Wave visualizer animation for compact mode
    val infiniteTransition = rememberInfiniteTransition(label = "islandWave")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "w1",
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0.8f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
        label = "w2",
    )
    val wave3 by infiniteTransition.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(320, easing = LinearEasing), RepeatMode.Reverse),
        label = "w3",
    )

    Box(
        modifier = modifier
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .alpha((1f - (abs(dragX) / 300f) - (abs(dragY) / 140f)).coerceIn(0f, 1f))
            .pointerInput(song.videoId) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (!isDismissing) {
                            dragX += dragAmount.x
                            dragY = (dragY + dragAmount.y).coerceAtMost(20f)
                        }
                    },
                    onDragEnd = {
                        if (!isDismissing && (dragY < -32f || abs(dragX) > 90f)) {
                            isDismissing = true
                            scope.launch {
                                val targetX = if (dragX > 0) 450f else if (dragX < 0) -450f else 0f
                                val targetY = if (dragY < -20f) -260f else 0f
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
        Box(
            modifier = Modifier
                .widthIn(max = if (isExpanded) 370.dp else 240.dp)
                .fillMaxWidth(if (isExpanded) 0.94f else 0.65f)
                .shadow(
                    elevation = if (isExpanded) 24.dp else 16.dp,
                    shape = RoundedCornerShape(if (isExpanded) 28.dp else 50.dp),
                    ambientColor = Color.Black.copy(alpha = 0.85f),
                    spotColor = Color.Black.copy(alpha = 0.85f),
                )
                .clip(RoundedCornerShape(if (isExpanded) 28.dp else 50.dp))
                .background(Color(0xFF13111A).copy(alpha = 0.94f))
                .border(1.2.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(if (isExpanded) 28.dp else 50.dp))
                .animateContentSize(spring(dampingRatio = 0.74f, stiffness = 300f))
                .clickable {
                    if (!isExpanded) isExpanded = true
                }
                .padding(if (isExpanded) 16.dp else 6.dp),
        ) {
            if (!isExpanded) {
                // ── COMPACT DYNAMIC ISLAND PILL ──
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                    ) {
                        Artwork(url = song.thumbnail, size = 34.dp, corner = 17.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artist,
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Mini Audio Wave Bars
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Box(
                            Modifier
                                .width(2.5.dp)
                                .height((12 * (if (isPlaying) wave1 else 0.3f)).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(1.dp))
                                .background(colors.primary),
                        )
                        Box(
                            Modifier
                                .width(2.5.dp)
                                .height((14 * (if (isPlaying) wave2 else 0.5f)).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(1.dp))
                                .background(colors.primary),
                        )
                        Box(
                            Modifier
                                .width(2.5.dp)
                                .height((10 * (if (isPlaying) wave3 else 0.3f)).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(1.dp))
                                .background(colors.primary),
                        )
                    }

                    // Mini Play/Pause button
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            } else {
                // ── EXPANDED DYNAMIC ISLAND CONTROLLER ──
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Top Info Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(
                            url = song.thumbnail,
                            size = 48.dp,
                            corner = 14.dp,
                            modifier = Modifier.clickable(onClick = onOpenFullPlayer),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f).clickable(onClick = onOpenFullPlayer),
                        ) {
                            Text(
                                text = song.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artist,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.70f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { isExpanded = false },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Ciutkan",
                                tint = Color.White.copy(alpha = 0.75f),
                            )
                        }
                    }

                    // Progress Bar
                    val durSec = (durationMs / 1000).coerceAtLeast(1)
                    val posSec = (positionMs / 1000).coerceIn(0, durSec)
                    var draggingPos by remember { mutableFloatStateOf(-1f) }
                    val currentRatio = if (draggingPos >= 0f) draggingPos else posSec.toFloat() / durSec.toFloat()

                    Column(Modifier.fillMaxWidth()) {
                        Slider(
                            value = currentRatio.coerceIn(0f, 1f),
                            onValueChange = { draggingPos = it },
                            onValueChangeFinished = {
                                if (draggingPos >= 0f) {
                                    val targetMs = (draggingPos * durationMs).toLong()
                                    onSeek(targetMs)
                                    draggingPos = -1f
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = colors.primary,
                                activeTrackColor = colors.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                            ),
                            modifier = Modifier.fillMaxWidth().height(20.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatSeconds(posSec),
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.60f),
                            )
                            Text(
                                text = formatSeconds(durSec),
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.60f),
                            )
                        }
                    }

                    // Playback Controls Row
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrev) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Sebelumnya",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda" else "Putar",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        IconButton(onClick = onNext) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Berikutnya",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatSeconds(sec: Long): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%d:%02d", m, s)
}
