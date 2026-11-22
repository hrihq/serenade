package com.serenade.app.ui.features.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sparkles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.ui.components.AnimatedBackdrop
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Halaman awal install dinamis:
 * - Halo ripple gelombang musik mengalir terus (dynamic continuous breathing rings)
 * - Badge icon bergoyang halus dengan visualizer mikro
 * - Fitur utama dinamis (Listen Together, Share Playlist, Bebas Iklan)
 * - Transisi masuk bertingkat (staggered entrance).
 */
@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
) {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        stage = 1
        delay(140)
        stage = 2
        delay(140)
        stage = 3
    }

    val primaryColor = MiuixTheme.colorScheme.primary

    // Continuous dynamic pulse & halo animations
    val infiniteTransition = rememberInfiniteTransition(label = "onboardingPulse")
    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "p1",
    )
    val pulse1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "p1A",
    )
    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(tween(3200, delayMillis = 600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "p2",
    )
    val pulse2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(3200, delayMillis = 600, easing = LinearEasing), RepeatMode.Restart),
        label = "p2A",
    )

    // Waveform micro equalizer heights
    val waveA by infiniteTransition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "wA")
    val waveB by infiniteTransition.animateFloat(0.85f, 0.25f, infiniteRepeatable(tween(540), RepeatMode.Reverse), label = "wB")
    val waveC by infiniteTransition.animateFloat(0.30f, 0.90f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "wC")

    val badgeScale by animateFloatAsState(
        targetValue = if (stage >= 1) 1f else 0.5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "badge",
    )
    val textAlpha by animateFloatAsState(if (stage >= 2) 1f else 0f, label = "text")
    val textShift by animateFloatAsState(
        targetValue = if (stage >= 2) 0f else 24f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "textShift",
    )
    val cardsAlpha by animateFloatAsState(if (stage >= 3) 1f else 0f, label = "cards")
    val cardsShift by animateFloatAsState(
        targetValue = if (stage >= 3) 0f else 32f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cardsShift",
    )

    Box(Modifier.fillMaxSize()) {
        AnimatedBackdrop(tabIndex = 0)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.8f))

            // ── Dynamic Centerpiece: Glowing Badge + Ripple Rings ──
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Expanding ripple rings
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primaryColor.copy(alpha = pulse2Alpha),
                        radius = (size.minDimension / 2.3f) * pulse2,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = pulse1Alpha),
                        radius = (size.minDimension / 2.3f) * pulse1,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }

                // Core music badge
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .scale(badgeScale)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MiuixTheme.colorScheme.primary,
                                    MiuixTheme.colorScheme.secondaryContainer,
                                ),
                            ),
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                        // Live mini audio bar
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(10.dp),
                        ) {
                            Box(Modifier.width(2.5.dp).height((10 * waveA).dp).clip(CircleShape).background(Color.White))
                            Box(Modifier.width(2.5.dp).height((10 * waveB).dp).clip(CircleShape).background(Color.White))
                            Box(Modifier.width(2.5.dp).height((10 * waveC).dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // ── Title & Tagline ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha
                    translationY = textShift
                },
            ) {
                Text(
                    text = "Serenade",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Musik tanpa batas, mengalir tenang bersama teman.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Spacer(Modifier.height(28.dp))

            // ── Dynamic Feature Pills ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardsAlpha
                        translationY = cardsShift
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DynamicFeatureRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Katalog Lengkap & Bebas Iklan",
                    subtitle = "Jutaan lagu YouTube Music & Spotify langsung siap putar",
                )
                DynamicFeatureRow(
                    icon = Icons.Rounded.Groups,
                    title = "Listen Together Real-Time",
                    subtitle = "Dengarkan musik sinkron bersama teman dalam satu ruang",
                )
                DynamicFeatureRow(
                    icon = Icons.Rounded.Share,
                    title = "Bagikan Playlist Instan",
                    subtitle = "Kirim & buka playlist teman hanya dengan satu link",
                )
            }

            Spacer(Modifier.weight(1f))

            // ── Start Button ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardsAlpha
                        translationY = cardsShift
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MiuixTheme.colorScheme.primary,
                        contentColor = MiuixTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Mulai Mendengarkan", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "Tanpa akun • 100% Gratis • Tanpa Iklan",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                )
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun DynamicFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainer.copy(alpha = 0.85f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariantSummary,
                lineHeight = 16.sp,
            )
        }
    }
}
