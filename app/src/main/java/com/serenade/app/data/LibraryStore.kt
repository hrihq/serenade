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

    data class LastSession(val song: Song, val positionMs: Long)

    private val _pinnedPlaylists = MutableStateFlow<Set<String>>(emptySet())
    val pinnedPlaylists: StateFlow<Set<String>> = _pinnedPlaylists

    private val _lastSession = MutableStateFlow<LastSession?>(null)
    val lastSession: StateFlow<LastSession?> = _lastSession

    // Log pemutaran (timestamped) — untuk rekomendasi personal & recap.
    private val logFile = File(context.filesDir, "play_log.json")
    private val _events = MutableStateFlow<List<PlayEvent>>(emptyList())
    val events: StateFlow<List<PlayEvent>> = _events

    // Menit didengar REAL (akumulasi waktu player benar-benar berbunyi),
    // bukan perkalian durasi lagu. Per bulan: kunci "YYYY-MM".
    private val listenFile = File(context.filesDir, "listen.json")
    private val _listenMs = MutableStateFlow(0L)
    val listenMs: StateFlow<Long> = _listenMs
    private val _listenMonths = MutableStateFlow<Map<String, Long>>(emptyMap())
    val listenMonths: StateFlow<Map<String, Long>> = _listenMonths
    private var unsavedListenMs = 0L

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
                val pinnedArr = obj.optJSONArray("pinned")
                if (pinnedArr != null) {
                    val pSet = mutableSetOf<String>()
                    for (i in 0 until pinnedArr.length()) {
                        pinnedArr.optString(i).takeIf { it.isNotBlank() }?.let(pSet::add)
                    }
                    _pinnedPlaylists.value = pSet
                }
                val lastObj = obj.optJSONObject("last_session")
                if (lastObj != null) {
                    val songObj = lastObj.optJSONObject("song")
                    if (songObj != null) {
                        val s = Song(
                            videoId = songObj.optString("videoId"),
                            title = songObj.optString("title"),
                            artist = songObj.optString("artist"),
                            album = songObj.optString("album"),
                            durationSec = songObj.optInt("durationSec"),
                            thumbnail = songObj.optString("thumbnail"),
                            localUri = songObj.optString("localUri"),
                        )
                        if (s.videoId.isNotBlank()) {
                            _lastSession.value = LastSession(s, lastObj.optLong("positionMs", 0L))
                        }
                    }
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
                                    o.optString("localUri"),
                                ),
                                o.optLong("atMs"),
                            ),
                        )
                    }
                    _events.value = list
                }
            }
        }
        runCatching {
            if (listenFile.exists()) {
                val obj = JSONObject(listenFile.readText())
                _listenMs.value = obj.optLong("totalMs")
                val mo = obj.optJSONObject("months")
                if (mo != null) {
                    val map = HashMap<String, Long>()
                    for (k in mo.keys()) map[k] = mo.optLong(k)
                    _listenMonths.value = map
                }
            }
        }
    }

    /** Tambah waktu dengar real (ms). Dipanggil tick player saat berbunyi. */
    fun addListenMs(ms: Long) {
        if (ms <= 0) return
        _listenMs.value += ms
        val cal = java.util.Calendar.getInstance()
        val key = "${cal.get(java.util.Calendar.YEAR)}-${(cal.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0')}"
        _listenMonths.value = _listenMonths.value + (key to ((_listenMonths.value[key] ?: 0L) + ms))
        unsavedListenMs += ms
        // Tulis ke disk tiap ~15 detik akumulasi (hemat I/O).
        if (unsavedListenMs >= 15_000) {
            unsavedListenMs = 0
            persistListen()
        }
    }

    private fun persistListen() {
        runCatching {
            val mo = JSONObject()
            _listenMonths.value.forEach { (k, v) -> mo.put(k, v) }
            listenFile.writeText(JSONObject().put("totalMs", _listenMs.value).put("months", mo).toString())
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

    fun importSharedPlaylist(name: String, songs: List<Song>): String {
        val id = java.util.UUID.randomUUID().toString()
        _playlists.value = _playlists.value + LocalPlaylist(id, name.trim().ifBlank { "Playlist Bersama" }, songs)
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

    fun togglePinPlaylist(id: String) {
        val s = _pinnedPlaylists.value.toMutableSet()
        if (s.contains(id)) s.remove(id) else s.add(id)
        _pinnedPlaylists.value = s
        persist()
    }

    fun saveLastSession(song: Song, positionMs: Long) {
        _lastSession.value = LastSession(song, positionMs)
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
            val pinnedJson = JSONArray()
            _pinnedPlaylists.value.forEach { pinnedJson.put(it) }
            val lastJson = _lastSession.value?.let { sess ->
                JSONObject()
                    .put("positionMs", sess.positionMs)
                    .put(
                        "song",
                        JSONObject()
                            .put("videoId", sess.song.videoId)
                            .put("title", sess.song.title)
                            .put("artist", sess.song.artist)
                            .put("album", sess.song.album)
                            .put("durationSec", sess.song.durationSec)
                            .put("thumbnail", sess.song.thumbnail)
                            .put("localUri", sess.song.localUri),
                    )
            }
            val obj = JSONObject()
                .put("favorites", _favorites.value.toJson())
                .put("history", _history.value.toJson())
                .put("searches", searches)
                .put("playlists", pls)
                .put("pinned", pinnedJson)
            if (lastJson != null) obj.put("last_session", lastJson)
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
                    .put("thumbnail", s.thumbnail)
                    .put("localUri", s.localUri),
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
                    o.optString("localUri"),
                ),
            )
        }
        return out
    }
}