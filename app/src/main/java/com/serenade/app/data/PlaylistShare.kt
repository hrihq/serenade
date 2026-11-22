package com.serenade.app.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Serialisasi dan deserialisasi playlist untuk dibagikan antar-pengguna Serenade.
 * Menggunakan JSON ringkas -> GZIP kompresi -> Base64 URL safe.
 * Menghasilkan link web atau deep link instan tanpa ketergantungan API pihak ketiga.
 */
object PlaylistShare {

    private const val PREFIX_URL = "https://serenade.app/playlist?d="

    /** Encode playlist menjadi URL shareable */
    fun encode(playlist: LocalPlaylist): String {
        val root = JSONObject()
        root.put("n", playlist.name.trim().ifBlank { "Playlist" })
        val songsArray = JSONArray()
        playlist.songs.forEach { song ->
            val s = JSONArray()
            s.put(song.videoId)
            s.put(song.title)
            s.put(song.artist)
            s.put(song.durationSec)
            s.put(song.thumbnail)
            songsArray.put(s)
        }
        root.put("s", songsArray)

        val jsonBytes = root.toString().toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(jsonBytes) }
        val compressed = bos.toByteArray()
        val encoded = Base64.encodeToString(compressed, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$PREFIX_URL$encoded"
    }

    /** Decode string URL / kode menjadi nama playlist dan daftar lagu */
    fun decode(input: String): Pair<String, List<Song>>? {
        val trimmed = input.trim()
        val dataPart = when {
            trimmed.contains("?d=") -> trimmed.substringAfter("?d=").substringBefore("&")
            trimmed.contains("&d=") -> trimmed.substringAfter("&d=").substringBefore("&")
            trimmed.startsWith("serenade://playlist/") -> trimmed.substringAfter("serenade://playlist/")
            else -> trimmed
        }
        if (dataPart.isBlank()) return null

        return runCatching {
            val compressed = Base64.decode(dataPart, Base64.URL_SAFE or Base64.NO_WRAP)
            val bis = ByteArrayInputStream(compressed)
            val jsonStr = GZIPInputStream(bis).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(jsonStr)
            val name = root.optString("n", "Playlist Bersama")
            val songsArray = root.optJSONArray("s") ?: JSONArray()
            val songs = mutableListOf<Song>()
            for (i in 0 until songsArray.length()) {
                val item = songsArray.optJSONArray(i) ?: continue
                val id = item.optString(0)
                val title = item.optString(1)
                val artist = item.optString(2)
                val durationSec = item.optInt(3, 0)
                val thumb = item.optString(4)
                if (id.isNotBlank() && title.isNotBlank()) {
                    songs.add(Song(videoId = id, title = title, artist = artist, durationSec = durationSec, thumbnail = thumb))
                }
            }
            if (songs.isEmpty()) null else name to songs
        }.getOrNull()
    }
}
