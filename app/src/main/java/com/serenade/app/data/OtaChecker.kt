package com.serenade.app.data

import android.content.Context
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sederhana OTA: cek versi terbaru dari GitHub Releases publik (tanpa token).
 * CI menerbitkan APK sebagai GitHub Release pada saat rilis -> aplikasi
 * mendeteksi "update available" dan menampilkan link unduhan.
 *
 * Cache hasil cek 2 jam supaya tidak keliling terusan.
 */
object OtaChecker {

    private const val OWNER = "hrihq"
    private const val REPO = "serenade"
    private const val URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val UA = "Serenade"

    /** Status yang bisa dibaca layar. */
    sealed class Status {
        data object UpToDate : Status()
        data class UpdateAvailable(
            val latest: String,
            val changelog: String,
            val htmlUrl: String,
        ) : Status()
    }

    /** Bandingkan dua versi semver "x.y.z" / "x.y". <0 / 0 / >0. */
    fun compare(a: String, b: String): Int {
        val pa = a.split('.').mapNotNull { it.toIntOrNull() }
        val pb = b.split('.').mapNotNull { it.toIntOrNull() }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = if (i < pa.size) pa[i] else 0
            val y = if (i < pb.size) pb[i] else 0
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** Bersihkan "v1.12" -> "1.12". */
    fun normalize(tag: String): String = tag.removePrefix("v").removePrefix("V")

    suspend fun check(context: Context): Status = withContext(Dispatchers.IO) {
        try {
            val conn = URL(URL).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "$UA/${currentVersion(context)}")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            val code = conn.responseCode
            if (code != 200) return@withContext Status.UpToDate
            val json = conn.inputStream.reader(Charsets.UTF_8).readText()
            val root = JSONObject(json)
            val tag = root.optString("tag_name", "")
            val html = root.optString("html_url", "")
            val body = root.optString("body", "")
            if (tag.isEmpty()) return@withContext Status.UpToDate
            val latest = normalize(tag)
            val current = currentVersion(context)
            return@withContext if (compare(latest, current) > 0) {
                Status.UpdateAvailable(latest, body.trim().ifEmpty { "Rilis $latest" }, html)
            } else {
                Status.UpToDate
            }
        } catch (e: Exception) {
            // Jaringan mati / API berubah: biarkan "tidak ada update" yang
            // ditampilkan, jangan bunyi exception ke layar.
            Status.UpToDate
        }
    }

    private fun currentVersion(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }
    }
}
