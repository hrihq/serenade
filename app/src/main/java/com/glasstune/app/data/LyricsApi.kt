package com.glasstune.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Lirik dari lrclib.net (synced LRC + plain). Tanpa API key. */
object LyricsApi {
    private const val UA = "GlassTune/1.0 (Android; music player)"

    suspend fun fetch(title: String, artist: String): Lyrics? = withContext(Dispatchers.IO) {
        runCatching {
            val t = URLEncoder.encode(cleanTitle(title), "UTF-8")
            val a = URLEncoder.encode(artist.split("•").first().trim(), "UTF-8")
            val conn = URL("https://lrclib.net/api/get?track_name=$t&artist_name=$a")
                .openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("User-Agent", UA)
                if (conn.responseCode !in 200..299) return@runCatching null
                val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val syncedRaw = obj.optString("syncedLyrics")
                val plain = obj.optString("plainLyrics")
                val synced = if (syncedRaw.isNotBlank()) parseLrc(syncedRaw) else emptyList()
                if (synced.isEmpty() && plain.isBlank()) null else Lyrics(synced, plain)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun cleanTitle(title: String): String =
        title.replace(Regex("\\(feat\\..*?\\)|\\(ft\\..*?\\)|\\[feat\\..*?\\]", RegexOption.IGNORE_CASE), "").trim()

    private fun parseLrc(raw: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        val re = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
        for (line in raw.lines()) {
            val matches = re.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.substring(matches.last().range.last + 1).trim()
            if (text.isEmpty()) continue
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: continue
                val sec = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues[3]
                val frac = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> (fracRaw.take(3).toLongOrNull() ?: 0L)
                }
                out.add(LyricLine(min * 60_000 + sec * 1000 + frac, text))
            }
        }
        return out.sortedBy { it.timeMs }
    }
}