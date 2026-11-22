package com.serenade.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.serenade.app.ui.components.DynamicIslandOverlayService
import com.serenade.app.ui.features.onboarding.OnboardingScreen
import com.serenade.app.ui.navigation.AppShell
import com.serenade.app.ui.theme.LiquidTheme
import com.serenade.app.ui.theme.ThemeState

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        DynamicIslandOverlayService.stop(this)
    }

    override fun onStop() {
        super.onStop()
        val app = application as? SerenadeApp ?: return
        if (app.effects.systemIslandOverlay.value && app.engine.isPlaying.value) {
            DynamicIslandOverlayService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as SerenadeApp
        val prefs = getSharedPreferences("serenade_settings", MODE_PRIVATE)
        val themeState = ThemeState(prefs) { com.serenade.app.widget.WidgetUpdater.updateAll(this) }

        setContent {
            val dark = themeState.dark ?: isSystemInDarkTheme()

            // Edge-to-edge mengikuti tema aplikasi (bukan sistem) agar status bar tidak gelap saat light theme di OS dark.
            SideEffect {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            // Onboarding lama tidak lagi menahan pengguna; app langsung siap dipakai.
            var onboarded by rememberSaveable { mutableStateOf(true) }

            LiquidTheme(
                accentColor = themeState.accent,
                customColor = themeState.customColor,
                darkTheme = themeState.dark,
            ) {
                Box(Modifier.fillMaxSize().background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background)) {
                    if (!onboarded) OnboardingScreen(
                        onContinue = {
                            prefs.edit().putBoolean("onboarded", true).apply()
                            onboarded = true
                        },
                    )
                    else AppShell(app = app, themeState = themeState)
                }
            }
        }
    }
}
