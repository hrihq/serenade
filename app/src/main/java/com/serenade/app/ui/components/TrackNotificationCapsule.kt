package com.serenade.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
 * Kapsul notifikasi dinamis melayang di atas:
 * - Menggunakan liquid glass (Miuix refraction) di flavor modern, solid di legacy.
 * - Tampil saat ganti lagu (NowPlaying) dan preview lagu berikutnya (Upcoming).
 * - Swipe-to-dismiss interaktif (geser ke atas atau ke samping).
 */
@Composable
fun TrackNotificationCapsule(
    song: Song,
    isUpcoming: Boolean,
    secondsLeft: Int = 0,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    containerModifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    shuffle: Boolean = false,
    repeat: Int = 0,
    onTogglePlay: (() -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onToggleShuffle: (() -> Unit)? = null,
    onCycleRepeat: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    progress: Float? = null,
) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    // Wave visualizer mini untuk status memutar
    val infiniteTransition = rememberInfiniteTransition(label = "capsuleWave")
    val waveA by infiniteTransition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "cA")
    val waveB by infiniteTransition.animateFloat(0.85f, 0.25f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "cB")

    val defaultBg = Modifier
        .background(colors.surfaceContainerHighest.copy(alpha = 0.94f))
        .border(1.dp, colors.onSurface.copy(alpha = 0.12f), RoundedCornerShape(50))
    val effectiveBg = if (containerModifier != Modifier) containerModifier else defaultBg

    Box(
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(0.92f)
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .alpha((1f - (abs(dragX) / 260f) - (abs(dragY) / 100f)).coerceIn(0f, 1f))
            .clip(RoundedCornerShape(50))
            .then(effectiveBg)
            .clickable(onClick = onClick)
            .pointerInput(song.videoId + isUpcoming) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (!isDismissing) {
                            dragX += dragAmount.x
                            dragY = (dragY + dragAmount.y).coerceAtMost(10f)
                        }
                    },
                    onDragEnd = {
                        if (!isDismissing && (dragY < -24f || abs(dragX) > 60f)) {
                            isDismissing = true
                            scope.launch {
                                val targetX = if (dragX > 0) 420f else if (dragX < 0) -420f else 0f
                                val targetY = if (dragY < -10f) -240f else 0f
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
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(url = song.thumbnail, size = 36.dp, corner = 12.dp)
            Spacer(Modifier.width(9.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = if (isUpcoming) "BERIKUTNYA • ${secondsLeft}d" else "MEMUTAR SEKARANG",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        letterSpacing = 0.5.sp,
                    )
                    if (!isUpcoming) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(8.dp),
                        ) {
                            Box(Modifier.width(2.dp).height((8 * waveA).dp).clip(CircleShape).background(colors.primary))
                            Box(Modifier.width(2.dp).height((8 * waveB).dp).clip(CircleShape).background(colors.primary))
                        }
                    }
                }
                Spacer(Modifier.height(1.dp))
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

            if (isUpcoming) {
                // Preview lagu berikutnya: satu tombol lompat.
                if (onSkip != null || onNext != null) {
                    IconButton(
                        onClick = onSkip ?: onNext!!,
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
            } else {
                // Kontrol cepat: acak, sebelumnya, putar/jeda, berikutnya, ulangi.
                if (onToggleShuffle != null) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Acak",
                            tint = if (shuffle) colors.primary else colors.onSurfaceVariantSummary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                if (onPrevious != null) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Sebelumnya",
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (onTogglePlay != null) {
                    IconButton(onClick = onTogglePlay, modifier = Modifier.size(32.dp)) {
                        PlayPauseIcon(
                            isPlaying = isPlaying,
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (onNext != null) {
                    IconButton(onClick = onNext, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Berikutnya",
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (onCycleRepeat != null) {
                    IconButton(onClick = onCycleRepeat, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (repeat == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Ulangi",
                            tint = if (repeat > 0) colors.primary else colors.onSurfaceVariantSummary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
        if (progress != null && !isUpcoming) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 3.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.onSurfaceVariantSummary.copy(alpha = 0.18f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary),
                )
            }
        }
    }
}
