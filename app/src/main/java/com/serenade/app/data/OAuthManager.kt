package com.serenade.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Pengelola alur OAuth untuk YouTube Music (Google TV Device Flow)
 * dan Spotify OAuth integration.
 */
object OAuthManager {
    // Client ID & Secret Google TV resmi yang umum dipakai aplikasi open source YouTube
    private const val YT_CLIENT_ID = "861556708454-d6t44gm8vqda9790126tqsk66ib10e5s.apps.googleusercontent.com"
    private const val YT_CLIENT_SECRET = "SxgGsHPgCuezAOcwLbj5HzLq"
    private const val YT_SCOPE = "http://gdata.youtube.com https://www.googleapis.com/auth/youtube"

    // Spotify client configuration
    const val SPOTIFY_CLIENT_ID = "230a1f534d7647bfbe5ff6b4b9b940cf"
    const val SPOTIFY_REDIRECT_URI = "serenade://spotify-callback"

    data class YtDeviceCode(
        val deviceCode: String,
        val userCode: String,
        val verificationUrl: String,
        val intervalSeconds: Long,
        val expiresInSeconds: Long,
    )

    suspend fun requestYouTubeDeviceCode(): YtDeviceCode? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://oauth2.googleapis.com/device/code")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000

            val postData = "client_id=" + URLEncoder.encode(YT_CLIENT_ID, "UTF-8") +
                "&scope=" + URLEncoder.encode(YT_SCOPE, "UTF-8")

            OutputStreamWriter(conn.outputStream).use { it.write(postData) }

            if (conn.responseCode in 200..299) {
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                YtDeviceCode(
                    deviceCode = json.getString("device_code"),
                    userCode = json.getString("user_code"),
                    verificationUrl = json.optString("verification_url", "https://www.google.com/device"),
                    intervalSeconds = json.optLong("interval", 5L).coerceAtLeast(3L),
                    expiresInSeconds = json.optLong("expires_in", 900L),
                )
            } else null
        }.getOrNull()
    }

    suspend fun pollYouTubeDeviceToken(
        context: Context,
        deviceCode: String,
        intervalSeconds: Long,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val timeoutMs = 15 * 60 * 1000L // 15 menit

        while (System.currentTimeMillis() - startTime < timeoutMs) {
            delay(intervalSeconds * 1000L)
            try {
                val url = URL("https://oauth2.googleapis.com/token")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.connectTimeout = 8_000
                conn.readTimeout = 8_000

                val postData = "client_id=" + URLEncoder.encode(YT_CLIENT_ID, "UTF-8") +
                    "&client_secret=" + URLEncoder.encode(YT_CLIENT_SECRET, "UTF-8") +
                    "&code=" + URLEncoder.encode(deviceCode, "UTF-8") +
                    "&grant_type=" + URLEncoder.encode("http://oauth.net/grant_type/device/1.0", "UTF-8")

                OutputStreamWriter(conn.outputStream).use { it.write(postData) }

                val code = conn.responseCode
                if (code in 200..299) {
                    val json = JSONObject(conn.inputStream.bufferedReader().readText())
                    val access = json.getString("access_token")
                    val refresh = json.optString("refresh_token").takeIf { it.isNotBlank() }
                    YouTubeSession.saveTokens(context, access, refresh)

                    // Fetch user info bila memungkinkan
                    runCatching {
                        val userConn = URL("https://www.googleapis.com/oauth2/v2/userinfo").openConnection() as HttpURLConnection
                        userConn.setRequestProperty("Authorization", "Bearer $access")
                        if (userConn.responseCode in 200..299) {
                            val userJson = JSONObject(userConn.inputStream.bufferedReader().readText())
                            val name = userJson.optString("name", "Akun YouTube")
                            val picture = userJson.optString("picture", "")
                            val email = userJson.optString("email", "")
                            YouTubeSession.saveAccount(context, name, picture, email)
                        }
                    }

                    onSuccess(access)
                    return@withContext
                } else {
                    val errJson = JSONObject(conn.errorStream?.bufferedReader()?.readText().orEmpty())
                    val err = errJson.optString("error", "")
                    if (err == "authorization_pending") {
                        // User belum masukkan kode di browser, lanjut polling
                        continue
                    } else if (err == "slow_down") {
                        delay(2000L)
                        continue
                    } else {
                        onError(errJson.optString("error_description", "Autentikasi ditolak"))
                        return@withContext
                    }
                }
            } catch (e: Exception) {
                // Network glitch saat polling, lanjutkan
            }
        }
        onError("Waktu verifikasi habis")
    }

    fun openBrowserUrl(context: Context, urlString: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
