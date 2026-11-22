package com.serenade.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Klien InnerTube YouTube Music (client WEB_REMIX, tanpa login).
 *
 * Parameter client diverifikasi live 2026-11: search/browse/next works dengan
 * clientVersion ini. Untuk STREAM, jangan pakai endpoint player di sini —
 * YouTube sekarang mengembalikan format SABR/cipher; resolusi stream lewat
 * [StreamResolver] (NewPipeExtractor) yang menangani decipher + n-transform.
 */
object InnerTube {
    private const val BASE = "https://music.youtube.com/youtubei/v1"
    private const val CLIENT_VERSION = "1.20260707.12.00"
    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    // Filter "Songs" untuk search (protobuf params standar YouTube Music).
    private const val PARAMS_SONGS = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="
    // Filter "Community Playlists" untuk search playlist publik pengguna lain.
    private const val PARAMS_PLAYLISTS = "Eg-KAQwIABAAGAAgACgBMABqChAJEAcQAxAEEAU="

    private fun context(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", CLIENT_VERSION)
            .put("hl", "en")
            .put("gl", "US"),
    )

    private suspend fun post(endpoint: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            // Bila request dengan Bearer token gagal/kosong (token ditolak server),
            // jatuh kembali ke request tanpa login supaya katalog tetap hidup.
            for (useAuth in listOf(true, false)) {
                val auth = if (useAuth) YouTubeSession.authHeader() else null
                if (useAuth && auth == null) continue
                // Satu retry otomatis: server InnerTube kadang tidak merespons.
                for (attempt in 0..1) {
                    val conn = URL("$BASE/$endpoint?prettyPrint=false").openConnection() as HttpURLConnection
                    try {
                        conn.requestMethod = "POST"
                        conn.connectTimeout = 15_000
                        conn.readTimeout = 25_000
                        conn.doOutput = true
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.setRequestProperty("Accept-Encoding", "gzip")
                        conn.setRequestProperty("User-Agent", UA)
                        conn.setRequestProperty("X-YouTube-Client-Name", "67")
                        conn.setRequestProperty("X-YouTube-Client-Version", CLIENT_VERSION)
                        conn.setRequestProperty("Origin", "https://music.youtube.com")
                        conn.setRequestProperty("Referer", "https://music.youtube.com/")
                        val cookie = YouTubeSession.cookieHeader()
                        if (cookie != null) {
                            conn.setRequestProperty("Cookie", cookie)
                        }
                        if (auth != null) {
                            conn.setRequestProperty("Authorization", auth)
                            conn.setRequestProperty("X-Goog-AuthUser", "0")
                        }
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                        val code = conn.responseCode
                        val raw = if (code >= 400) conn.errorStream else conn.inputStream
                        val stream = if (raw != null && conn.contentEncoding == "gzip") {
                            java.util.zip.GZIPInputStream(raw)
                        } else {
                            raw
                        }
                        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                        if (code !in 200..299) throw IllegalStateException("InnerTube $endpoint HTTP $code")
                        // PENTING: JSONObject("") di Android = NPE getClass() on null.
                        if (text.isBlank()) throw IllegalStateException("InnerTube $endpoint: respons kosong")
                        return@withContext JSONObject(text)
                    } catch (e: java.io.IOException) {
                        lastError = e
                        if (attempt == 0) kotlinx.coroutines.delay(400)
                    } catch (e: IllegalStateException) {
                        lastError = e
                        break // HTTP error / respons kosong → coba mode auth lain
                    } catch (e: org.json.JSONException) {
                        lastError = e
                        break
                    } finally {
                        conn.disconnect()
                    }
                }
            }
            throw lastError ?: IllegalStateException("InnerTube $endpoint gagal")
        }

    // ── Pencarian lagu ──────────────────────────────────────────────────────

    suspend fun searchSongs(query: String): List<Song> {
        val body = JSONObject()
            .put("context", context())
            .put("query", query)
            .put("params", PARAMS_SONGS)
        val r = post("search", body)
        val out = ArrayList<Song>()
        for (item in r.findAll("musicResponsiveListItemRenderer")) {
            parseSong(item)?.let { out.add(it) }
        }
        return out.distinctBy { it.videoId }
    }

    suspend fun searchPlaylists(query: String): List<PlaylistRef> {
        val body = JSONObject()
            .put("context", context())
            .put("query", query)
            .put("params", PARAMS_PLAYLISTS)
        val r = post("search", body)
        val out = ArrayList<PlaylistRef>()
        for (item in r.findAll("musicResponsiveListItemRenderer")) {
            parsePlaylistListItem(item)?.let { out.add(it) }
        }
        for (item in r.findAll("musicTwoRowItemRenderer")) {
            parsePlaylistRef(item)?.let { out.add(it) }
        }
        return out.distinctBy { it.browseId }
    }

