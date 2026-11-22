package com.serenade.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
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
import com.serenade.app.data.PlaylistShare
import kotlinx.coroutines.launch
import com.serenade.app.ui.features.onboarding.OnboardingScreen
import com.serenade.app.ui.navigation.AppShell
import com.serenade.app.ui.theme.LiquidTheme
import com.serenade.app.ui.theme.ThemeState

class MainActivity : ComponentActivity() {

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        val app = application as? SerenadeApp ?: return
        val uriStr = uri.toString()
        val decoded = PlaylistShare.decode(uriStr)
        if (decoded != null) {
            val (name, songs) = decoded
            app.library.importSharedPlaylist(name, songs)
            Toast.makeText(this, "Playlist \"$name\" (${songs.size} lagu) berhasil diimpor!", Toast.LENGTH_SHORT).show()
            return
        }
        if (uriStr.contains("/together") || uri.host == "together") {
            val room = uri.getQueryParameter("room") ?: uri.lastPathSegment
            if (!room.isNullOrBlank()) {
                val cleanRoom = room.trim().uppercase()
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                    val user = app.social.togetherState.value.username.ifBlank { app.social.state.value.name }.ifBlank { "Tamu" }
                    val ok = app.social.joinListenTogetherRoom(user, cleanRoom)
                    if (ok) {
                        Toast.makeText(this@MainActivity, "Bergabung ke ruang $cleanRoom", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)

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

            var onboarded by rememberSaveable { mutableStateOf(prefs.getBoolean("onboarded", false)) }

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
