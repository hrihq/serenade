package com.glasstune.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import com.glasstune.app.ui.navigation.AppShell
import com.glasstune.app.ui.theme.LiquidTheme
import com.glasstune.app.ui.theme.ThemeState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as GlassTuneApp
        val themeState = ThemeState(getSharedPreferences("glasstune_settings", MODE_PRIVATE))

        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { }
            LaunchedEffect(Unit) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            AnimatedContent(
                targetState = themeState.accent to themeState.dark,
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
                label = "theme",
            ) { (accent, dark) ->
                LiquidTheme(accentColor = accent, darkTheme = dark) {
                    AppShell(app = app, themeState = themeState)
                }
            }
        }
    }
}