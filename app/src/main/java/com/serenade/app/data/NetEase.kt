package com.serenade.app.data

import android.content.Context
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Klien NetEase Cloud Music (music.163.com) — sumber FLAC/hi-res.
 * Port protokol eapi dari Music163Api-Go (XiaoMengXinX):
 *   payload = path-36cd479b6b5-{json}-36cd479b6b5-{md5}
 *   params  = AES-128-ECB(payload, key "e82ckenh8dichen8") hex kapital
 *   POST https://music.163.com/eapi/<path> body params=...
 *
 * FLAC/hi-res butuh cookie MUSIC_U akun VIP (di-set lewat Pengaturan).
 * Tanpa cookie: pencarian tetap jalan, stream turun ke kualitas standar.
 * videoId lagu NetEase di aplikasi ini: "ne:<id>".
 */
object NetEase {

    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val MARKER = "36cd479b6b5"
    private const val UA =
        "NeteaseMusic/9.3.40.1753206443(164);Dalvik/2.1.0 (Linux; U; Android 9; MIX 2 MIUI/V12.0.1.0.PDECNXM)"
    // Token anonim bawaan Music163Api-Go (dipakai bila tanpa MUSIC_U).
    private const val MUSIC_A =
        "4ee5f776c9ed1e4d5f031b09e084c6cb333e43ee4a841afeebbef9bbf4b7e4152b51ff20ecb9e8ee9e89ab23044cf50d1609e4781e805e73a138419e5583bc7fd1e5933c52368d9127ba9ce4e2f233bf5a77ba40ea6045ae1fc612ead95d7b0e0edf70a74334194e1a190979f5fc12e9968c3666a981495b33a649814e309366"

    private lateinit var prefs: android.content.SharedPreferences
    private var deviceId: String = ""

    private val urlCache = LruCache<String, Pair<ResolvedStream, Long>>(64)
    private const val CACHE_TTL_MS = 20 * 60 * 1000L

    fun init(context: Context) {
        prefs = context.getSharedPreferences("serenade_netease", Context.MODE_PRIVATE)
        deviceId = prefs.getString("deviceId", null) ?: run {
            val chars = "0123456789abcdef"
            val id = (1..32).map { chars.random() }.joinToString("")
            prefs.edit().putString("deviceId", id).apply()
            id
        }
    }

    fun musicU(): String = prefs.getString("music_u", "").orEmpty()

    fun setMusicU(value: String) {
        var v = value.trim()
        // Terima tempelan cookie utuh ("MUSIC_U=xxx; os=pc; …") maupun nilai saja.
        if (v.contains("MUSIC_U=")) v = v.substringAfter("MUSIC_U=").substringBefore(";").trim()
        prefs.edit().putString("music_u", v).apply()
        urlCache.evictAll()
    }

    fun hasCookie(): Boolean = musicU().isNotBlank()

    // ── Pencarian ──────────────────────────────────────────────────────────

