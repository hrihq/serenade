package com.serenade.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Favorit + riwayat putar, persisten sebagai JSON di filesDir. */
class LibraryStore(context: Context) {
    private val file = File(context.filesDir, "library.json")

    private val _favorites = MutableStateFlow<List<Song>>(emptyList())
    val favorites: StateFlow<List<Song>> = _favorites

    private val _history = MutableStateFlow<List<Song>>(emptyList())
    val history: StateFlow<List<Song>> = _history

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists

    // Log pemutaran (timestamped) — untuk rekomendasi personal & recap.
    private val logFile = File(context.filesDir, "play_log.json")
    private val _events = MutableStateFlow<List<PlayEvent>>(emptyList())
    val events: StateFlow<List<PlayEvent>> = _events

    init {
        runCatching {
            if (file.exists()) {
                val obj = JSONObject(file.readText())
                _favorites.value = obj.optJSONArray("favorites").toSongs()
                _history.value = obj.optJSONArray("history").toSongs()
                val searches = obj.optJSONArray("searches")
                if (searches != null) {
                    val list = ArrayList<String>()
                    for (i in 0 until searches.length()) {
                        searches.optString(i).takeIf { it.isNotBlank() }?.let(list::add)
                    }
                    _recentSearches.value = list
                }
                val pls = obj.optJSONArray("playlists")
                if (pls != null) {
                    val list = ArrayList<LocalPlaylist>()
                    for (i in 0 until pls.length()) {
                        val p = pls.optJSONObject(i) ?: continue
                        val id = p.optString("id")
                        if (id.isBlank()) continue
                        list.add(LocalPlaylist(id, p.optString("name"), p.optJSONArray("songs").toSongs(), p.optString("coverPath")))
                    }
                    _playlists.value = list
                }
            }
        }
        runCatching {
            if (logFile.exists()) {
                val text = logFile.readText()
                if (text.isNotBlank()) {
                    val arr = JSONArray(text)
                    val list = ArrayList<PlayEvent>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val vid = o.optString("videoId")
                        if (vid.isBlank()) continue
                        list.add(
                            PlayEvent(
                                Song(
                                    vid,
                                    o.optString("title"),
                                    o.optString("artist"),
                                    o.optString("album"),
                                    o.optInt("durationSec"),
                                    o.optString("thumbnail"),
                                ),
                                o.optLong("atMs"),
                            ),
                        )
                    }
                    _events.value = list
                }
            }
        }
    }

    fun isFavorite(videoId: String): Boolean = _favorites.value.any { it.videoId == videoId }

    fun toggleFavorite(song: Song) {
        val cur = _favorites.value
        _favorites.value = if (cur.any { it.videoId == song.videoId }) {
            cur.filter { it.videoId != song.videoId }
        } else {
            listOf(song) + cur
        }
        persist()
    }

    fun addHistory(song: Song) {
        val cur = _history.value.filter { it.videoId != song.videoId }
        _history.value = (listOf(song) + cur).take(100)
        persist()
    }

    /** Catat kejadian putar (dengan waktu) untuk statistik & rekomendasi. */
    fun recordPlay(song: Song) {
        _events.value = (listOf(PlayEvent(song, System.currentTimeMillis())) + _events.value).take(5000)
        runCatching {
            val arr = JSONArray()
            for (e in _events.value) {
                arr.put(
                    JSONObject()
                        .put("videoId", e.song.videoId)
                        .put("title", e.song.title)
                        .put("artist", e.song.artist)
                        .put("album", e.song.album)
                        .put("durationSec", e.song.durationSec)
                        .put("thumbnail", e.song.thumbnail)
                        .put("atMs", e.atMs),
                )
            }
            logFile.writeText(arr.toString())
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
        persist()
    }

    /** Hapus seluruh log pemutaran (riwayat bertimestamp + statistik). */
    fun clearEvents() {
        _events.value = emptyList()
        runCatching { logFile.delete() }
    }

    fun addSearch(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        _recentSearches.value = (listOf(q) + _recentSearches.value.filter { !it.equals(q, ignoreCase = true) }).take(8)
        persist()
    }

    fun clearSearches() {
        _recentSearches.value = emptyList()
        persist()
    }

    // ── Playlist lokal ──────────────────────────────────────────────────────

    fun createPlaylist(name: String): String {
        val id = java.util.UUID.randomUUID().toString()
        _playlists.value = _playlists.value + LocalPlaylist(id, name.trim().ifBlank { "Playlist" })
        persist()
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        _playlists.value = _playlists.value.map {
            if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it
        }
        persist()
    }

    fun deletePlaylist(id: String) {
        _playlists.value = _playlists.value.filter { it.id != id }
        persist()
    }

    fun addToPlaylist(id: String, song: Song) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == id && pl.songs.none { it.videoId == song.videoId }) {
                pl.copy(songs = pl.songs + song)
            } else {
                pl
            }
        }
        persist()
    }

    fun removeFromPlaylist(id: String, videoId: String) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == id) pl.copy(songs = pl.songs.filter { it.videoId != videoId }) else pl
        }
        persist()
    }

    fun setCover(id: String, path: String) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == id) pl.copy(coverPath = path) else pl
        }
        persist()
    }

    private fun persist() {
        runCatching {
            val searches = JSONArray()
            _recentSearches.value.forEach { searches.put(it) }
            val pls = JSONArray()
            _playlists.value.forEach { pl ->
                pls.put(
                    JSONObject()
                        .put("id", pl.id)
                        .put("name", pl.name)
                        .put("songs", pl.songs.toJson())
                        .put("coverPath", pl.coverPath),
                )
            }
            val obj = JSONObject()
                .put("favorites", _favorites.value.toJson())
                .put("history", _history.value.toJson())
                .put("searches", searches)
                .put("playlists", pls)
            file.writeText(obj.toString())
        }
    }

    private fun List<Song>.toJson(): JSONArray {
        val arr = JSONArray()
        for (s in this) {
            arr.put(
                JSONObject()
                    .put("videoId", s.videoId)
                    .put("title", s.title)
                    .put("artist", s.artist)
                    .put("album", s.album)
                    .put("durationSec", s.durationSec)
                    .put("thumbnail", s.thumbnail),
            )
        }
        return arr
    }

    private fun JSONArray?.toSongs(): List<Song> {
        if (this == null) return emptyList()
        val out = ArrayList<Song>()
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val vid = o.optString("videoId")
            if (vid.isBlank()) continue
            out.add(
                Song(
                    vid,
                    o.optString("title"),
                    o.optString("artist"),
                    o.optString("album"),
                    o.optInt("durationSec"),
                    o.optString("thumbnail"),
                ),
            )
        }
        return out
    }
}