package com.serenade.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Impor playlist dari Spotify / YouTube Music / Apple Music (atau teks).
 *
 * Tanpa API resmi: halaman publik/embed dibaca, daftar lagu diambil,
 * lalu tiap lagu DICOCOKKAN ke katalog YouTube Music lewat pencarian
 * InnerTube (judul + artis → hasil teratas). Playlist dibuat lokal.
 * Syarat: playlist sumber harus PUBLIK.
 */
object PlaylistImport {

    data class ImportResult(val name: String, val songs: List<Song>, val total: Int)

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    suspend fun import(
        input: String,
        source: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ImportResult {
        require(input.isNotBlank()) { "Tempel link playlist atau daftar lagu dulu." }

        // Cek link playlist Serenade langsung
        val serenadeDecoded = PlaylistShare.decode(input)
        if (serenadeDecoded != null) {
            val (name, songs) = serenadeDecoded
            onProgress(songs.size, songs.size)
            return ImportResult(name, songs, songs.size)
        }

        val detected = when {
            input.contains("spotify.com", true) || input.contains("spotify.link", true) || input.contains("spotify.app.link", true) -> "spotify"
            input.contains("music.youtube.com", true) || input.contains("youtube.com/playlist", true) -> "ytm"
            input.contains("music.apple.com", true) -> "apple"
            else -> source
        }

        val (name, pairs) = when (detected) {
            "spotify" -> fetchSpotify(input)
            "ytm" -> fetchYouTubeMusic(input)
            "apple" -> fetchApple(input)
            else -> parseText(input)
        }
        if (pairs.isEmpty()) throw IllegalStateException("Tidak ada lagu terbaca dari sumber itu. Pastikan playlist publik.")

        // Cocokkan ke katalog YouTube Music (paralel terbatas, 4 sekaligus).
        val total = pairs.size
        var done = 0
        val songs = ArrayList<Song>()
        coroutineScope {
            pairs.chunked(4).forEach { chunk ->
                val results = chunk.map { (title, artist) ->
                    async {
                        val q = if (artist.isBlank()) title else "$title $artist"
                        runCatching { InnerTube.searchSongs(q) }.getOrDefault(emptyList()).firstOrNull()
                    }
                }.awaitAll()
                results.filterNotNull().forEach { s ->
                    if (songs.none { it.videoId == s.videoId }) songs.add(s)
                }
                done += chunk.size
                onProgress(done.coerceAtMost(total), total)
            }
        }
        if (songs.isEmpty()) throw IllegalStateException("Tidak ada lagu yang cocok di katalog YouTube Music.")
        return ImportResult(name, songs, total)
    }

    // ── Spotify: halaman embed publik (Next.js __NEXT_DATA__, format lama
    //    <script id="resource"> masih didukung sebagai fallback) ──
    private suspend fun fetchSpotify(input: String): Pair<String, List<Pair<String, String>>> {
        // Link pendek spotify.link / spotify.app.link → ikuti redirect dulu.
        val url = if (input.contains("spotify.link") || input.contains("spotify.app.link")) {
            resolveRedirect(input.trim())
        } else {
            input
        }
        val id = Regex("playlist[/:]([A-Za-z0-9]+)").find(url)?.groupValues?.get(1)
            ?: throw IllegalStateException("Link playlist Spotify tidak dikenali. Tempel link playlist (bukan lagu/album), atau pakai mode Teks.")
        val html = get("https://open.spotify.com/embed/playlist/$id")

        // Format baru: __NEXT_DATA__ → props.pageProps.state.data.entity
        val next = Regex("<script id=\"__NEXT_DATA__\" type=\"application/json\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
        if (next != null) {
            val root = JSONObject(next)
            val props = root.optJSONObject("props")?.optJSONObject("pageProps")
            if (props != null && props.optInt("status", 200) == 404) {
                throw IllegalStateException(
                    "Playlist tidak ditemukan atau TIDAK PUBLIK. Di Spotify: buka playlist → titik tiga → 'Jadikan publik', lalu impor lagi. Alternatif: salin daftar lagu ke mode Teks.",
                )
            }
            val entity = props?.optJSONObject("state")?.optJSONObject("data")?.optJSONObject("entity")
            if (entity != null) {
                val name = entity.optString("name", "Playlist Spotify")
                return name to pairsFromTrackList(entity.optJSONArray("trackList"))
            }
        }

        // Format lama: <script id="resource"> (di-escape HTML).
        val m = Regex("<script id=\"resource\" type=\"application/json\">([^<]+)</script>").find(html)
            ?: throw IllegalStateException("Playlist Spotify tidak bisa dibaca. Pastikan publik, atau pakai mode Teks.")
        val json = JSONObject(unescapeHtml(m.groupValues[1]))
        val name = json.optString("name", "Playlist Spotify")
        return name to pairsFromTrackList(json.optJSONArray("trackList"))
    }

    private fun pairsFromTrackList(tracks: JSONArray?): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>()
        if (tracks == null) return pairs
        for (i in 0 until tracks.length()) {
            val t = tracks.optJSONObject(i) ?: continue
            val title = t.optString("title").ifBlank { t.optString("name") }
            val artist = t.optString("subtitle").ifBlank {
                t.optJSONArray("artists")?.optJSONObject(0)?.optString("name").orEmpty()
            }
            if (title.isNotBlank()) pairs.add(title to artist)
        }
        return pairs.take(100)
    }

    /** Ikuti redirect manual (spotify.link → open.spotify.com/playlist/…). */
    private suspend fun resolveRedirect(start: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        var url = start
        repeat(5) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("User-Agent", UA)
                val code = conn.responseCode
                val loc = conn.getHeaderField("Location")
                if (code in 300..399 && !loc.isNullOrBlank()) {
                    url = if (loc.startsWith("http")) loc else URL(URL(url), loc).toString()
                } else {
                    return@withContext url
                }
            } finally {
                conn.disconnect()
            }
        }
        url
    }

    // ── YouTube Music: langsung InnerTube browse (paling andal) ──
    private suspend fun fetchYouTubeMusic(input: String): Pair<String, List<Pair<String, String>>> {
        val listId = Regex("list=([A-Za-z0-9_-]+)").find(input)?.groupValues?.get(1)
            ?: input.trim().takeIf { it.startsWith("PL") || it.startsWith("VL") || it.startsWith("RD") }
            ?: throw IllegalStateException("Link playlist YouTube Music tidak dikenali.")
        val browseId = if (listId.startsWith("VL")) listId else "VL$listId"
        val detail = InnerTube.playlist(browseId)
        if (detail.songs.isEmpty()) throw IllegalStateException("Playlist YouTube Music kosong / privat.")
        // Sudah berupa Song katalog — kembalikan sebagai pasangan judul/artis
        // agar jalur pencocokan seragam; hasil pencarian biasanya lagu yang sama.
        return detail.title to detail.songs.take(60).map { it.title to it.artist }
    }

    // ── Apple Music: halaman publik memuat serialized-server-data ──
    private suspend fun fetchApple(input: String): Pair<String, List<Pair<String, String>>> {
        val url = input.trim().let { if (it.startsWith("http")) it else "https://music.apple.com/$it" }
        val html = get(url)
        val m = Regex("<script[^>]*id=\"serialized-server-data\"[^>]*>([^<]+)</script>").find(html)
            ?: throw IllegalStateException("Playlist Apple Music tidak bisa dibaca (harus publik).")
        val root = JSONArray(unescapeHtml(m.groupValues[1]))
        val pairs = ArrayList<Pair<String, String>>()
        var name = "Playlist Apple Music"
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    val title = v.optString("title").ifBlank { v.optString("name") }
                    val artist = v.optString("artistName").ifBlank { v.optString("artist") }
                    if (title.isNotBlank() && artist.isNotBlank() && v.has("duration")) {
                        pairs.add(title to artist)
                    }
                    if (v.optString("kind") == "playlist" && title.isNotBlank()) name = title
                    for (k in v.keys()) walk(v.opt(k))
                }
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
            }
        }
        walk(root)
        if (pairs.isEmpty()) throw IllegalStateException("Daftar lagu Apple Music tidak terbaca.")
        return name to pairs.distinctBy { it.first + it.second }.take(60)
    }

    // ── Teks: baris "Judul - Artis" ──
    private fun parseText(input: String): Pair<String, List<Pair<String, String>>> {
        val pairs = input.lines().mapNotNull { line ->
            val l = line.trim().trimStart { it.isDigit() || it == '.' || it == '-' || it == ' ' }
            if (l.isBlank()) return@mapNotNull null
            val parts = l.split(" - ", limit = 2)
            if (parts.size == 2) parts[0].trim() to parts[1].trim()
            else l to ""
        }
        return "Playlist impor" to pairs.take(60)
    }

    private suspend fun get(url: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("Sumber menolak akses (HTTP $code). Playlist harus publik.")
            val stream = if (conn.contentEncoding == "gzip") java.util.zip.GZIPInputStream(conn.inputStream) else conn.inputStream
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun unescapeHtml(s: String): String =
        s.replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
}