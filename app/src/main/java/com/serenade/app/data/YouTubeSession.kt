package com.serenade.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Sesi akun YouTube via OAuth device-flow TV (tanpa WebView — Google
 * memblokir login WebView). Token dipakai sebagai Bearer di InnerTube.
 */
object YouTubeSession {
    private const val KEY_ACCESS = "yt_access_token"
    private const val KEY_REFRESH = "yt_refresh_token"
    private const val KEY_NAME = "yt_account_name"
    private const val KEY_PHOTO = "yt_account_photo"
    private const val KEY_EMAIL = "yt_account_email"

    data class State(
        val accessToken: String? = null,
        val refreshToken: String? = null,
        val accountName: String = "",
        val accountPhoto: String = "",
        val accountEmail: String = "",
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    val isLoggedIn: Boolean get() = !_state.value.accessToken.isNullOrBlank()

    fun load(context: Context) {
        val p = context.getSharedPreferences("serenade_session", Context.MODE_PRIVATE)
        _state.value = State(
            accessToken = p.getString(KEY_ACCESS, null),
            refreshToken = p.getString(KEY_REFRESH, null),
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
}