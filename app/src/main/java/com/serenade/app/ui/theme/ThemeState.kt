package com.serenade.app.ui.theme

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Status tema (warna aksen + mode gelap) yang bertahan di SharedPreferences.
 *
 * [dark] bernilai null berarti mengikuti sistem.
 */
class ThemeState(
    private val prefs: SharedPreferences,
    private val onThemeChanged: () -> Unit = {},
) {

    var accent by mutableStateOf(
        LiquidAccentColor.fromId(prefs.getString(KEY_ACCENT, null)),
    )
        private set

    var customColor by mutableStateOf<Long?>(
        if (prefs.contains(KEY_CUSTOM_COLOR)) prefs.getLong(KEY_CUSTOM_COLOR, 0L) else null,
    )
        private set

    var dark by mutableStateOf(
        when (prefs.getString(KEY_DARK, "system")) {
            "dark" -> true
            "light" -> false
            else -> null
        },
    )
        private set

    /** Path gambar background pilihan pengguna; kosong = backdrop bawaan. */
    var bgImage by mutableStateOf(prefs.getString(KEY_BG, "").orEmpty())
        private set

    /** Toggle Spotify Wrapped theme mode. */
    var spotifyWrapped by mutableStateOf(
        prefs.getBoolean(KEY_SPOTIFY_WRAPPED, false)
    )
        private set

    fun selectBgImage(path: String) {
        bgImage = path
        prefs.edit().putString(KEY_BG, path).apply()
        onThemeChanged()
    }

    fun selectAccent(value: LiquidAccentColor) {
        accent = value
        prefs.edit().putString(KEY_ACCENT, value.name).apply()
        onThemeChanged()
    }

    fun selectCustomColor(value: Long) {
        customColor = value
        prefs.edit().putLong(KEY_CUSTOM_COLOR, value).apply()
        selectAccent(LiquidAccentColor.Custom)
    }

    fun selectDark(value: Boolean?) {
        dark = value
        prefs.edit().putString(KEY_DARK, if (value == null) "system" else if (value) "dark" else "light").apply()
        onThemeChanged()
    }

    companion object {
        const val KEY_ACCENT = "accent"
        const val KEY_CUSTOM_COLOR = "custom_color"
        const val KEY_DARK = "dark"
        const val KEY_BG = "bg_image"
        const val KEY_SPOTIFY_WRAPPED = "spotify_wrapped"
    }
}
