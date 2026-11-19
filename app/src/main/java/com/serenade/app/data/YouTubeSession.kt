package com.serenade.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest

/**
 * Sesi akun YouTube (opsional). Login lewat WebView menangkap cookie
 * music.youtube.com; InnerTube memakai cookie + SAPISIDHASH untuk request
 * terautentikasi. Tanpa login, semua katalog tetap bisa diputar.
 */
object YouTubeSession {
    private const val KEY_COOKIE = "yt_cookie"

    private val _cookie = MutableStateFlow<String?>(null)
    val cookie: StateFlow<String?> = _cookie

    var sapisid: String? = null
        private set

    val isLoggedIn: Boolean get() = !_cookie.value.isNullOrBlank() && sapisid != null

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
        val c = prefs.getString(KEY_COOKIE, null)
        _cookie.value = c
        sapisid = extractSapisid(c)
    }

    fun save(context: Context, cookie: String) {
        val sap = extractSapisid(cookie)
        context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
            .edit().putString(KEY_COOKIE, cookie).apply()
        sapisid = sap
        _cookie.value = cookie
    }

    fun clear(context: Context) {
        context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
            .edit().remove(KEY_COOKIE).apply()
        sapisid = null
        _cookie.value = null
    }

    private fun extractSapisid(cookie: String?): String? {
        if (cookie.isNullOrBlank()) return null
        for (name in listOf("SAPISID", "__Secure-3PAPISID")) {
            val m = Regex("(?:^|;\\s*)$name=([^;]+)").find(cookie)
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    /** Header Authorization SAPISIDHASH untuk request terautentikasi. */
    fun authHeader(origin: String): String? {
        val sap = sapisid ?: return null
        val ts = System.currentTimeMillis() / 1000
        val input = "$ts $sap $origin"
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hash"
    }
}