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
    // APK dipublikasikan di release repo situs (serenade-modern.apk / serenade-legacy.apk).
    private const val REPO = "serenade-site"
    private const val URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val UA = "Serenade"

    /** Status yang bisa dibaca layar. */
    sealed class Status {
        data object UpToDate : Status()
        data class UpdateAvailable(
            val latest: String,
            val changelog: String,
            val htmlUrl: String,
            val apkUrl: String,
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
            val apk = pickApk(root.optJSONArray("assets"))
            val html = root.optString("html_url", "")
            val body = root.optString("body", "")
            if (tag.isEmpty()) return@withContext Status.UpToDate
            val latest = normalize(tag)
            val current = currentVersion(context)
            return@withContext if (compare(latest, current) > 0) {
                Status.UpdateAvailable(latest, body.trim().ifEmpty { "Rilis $latest" }, html, apk.ifEmpty { html })
            } else {
                Status.UpToDate
            }
        } catch (e: Exception) {
            // Jaringan mati / API berubah: biarkan "tidak ada update" yang
            // ditampilkan, jangan bunyi exception ke layar.
            Status.UpToDate
        }
    }

    /**
     * Pilih berkas APK yang cocok dengan perangkat: varian kaca untuk Android 13+,
     * varian solid untuk 10–12. Jatuh ke APK pertama bila nama tak dikenal.
     */
    /**
     * Cek otomatis untuk notifikasi: maksimal sekali per 24 jam dan hanya
     * memberitahukan satu kali per versi. Dipanggil saat aplikasi dibuka.
     */
    suspend fun autoCheck(context: Context): Status {
        val prefs = context.getSharedPreferences("ota", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("lastCheck", 0L) < 24L * 60 * 60 * 1000) return Status.UpToDate
        prefs.edit().putLong("lastCheck", now).apply()
        val s = check(context)
        if (s is Status.UpdateAvailable) {
            if (prefs.getString("notified", "") == s.latest) return Status.UpToDate
            prefs.edit().putString("notified", s.latest).apply()
        }
        return s
    }

    /**
     * Catatan rilis versi yang sedang terpasang — dipakai popup "apa baru"
     * saat pengguna membuka aplikasi setelah memperbarui.
     */
    suspend fun currentReleaseNotes(context: Context): String = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://api.github.com/repos/$OWNER/$REPO/releases/tags/v${currentVersion(context)}").openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "$UA/${currentVersion(context)}")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) return@withContext ""
            JSONObject(conn.inputStream.reader(Charsets.UTF_8).readText()).optString("body", "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun pickApk(assets: org.json.JSONArray?): String {
        if (assets == null) return ""
        // Varian build menentukan berkas: pemasang legacy tidak pernah diarahkan
        // ke APK modern (dan sebaliknya).
        val wanted = if (com.serenade.app.BuildConfig.FLAVOR == "legacy") {
            "serenade-legacy.apk"
        } else {
            "serenade-modern.apk"
        }
        var first = ""
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name", "")
            val url = a.optString("browser_download_url", "")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            if (first.isEmpty()) first = url
            if (name.equals(wanted, ignoreCase = true)) return url
        }
        return first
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
