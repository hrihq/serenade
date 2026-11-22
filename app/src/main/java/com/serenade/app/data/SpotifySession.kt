package com.serenade.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pengelola sesi integrasi Spotify via OAuth & Web Login Session (sp_dc).
 */
object SpotifySession {
    private const val PREFS_NAME = "serenade_spotify_session"
    private const val KEY_ACCESS_TOKEN = "spotify_access_token"
    private const val KEY_SP_DC = "spotify_sp_dc"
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
        isConnected = p.getBoolean(KEY_CONNECTED, false) && (!accessToken.isNullOrBlank() || !p.getString(KEY_SP_DC, null).isNullOrBlank())
    }

    fun saveSession(context: Context, token: String, name: String? = null, spDc: String? = null) {
        accessToken = token.trim()
        userName = name?.trim() ?: "Pengguna Spotify"
        isConnected = true

        prefs(context).edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_USER_NAME, userName)
            .putString(KEY_SP_DC, spDc)
            .putBoolean(KEY_CONNECTED, true)
            .apply()
    }

    suspend fun loginWithSpDc(context: Context, spDc: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://open.spotify.com/get_access_token?reason=transport&productType=web_player")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Cookie", "sp_dc=$spDc")
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000

            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(text)
                val token = json.optString("accessToken")
                if (token.isNotBlank()) {
                    var displayName = "Pengguna Spotify"
                    runCatching {
                        val meUrl = URL("https://api.spotify.com/v1/me")
                        val meConn = meUrl.openConnection() as HttpURLConnection
                        meConn.setRequestProperty("Authorization", "Bearer $token")
                        if (meConn.responseCode in 200..299) {
                            val meJson = JSONObject(meConn.inputStream.bufferedReader().use { it.readText() })
                            val dn = meJson.optString("display_name")
                            if (dn.isNotBlank()) displayName = dn
                        }
                    }
                    saveSession(context, token, displayName, spDc)
                    return@withContext true
                }
            }
            false
        }.getOrDefault(false)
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
