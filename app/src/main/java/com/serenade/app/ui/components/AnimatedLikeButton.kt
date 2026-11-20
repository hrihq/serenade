package com.serenade.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tombol favorit beranimasi: scale pop saat di-like, cincin mengembang
 * + partikel kecil memancar, warna transisi halus. Tidak kaku.
 */
@Composable
fun AnimatedLikeButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 26.dp,
    songKey: Any? = null,
) {
    val primary = MiuixTheme.colorScheme.primary
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Animasi DI-RESET tiap lagu berubah (remember(songKey)) dan hanya dipicu oleh
    // ketukan pengguna, bukan oleh perubahan state. Dengan begitu hati tidak pernah
    // tertinggal dalam keadaan membesar saat lagu diganti cepat.
    val burst = remember(songKey) { Animatable(0f) }
    val scale = remember(songKey) { Animatable(1f) }

    LaunchedEffect(songKey) {
        // Jaga-jaga: pastikan nilai dasar saat pindah lagu.
        scale.snapTo(1f)
        burst.snapTo(0f)
    }

    val tint by animateColorAsState(
        targetValue = if (isFavorite) primary else variant,
        animationSpec = tween(250),
        label = "likeTint",
    )

    Box(
        modifier = modifier
            .size(iconSize + 22.dp)
            .clip(CircleShape)
            .clickable {
                val becomingFavorite = !isFavorite
                onClick()
                if (becomingFavorite) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        try {
                            launch {
                                burst.snapTo(0f)
                                burst.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                            }
                            scale.animateTo(1.35f, spring(dampingRatio = 0.4f, stiffness = 900f))
                            scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f))
                        } finally {
                            // Dibatalkan (ganti lagu / ketuk cepat) → kembalikan ke dasar.
                            scale.snapTo(1f)
                            burst.snapTo(0f)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val p = burst.value
            if (p > 0f && p < 1f) {
                val r = iconSize.toPx() / 2 + p * 16.dp.toPx()
                drawCircle(
                    color = primary.copy(alpha = (1f - p) * 0.6f),
                    radius = r,
                    style = Stroke(width = (2.dp.toPx() * (1f - p)).coerceAtLeast(0.5f)),
                )
                for (i in 0 until 6) {
                    val a = Math.toRadians((i * 60).toDouble())
                    val cx = center.x + cos(a).toFloat() * (r + 3.dp.toPx())
                    val cy = center.y + sin(a).toFloat() * (r + 3.dp.toPx())
                    drawCircle(
                        color = primary.copy(alpha = (1f - p) * 0.8f),
                        radius = 2.dp.toPx() * (1f - p) + 0.5f,
                        center = Offset(cx, cy),
                    )
                }
            }
        }
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorit",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}