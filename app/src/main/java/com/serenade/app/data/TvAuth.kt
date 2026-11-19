package com.serenade.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * OAuth 2.0 device authorization grant untuk YouTube (flow TV, seperti
 * SmartTube). Pengguna memasukkan kode di youtube.com/activate dari browser
 * mana pun — tidak ada password di app, tidak ada WebView yang diblokir Google.
 *
 * Endpoint & client TV publik (bukan kredensial aplikasi kita).
 */
object TvAuth {
    private const val CLIENT_ID =
        "861556708454-d6dlm3lh05idd8npek18k6be8ba3oc68.apps.googleusercontent.com"
    private const val CLIENT_SECRET = "SboVhoG9s0rNafixCSGGKXAT"
    private const val SCOPE =
        "http://gdata.youtube.com https://www.googleapis.com/auth/youtube-paid-content"
    private const val GRANT_DEVICE = "http://oauth.net/grant_type/device/1.0"

    data class DeviceCode(
        val deviceCode: String,
        val userCode: String,
        val expiresInSec: Int,
        val intervalSec: Int,
    )

    data class Tokens(val accessToken: String, val refreshToken: String?)

    private suspend fun formPost(url: String, fields: Map<String, String>): JSONObject =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 20_000
                conn.readTimeout = 30_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                val body = fields.entries.joinToString("&") { (k, v) ->
                    "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
                JSONObject(text)
            } finally {
                conn.disconnect()
            }
        }

    /** Langkah 1: minta kode perangkat + kode pengguna. */
    suspend fun requestCode(): DeviceCode {
        val r = formPost(
            "https://www.youtube.com/o/oauth2/device/code",
            mapOf("client_id" to CLIENT_ID, "scope" to SCOPE),
        )
        val userCode = r.optString("user_code")
        if (userCode.isBlank()) throw IllegalStateException(r.optString("error", "Gagal meminta kode"))
        return DeviceCode(
            deviceCode = r.optString("device_code"),
            userCode = userCode,
            expiresInSec = r.optInt("expires_in", 1800),
            intervalSec = r.optInt("interval", 5).coerceAtLeast(3),
        )
    }

    /**
     * Langkah 2: poll token. Return null selama pengguna belum menyelesaikan
     * aktivasi ("authorization_pending"); lempar error bila ditolak/kedaluwarsa.
     */
    suspend fun pollToken(deviceCode: String): Tokens? {
        val r = formPost(
            "https://www.youtube.com/o/oauth2/token",
            mapOf(
                "code" to deviceCode,
                "client_id" to CLIENT_ID,
                "client_secret" to CLIENT_SECRET,
                "grant_type" to GRANT_DEVICE,
            ),
        )
        val access = r.optString("access_token")
        if (access.isNotBlank()) return Tokens(access, r.optString("refresh_token").ifBlank { null })
        val err = r.optString("error")
        if (err == "authorization_pending" || err == "slow_down") return null
        throw IllegalStateException(err.ifBlank { "Login gagal" })
    }

    /** Refresh access token dari refresh token tersimpan. */
    suspend fun refresh(refreshToken: String): Tokens {
        val r = formPost(
            "https://www.youtube.com/o/oauth2/token",
            mapOf(
                "refresh_token" to refreshToken,
                "client_id" to CLIENT_ID,
                "client_secret" to CLIENT_SECRET,
                "grant_type" to "refresh_token",
            ),
        )
        val access = r.optString("access_token")
        if (access.isBlank()) throw IllegalStateException(r.optString("error", "Refresh gagal"))
        return Tokens(access, r.optString("refresh_token").ifBlank { refreshToken })
    }

    /** Nama + foto akun aktif (best effort, untuk tampilan Pengaturan). */
    suspend fun accountInfo(accessToken: String): Pair<String, String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL("https://www.youtube.com/youtubei/v1/account/account_menu?prettyPrint=false")
                .openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 20_000
                conn.readTimeout = 30_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.setRequestProperty("X-YouTube-Client-Name", "7")
                conn.setRequestProperty("X-YouTube-Client-Version", "7.20260707.07.00")
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko)")
                val body = JSONObject().put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject()
                            .put("clientName", "TVHTML5")
                            .put("clientVersion", "7.20260707.07.00")
                            .put("hl", "en"),
                    ),
                )
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                if (conn.responseCode !in 200..299) return@runCatching "" to ""
                val r = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                var name = ""
                var photo = ""
                fun walk(v: Any?) {
                    when (v) {
                        is JSONObject -> {
                            v.optJSONObject("activeAccountHeaderRenderer")?.let { h ->
                                name = h.optJSONObject("accountName")?.let { n ->
                                    n.optString("simpleText").ifBlank {
                                        val runs = n.optJSONArray("runs")
                                        if (runs != null && runs.length() > 0) runs.optJSONObject(0)?.optString("text").orEmpty() else ""
                                    }
                                }.orEmpty()
                                val thumbs = h.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                                if (thumbs != null && thumbs.length() > 0) {
                                    photo = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
                                }
                            }
                            for (k in v.keys()) walk(v.opt(k))
                        }
                        is org.json.JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
                    }
                }
                walk(r)
                name to photo
            } finally {
                conn.disconnect()
            }
        }.getOrDefault("" to "")
    }
}