    suspend fun searchSongs(query: String, limit: Int = 30): List<Song> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("s", query)
            .put("offset", 0)
            .put("limit", limit)
        val resp = eapi("/api/v1/search/song/get", body)
        val songs = resp.optJSONObject("result")?.optJSONArray("songs") ?: JSONArray()
        val out = ArrayList<Song>()
        val ids = ArrayList<Long>()
        for (i in 0 until songs.length()) {
            val s = songs.optJSONObject(i) ?: continue
            val id = s.optLong("id")
            if (id == 0L) continue
            val artists = s.optJSONArray("artists")
            val artist = (0 until (artists?.length() ?: 0))
                .mapNotNull { artists?.optJSONObject(it)?.optString("name") }
                .filter { it.isNotBlank() }
                .joinToString(", ")
            out.add(
                Song(
                    videoId = "ne:$id",
                    title = s.optString("name"),
                    artist = artist.ifBlank { "Unknown" },
                    album = s.optJSONObject("album")?.optString("name").orEmpty(),
                    durationSec = (s.optLong("duration") / 1000).toInt(),
                ),
            )
            ids.add(id)
        }
        // Artwork dari song/detail (satu request batch).
        if (ids.isNotEmpty()) {
            runCatching {
                val c = JSONArray()
                ids.forEach { c.put(JSONObject().put("id", it)) }
                val detail = eapi("/api/v3/song/detail", JSONObject().put("c", c.toString()))
                val ds = detail.optJSONArray("songs") ?: JSONArray()
                val pics = HashMap<String, String>()
                for (i in 0 until ds.length()) {
                    val d = ds.optJSONObject(i) ?: continue
                    val pic = d.optJSONObject("al")?.optString("picUrl").orEmpty()
                    if (pic.isNotBlank()) pics["ne:${d.optLong("id")}"] = pic
                }
                out.forEachIndexed { i, s ->
                    pics[s.videoId]?.let { out[i] = s.copy(thumbnail = it) }
                }
            }
        }
        out
    }

    // ── Resolusi URL stream (FLAC bila VIP) ───────────────────────────────

    suspend fun resolve(id: String): ResolvedStream {
        urlCache.get(id)?.let { (stream, at) ->
            if (System.currentTimeMillis() - at < CACHE_TTL_MS) return stream
        }
        val stream = withContext(Dispatchers.IO) {
            var lastErr = "Tidak ada URL stream"
            for (level in listOf("hires", "lossless", "higher", "standard")) {
                val body = JSONObject()
                    .put("encodeType", "mp3")
                    .put("ids", JSONArray().put(id).toString())
                    .put("level", level)
                val resp = runCatching { eapi("/api/song/enhance/player/url/v1", body) }.getOrNull()
                val d = resp?.optJSONArray("data")?.optJSONObject(0)
                val url = d?.optString("url").orEmpty()
                if (d != null && url.isNotBlank() && url != "null") {
                    val type = d.optString("type").lowercase()
                    val mime = when {
                        type.contains("flac") -> "audio/flac"
                        type.contains("mp3") -> "audio/mpeg"
                        type.contains("aac") -> "audio/mp4"
                        else -> "audio/mpeg"
                    }
                    return@withContext ResolvedStream(
                        url = url,
                        mimeType = mime,
                        bitrate = d.optInt("br") / 1000,
                        durationSec = 0,
                    )
                }
                lastErr = "Level $level tidak tersedia (butuh VIP?)"
            }
            throw IllegalStateException(lastErr)
        }
        urlCache.put(id, stream to System.currentTimeMillis())
        return stream
    }

    // ── Protokol eapi ──────────────────────────────────────────────────────

    private fun eapi(path: String, payload: JSONObject): JSONObject {
        val json = payload.toString()
        val digest = md5Hex("nobody${path}use${json}md5forencrypt")
        val text = "$path-$MARKER-$json-$MARKER-$digest"
        val params = aesEcbHex(text)
        val url = "https://music.163.com/eapi" + path.removePrefix("/api")
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Cookie", buildCookie())
            conn.outputStream.use { it.write("params=$params".toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text2 = (if (code >= 400) conn.errorStream else conn.inputStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299 || text2.isBlank() || text2.trimStart().startsWith("<")) {
                throw IllegalStateException("NetEase menolak request (HTTP $code)")
            }
            val obj = JSONObject(text2)
            if (obj.optInt("code", 200) != 200) {
                throw IllegalStateException("NetEase error ${obj.optInt("code")}")
            }
            return obj
        } finally {
            conn.disconnect()
        }
    }

    private fun buildCookie(): String {
        val pairs = LinkedHashMap<String, String>()
        pairs["deviceId"] = deviceId
        pairs["appver"] = "9.3.40"
        pairs["buildver"] = (System.currentTimeMillis() / 1000).toString()
        pairs["resolution"] = "1920x1080"
        pairs["os"] = "Android"
        val u = musicU()
        if (u.isNotBlank()) pairs["MUSIC_U"] = u else pairs["MUSIC_A"] = MUSIC_A
        return pairs.entries.joinToString("; ") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8").replace("+", "%20")}"
        }
    }

    private fun md5Hex(s: String): String {
        val d = MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun aesEcbHex(text: String): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(EAPI_KEY.toByteArray(Charsets.UTF_8), "AES"))
        val enc = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return enc.joinToString("") { "%02X".format(it) }
    }
}
