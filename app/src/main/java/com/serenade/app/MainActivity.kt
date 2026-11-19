package com.serenade.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.serenade.app.data.YouTubeSession
import com.serenade.app.ui.features.onboarding.GoogleLoginScreen
import com.serenade.app.ui.features.onboarding.OnboardingScreen
import com.serenade.app.ui.navigation.AppShell
import com.serenade.app.ui.theme.LiquidTheme
import com.serenade.app.ui.theme.ThemeState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as SerenadeApp
        val prefs = getSharedPreferences("serenade_settings", MODE_PRIVATE)
        val themeState = ThemeState(prefs)

        setContent {
            val dark = themeState.dark ?: isSystemInDarkTheme()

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
            var showLogin by rememberSaveable { mutableStateOf(false) }

            AnimatedContent(
                targetState = themeState.accent to themeState.dark,
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
                label = "theme",
            ) { (accent, darkTheme) ->
                LiquidTheme(accentColor = accent, darkTheme = darkTheme) {
                    when {
                        !onboarded && showLogin -> GoogleLoginScreen(
                            onBack = { showLogin = false },
                            onSuccess = { cookie ->
                                YouTubeSession.save(this@MainActivity, cookie)
                                prefs.edit().putBoolean("onboarded", true).apply()
                                showLogin = false
                                onboarded = true
                            },
                        )
                        !onboarded -> OnboardingScreen(
                            onContinue = {
                                prefs.edit().putBoolean("onboarded", true).apply()
                                onboarded = true
                            },
                            onGoogle = { showLogin = true },
                        )
                        else -> AppShell(app = app, themeState = themeState)
                    }
                }
            }
        }
    }
}