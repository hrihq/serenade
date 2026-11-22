package com.serenade.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sesi akun YouTube via Web Login / Cookies resmi YouTube Music.
 */
object YouTubeSession {
    private const val KEY_ACCESS = "yt_access_token"
    private const val KEY_REFRESH = "yt_refresh_token"
    private const val KEY_COOKIES = "yt_cookies"
    private const val KEY_NAME = "yt_account_name"
    private const val KEY_PHOTO = "yt_account_photo"
    private const val KEY_EMAIL = "yt_account_email"

    data class State(
        val accessToken: String? = null,
        val refreshToken: String? = null,
        val cookies: String? = null,
        val accountName: String = "",
        val accountPhoto: String = "",
        val accountEmail: String = "",
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    val isLoggedIn: Boolean get() = !_state.value.accessToken.isNullOrBlank() || !_state.value.cookies.isNullOrBlank()

    fun load(context: Context) {
        val p = context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
        _state.value = State(
            accessToken = p.getString(KEY_ACCESS, null),
            refreshToken = p.getString(KEY_REFRESH, null),
            cookies = p.getString(KEY_COOKIES, null),
            accountName = p.getString(KEY_NAME, "").orEmpty(),
            accountPhoto = p.getString(KEY_PHOTO, "").orEmpty(),
            accountEmail = p.getString(KEY_EMAIL, "").orEmpty(),
        )
    }

    fun saveTokens(context: Context, access: String, refresh: String?) {
        val p = context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
        p.edit().putString(KEY_ACCESS, access).apply()
        if (refresh != null) p.edit().putString(KEY_REFRESH, refresh).apply()
        _state.value = _state.value.copy(accessToken = access, refreshToken = refresh ?: _state.value.refreshToken)
    }

    fun saveCookies(context: Context, cookies: String, name: String = "Akun YouTube Music") {
        val p = context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
        p.edit().putString(KEY_COOKIES, cookies).putString(KEY_NAME, name).apply()
        _state.value = _state.value.copy(cookies = cookies, accountName = name)
    }

    suspend fun saveAccountFromCookies(context: Context, cookies: String) {
        saveCookies(context, cookies)
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://music.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Cookie", cookies)
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                conn.setRequestProperty("X-YouTube-Client-Name", "67")
                conn.setRequestProperty("X-YouTube-Client-Version", "1.20260707.12.00")
                conn.doOutput = true
                conn.outputStream.use { it.write("{}".toByteArray()) }
                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    val name = json.optJSONObject("header")
                        ?.optJSONObject("activeAccountHeaderRenderer")
                        ?.optJSONObject("accountName")
                        ?.optJSONArray("runs")
                        ?.optJSONObject(0)
                        ?.optString("text")
                    if (!name.isNullOrBlank()) {
                        saveAccount(context, name, "")
                    }
                }
            }
        }
    }

    fun saveAccount(context: Context, name: String, photo: String, email: String = "") {
        context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
            .edit().putString(KEY_NAME, name).putString(KEY_PHOTO, photo).putString(KEY_EMAIL, email).apply()
        _state.value = _state.value.copy(accountName = name, accountPhoto = photo, accountEmail = email)
    }

    fun clear(context: Context) {
        context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE).edit().clear().apply()
        _state.value = State()
    }

    fun authHeader(): String? = _state.value.accessToken?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
    fun cookieHeader(): String? = _state.value.cookies?.takeIf { it.isNotBlank() }
}
