package com.serenade.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animasi api menyala dinamis (Procedural Canvas Fire Animation).
 * Menghasilkan visual kobaran api nyata dengan percikan bara (embers),
 * lidah api bergoyang, dan gradien warna panas multi-layer.
 */
@Composable
fun RealisticFireAnimation(
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
) {
    val transition = rememberInfiniteTransition(label = "realFire")

    val phase1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase1",
    )
    val phase2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "phase2",
    )
    val emberProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "emberProg",
    )

    // Precomputed deterministic ember seeds
    val embers = remember {
        List(18) {
            val rand = Random(it * 31 + 7)
            Triple(rand.nextFloat(), rand.nextFloat(), rand.nextFloat())
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            // 1. Ambient Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFF5E00).copy(alpha = 0.35f),
                        Color(0xFFE52200).copy(alpha = 0.15f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.65f),
                    radius = w * 0.55f,
                ),
            )

            // 2. Outer Deep Red Fire Tongue
            val outerPath = Path().apply {
                moveTo(w * 0.22f, h * 0.88f)
                val tipX = w * 0.5f + sin(phase1) * (w * 0.08f)
                val tipY = h * 0.12f + sin(phase2) * (h * 0.05f)
                quadraticTo(w * 0.10f + sin(phase2) * (w * 0.06f), h * 0.52f, tipX, tipY)
                quadraticTo(w * 0.90f - sin(phase1) * (w * 0.06f), h * 0.52f, w * 0.78f, h * 0.88f)
                close()
            }
            drawPath(
                path = outerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE62E00), Color(0xFFFF5100), Color(0xFFFF8800)),
                    startY = 0f,
                    endY = h,
                ),
            )

            // 3. Middle Blazing Orange Flame
            val midPath = Path().apply {
                moveTo(w * 0.28f, h * 0.88f)
                val tipX = w * 0.52f - sin(phase2) * (w * 0.07f)
                val tipY = h * 0.24f + sin(phase1) * (h * 0.04f)
                quadraticTo(w * 0.18f - sin(phase1) * (w * 0.04f), h * 0.58f, tipX, tipY)
                quadraticTo(w * 0.82f + sin(phase2) * (w * 0.04f), h * 0.58f, w * 0.72f, h * 0.88f)
                close()
            }
            drawPath(
                path = midPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFF7B00), Color(0xFFFFA600), Color(0xFFFFCC00)),
                    startY = h * 0.15f,
                    endY = h * 0.9f,
                ),
            )

            // 4. Inner White-Yellow Core
            val corePath = Path().apply {
                moveTo(w * 0.36f, h * 0.88f)
                val tipX = w * 0.50f + sin(phase1 * 1.5f) * (w * 0.04f)
                val tipY = h * 0.45f + sin(phase2 * 1.5f) * (h * 0.03f)
                quadraticTo(w * 0.28f, h * 0.70f, tipX, tipY)
                quadraticTo(w * 0.72f, h * 0.70f, w * 0.64f, h * 0.88f)
                close()
            }
            drawPath(
                path = corePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFF7C2), Color(0xFFFFE066), Color(0xFFFF9900)),
                    startY = h * 0.4f,
                    endY = h * 0.9f,
                ),
            )

            // 5. Floating Sparks & Embers
            embers.forEach { (seedX, seedSpeed, seedSize) ->
                val progress = (emberProgress * (0.8f + seedSpeed * 0.6f) + seedX) % 1f
                val emberY = h * (0.85f - progress * 0.95f)
                val emberX = w * (0.5f + (seedX - 0.5f) * 0.6f + sin(phase1 + progress * 4f) * 0.15f)
                val emberAlpha = (1f - progress).coerceIn(0f, 1f)
                val emberRadius = (1.5f + seedSize * 2f).coerceAtLeast(1f)

                if (emberY > 0) {
                    drawCircle(
                        color = Color(0xFFFFD54F).copy(alpha = emberAlpha),
                        radius = emberRadius,
                        center = Offset(emberX, emberY),
                    )
                }
            }
        }
    }
}