    // ── Beranda (tanpa login: rak "Song mixes" + playlist komunitas) ────────

    suspend fun home(): HomeFeed {
        val body = JSONObject().put("context", context()).put("browseId", "FEmusic_home")
        val r = post("browse", body)
        val shelves = ArrayList<HomeShelf>()
        for (carousel in r.findAll("musicCarouselShelfRenderer") + r.findAll("musicImmersiveCarouselShelfRenderer")) {
            val title = carousel.optJSONObject("header")
                ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                ?.optJSONObject("title")?.runsText() ?: continue
            val songs = ArrayList<Song>()
            val playlists = ArrayList<PlaylistRef>()
            for (c in carousel.optJSONArray("contents").orEmpty()) {
                val obj = c as? JSONObject ?: continue
                obj.optJSONObject("musicResponsiveListItemRenderer")?.let { parseSong(it)?.let(songs::add) }
                obj.optJSONObject("musicTwoRowItemRenderer")?.let { parsePlaylistRef(it)?.let(playlists::add) }
            }
            if (songs.isNotEmpty() || playlists.isNotEmpty()) {
                shelves.add(HomeShelf(title, songs.distinctBy { it.videoId }, playlists))
            }
        }
        for (shelf in r.findAll("musicShelfRenderer")) {
            val title = shelf.optJSONObject("title")?.runsText() ?: continue
            val songs = ArrayList<Song>()
            for (c in shelf.optJSONArray("contents").orEmpty()) {
                (c as? JSONObject)?.optJSONObject("musicResponsiveListItemRenderer")
                    ?.let { parseSong(it)?.let(songs::add) }
            }
            if (songs.isNotEmpty()) shelves.add(HomeShelf(title, songs.distinctBy { it.videoId }))
        }
        return HomeFeed(shelves)
    }

    // ── Playlist / album ────────────────────────────────────────────────────

    suspend fun playlist(browseId: String): PlaylistDetail {
        val body = JSONObject().put("context", context()).put("browseId", browseId)
        val r = post("browse", body)
        var title = ""
        var subtitle = ""
        var thumb = ""
        for (hdr in r.findAll("musicDetailHeaderRenderer") + r.findAll("musicEditablePlaylistDetailHeaderRenderer")) {
            val h = hdr.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer") ?: hdr
            title = h.optJSONObject("title")?.runsText() ?: title
            subtitle = h.optJSONObject("subtitle")?.runsText() ?: subtitle
            thumb = h.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")?.bestThumbnail() ?: thumb
        }
        val songs = ArrayList<Song>()
        for (item in r.findAll("musicResponsiveListItemRenderer")) {
            parseSong(item)?.let { songs.add(it) }
        }
        return PlaylistDetail(title.ifBlank { "Playlist" }, subtitle, thumb, songs.distinctBy { it.videoId })
    }

    // ── Radio / autoplay (antrian "RDAMVM" dari sebuah lagu) ────────────────

    suspend fun radio(videoId: String): List<Song> {
        val body = JSONObject()
            .put("context", context())
            .put("videoId", videoId)
            .put("playlistId", "RDAMVM$videoId")
            .put("isAudioOnly", true)
        val r = post("next", body)
        val out = ArrayList<Song>()
        for (item in r.findAll("playlistPanelVideoRenderer")) {
            val vid = item.optString("videoId")
            if (vid.isBlank()) continue
            val title = item.optJSONObject("title")?.runsText() ?: continue
            val byline = item.optJSONObject("longBylineText")?.runsText() ?: ""
            val artist = byline.split("•").firstOrNull()?.trim().orEmpty()
            val duration = parseDuration(item.optJSONObject("lengthText")?.runsText() ?: "")
            val thumb = item.optJSONObject("thumbnail")?.bestThumbnail() ?: ""
            out.add(Song(vid, title, artist, "", duration, thumb))
        }
        return out.distinctBy { it.videoId }
    }

    // ── Parser ──────────────────────────────────────────────────────────────

