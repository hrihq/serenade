package com.serenade.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Pengelola sesi integrasi Spotify via OAuth.
 */
object SpotifySession {
    private const val PREFS_NAME = "serenade_spotify_session"
    private const val KEY_ACCESS_TOKEN = "spotify_access_token"
    private const val KEY_REFRESH_TOKEN = "spotify_refresh_token"
    private const val KEY_USER_NAME = "spotify_user_name"
    private const val KEY_CONNECTED = "spotify_connected"

    var accessToken: String? = null
        private set
    var userName: String? = null
        private set
    var isConnected: Boolean = false
        private set

    fun load(context: Context) {
        val p = prefs(context)
        accessToken = p.getString(KEY_ACCESS_TOKEN, null)
        userName = p.getString(KEY_USER_NAME, null)
        isConnected = p.getBoolean(KEY_CONNECTED, false) && !accessToken.isNullOrBlank()
    }

    fun saveSession(context: Context, token: String, name: String? = null, refresh: String? = null) {
        accessToken = token.trim()
        userName = name?.trim() ?: "Pengguna Spotify"
        isConnected = true

        prefs(context).edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_USER_NAME, userName)
            .putString(KEY_REFRESH_TOKEN, refresh)
            .putBoolean(KEY_CONNECTED, true)
            .apply()
    }

    fun disconnect(context: Context) {
        accessToken = null
        userName = null
        isConnected = false
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
