package com.serenade.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.serenade.app.ui.features.onboarding.OnboardingScreen
import com.serenade.app.ui.navigation.AppShell
import com.serenade.app.ui.theme.LiquidTheme
import com.serenade.app.ui.theme.ThemeState
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as SerenadeApp
        val prefs = getSharedPreferences("serenade_settings", MODE_PRIVATE)
        val themeState = ThemeState(prefs)

        setContent {
            val dark = themeState.dark ?: isSystemInDarkTheme()
            // Layar buka: ikon aplikasi muncul halus lalu memudar ke konten.
            var splash by rememberSaveable { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(850)
                splash = false
            }
            Box(Modifier.fillMaxSize()) {

            // Edge-to-edge EKSPLISIT mengikuti tema aplikasi, bukan tema sistem.
            // Default enableEdgeToEdge() memilih scrim berdasarkan mode sistem:
            // sistem gelap + app terang → bar atas tampak gelap. Ini memperbaikinya.
            SideEffect {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            var onboarded by rememberSaveable { mutableStateOf(prefs.getBoolean("onboarded", false)) }

            // Tanpa AnimatedContent di sini: ganti tema TIDAK boleh membangun
            // ulang pohon komposisi (dulu bikin app keluar sendiri saat ganti
            // mode tampilan). LiquidTheme meneruskan warna baru in-place.
            LiquidTheme(accentColor = themeState.accent, darkTheme = themeState.dark) {
                when {
                    !onboarded -> OnboardingScreen(
                        onContinue = {
                            prefs.edit().putBoolean("onboarded", true).apply()
                            onboarded = true
                        },
                    )
                    else -> AppShell(app = app, themeState = themeState)
                }
            }
                AnimatedVisibility(
                    visible = splash,
                    enter = scaleIn(tween(420), initialScale = 0.8f) + fadeIn(tween(300)),
                    exit = fadeOut(tween(300)) + scaleOut(tween(300), targetScale = 0.92f),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        val pulse = rememberInfiniteTransition(label = "splashPulse")
                        val pulseScale by pulse.animateFloat(
                            initialValue = 0.94f,
                            targetValue = 1.08f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "pulseScale",
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_splash_static),
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier
                                .size(120.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                },
                        )
                    }
                }
            }
        }
    }
}