    private fun parseSong(item: JSONObject): Song? {
        val vid = item.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
            .ifBlank {
                item.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")
                    ?.optString("videoId").orEmpty()
            }
        if (vid.isBlank()) return null
        val cols = item.optJSONArray("flexColumns").orEmpty()
        val title = (cols.getOrNull(0) as? JSONObject)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")?.runsText() ?: return null
        val sub = (cols.getOrNull(1) as? JSONObject)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")?.runsText().orEmpty()
        // Subtitle biasanya "Artist • Album • 3:24" atau "Artist • 372M plays".
        val parts = sub.split("•").map { it.trim() }
        val artist = parts.firstOrNull().orEmpty()
        val album = parts.getOrNull(1)?.takeIf { parseDuration(it) == 0 && !it.contains("plays") && !it.contains("views") }.orEmpty()
        var duration = 0
        for (p in parts) { val d = parseDuration(p); if (d > 0) { duration = d; break } }
        if (duration == 0) {
            for (fc in item.optJSONArray("fixedColumns").orEmpty()) {
                val t = (fc as? JSONObject)?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                    ?.optJSONObject("text")?.runsText().orEmpty()
                val d = parseDuration(t)
                if (d > 0) { duration = d; break }
            }
        }
        val thumb = item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.bestThumbnail() ?: ""
        return Song(vid, title, artist, album, duration, thumb)
    }

    private fun parsePlaylistRef(item: JSONObject): PlaylistRef? {
        val browseId = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
            ?.optString("browseId").orEmpty()
        if (browseId.isBlank()) return null
        val title = item.optJSONObject("title")?.runsText() ?: return null
        val subtitle = item.optJSONObject("subtitle")?.runsText().orEmpty()
        val thumb = item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.bestThumbnail() ?: ""
        return PlaylistRef(browseId, title, subtitle, thumb)
    }

    private fun parsePlaylistListItem(item: JSONObject): PlaylistRef? {
        val cols = item.optJSONArray("flexColumns").orEmpty()
        val c0 = (cols.getOrNull(0) as? JSONObject)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
        val title = c0?.optJSONObject("text")?.runsText() ?: return null
        val c1 = (cols.getOrNull(1) as? JSONObject)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
        val subtitle = c1?.optJSONObject("text")?.runsText().orEmpty()
        val browseId = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            .ifBlank {
                c0.optJSONObject("text")?.optJSONArray("runs")?.optJSONObject(0)
                    ?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            }
        if (browseId.isBlank()) return null
        val thumb = item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.bestThumbnail() ?: ""
        return PlaylistRef(browseId, title, subtitle, thumb)
    }

    private fun parseDuration(text: String): Int {
        val parts = text.trim().split(":")
        if (parts.size !in 2..3) return 0
        var sec = 0
        for (p in parts) {
            val n = p.trim().toIntOrNull() ?: return 0
            sec = sec * 60 + n
        }
        return sec
    }

    // ── Util JSON ───────────────────────────────────────────────────────────

    private fun JSONObject.runsText(): String {
        val runs = optJSONArray("runs") ?: return optString("simpleText").cleanText()
        val sb = StringBuilder()
        for (i in 0 until runs.length()) sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        return sb.toString().cleanText()
    }

    /**
     * Buang emoji dari teks katalog YouTube (judul rak sering mengandung
     * emoji, mis. "Rain + Feels 🌧️🎶"). UI app hanya pakai ikon.
     */
    private fun String.cleanText(): String {
        val sb = StringBuilder()
        var i = 0
        while (i < length) {
            val cp = codePointAt(i)
            i += Character.charCount(cp)
            val emoji = cp in 0x1F000..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp in 0x2B00..0x2BFF ||
                cp in 0x2300..0x23FF ||
                cp in 0xFE00..0xFE0F ||
                cp in 0x1F1E6..0x1F1FF ||
                cp == 0x200D || cp == 0x20E3 ||
                cp == 0x00A9 || cp == 0x00AE || cp == 0x2122 || cp == 0x2139 ||
                cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299
            if (!emoji) sb.appendCodePoint(cp)
        }
        return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun JSONObject.bestThumbnail(): String {
        val arr = optJSONArray("thumbnails") ?: return ""
        var best = ""
        var bestW = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val w = t.optInt("width", 0)
            if (w >= bestW) { bestW = w; best = t.optString("url") }
        }
        // Naikkan resolusi thumbnail googleusercontent bila kecil.
        return best.replace(Regex("=w\\d+-h\\d+"), "=w300-h300")
    }

    /** Cari semua object dengan key [key] secara rekursif. */
    private fun JSONObject.findAll(key: String): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    v.optJSONObject(key)?.let { out.add(it) }
                    for (k in v.keys()) walk(v.opt(k))
                }
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
            }
        }
        walk(this)
        return out
    }

    private fun JSONArray?.orEmpty(): JSONArray = this ?: JSONArray()

    private operator fun JSONArray.iterator(): Iterator<Any?> = object : Iterator<Any?> {
        private var i = 0
        override fun hasNext(): Boolean = i < length()
        override fun next(): Any? = opt(i++)
    }

    private fun JSONArray.getOrNull(index: Int): Any? =
        if (index in 0 until length()) opt(index) else null
}