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

    fun clearHistory() {
        _history.value = emptyList()
        persist()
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

    private fun persist() {
        runCatching {
            val searches = JSONArray()
            _recentSearches.value.forEach { searches.put(it) }
            val obj = JSONObject()
                .put("favorites", _favorites.value.toJson())
                .put("history", _history.value.toJson())
                .put("searches", searches)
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