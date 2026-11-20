package com.serenade.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.R
import kotlinx.coroutines.launch

/**
 * Splash premium Serenade — timeline 2300ms, 4 scene:
 *  0–500ms   : latar fade-in, logo opacity 0→1 + scale 92%→100%
 *  500–1200ms: napas halus pada logo (scale 100%→103.5%→100%)
 *  1200–1800ms: tulisan SERENADE fade-in + naik halus di bawah logo
 *  1800–2300ms: tahan sebentar, lalu fade-out seluruh splash ke konten
 *
 * Logo asli dipakai apa adanya (ic_splash_static), tanpa redesain.
 * Palet hitam/putih/abu, tanpa gradien/neon/3D.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val easeOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val easeInOut = FastOutSlowInEasing

    val bgAlpha = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.92f) }
    val textAlpha = remember { Animatable(0f) }
    val textRise = remember { Animatable(1f) } // 1 = turun 14dp, 0 = posisi final
    val overlayAlpha = remember { Animatable(1f) }

    val density = LocalDensity.current
    val risePx = with(density) { 14.dp.toPx() }

    LaunchedEffect(Unit) {
        // ── Scene 1 (0–500ms) ──
        launch { bgAlpha.animateTo(1f, tween(400, easing = easeInOut)) }
        launch { logoAlpha.animateTo(1f, tween(500, easing = easeInOut)) }
        logoScale.animateTo(1f, tween(500, easing = easeOut))

        // ── Scene 2 (500–1200ms): napas halus, tanpa gerakan berlebih ──
        logoScale.animateTo(1.035f, tween(350, easing = easeInOut))
        logoScale.animateTo(1f, tween(350, easing = easeInOut))

        // ── Scene 3 (1200–1800ms): brand reveal ──
        launch { textRise.animateTo(0f, tween(600, easing = easeOut)) }
        textAlpha.animateTo(1f, tween(600, easing = easeInOut))

        // ── Scene 4 (1800–2300ms): fade transisi ke halaman utama ──
        overlayAlpha.animateTo(0f, tween(500, easing = easeInOut))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(Color.Black.copy(alpha = bgAlpha.value)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = (-16).dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_splash_static),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    },
            )
            Spacer(Modifier.height(30.dp))
            Text(
                text = "SERENADE",
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 21.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 7.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textRise.value * risePx
                },
            )
        }
    }
}
