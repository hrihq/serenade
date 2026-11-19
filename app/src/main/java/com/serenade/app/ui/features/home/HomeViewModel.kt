package com.serenade.app.ui.features.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serenade.app.data.HomeFeed
import com.serenade.app.data.HomeShelf
import com.serenade.app.data.InnerTube
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HomeUiState(
    val loading: Boolean = true,
    val feed: HomeFeed? = null,
    val error: String? = null,
)

/**
 * Beranda: cache terakhir tampil seketika (tidak kosong saat masuk),
 * lalu refresh jaringan. Bila jaringan gagal / kosong dan belum ada cache,
 * bangun rekomendasi dari pencarian paralel supaya layar tetap hidup.
 */
class HomeViewModel(private val context: Context) : ViewModel() {
    private val cacheFile = File(context.filesDir, "home_cache.json")
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            val cached = readCache()
            _state.value = if (cached != null) {
                HomeUiState(loading = false, feed = cached)
            } else {
                HomeUiState(loading = true)
            }
            try {
                val feed = InnerTube.home()
                if (feed.shelves.isNotEmpty()) {
                    _state.value = HomeUiState(loading = false, feed = feed)
                    writeCache(feed)
                } else if (cached == null) {
                    fallback(null)
                }
            } catch (e: Exception) {
                if (cached == null) fallback(e.message)
            }
        }
    }

    private suspend fun fallback(reason: String?) {
        val queries = listOf(
            "top hits indonesia" to "Lagi hits",
            "pop indonesia" to "Pop Indonesia",
            "lofi beats" to "Buat santai",
        )
        val shelves = coroutineScope {
            queries.map { (q, title) ->
                async {
                    val songs = runCatching { InnerTube.searchSongs(q) }.getOrDefault(emptyList())
                    title to songs
                }
            }.awaitAll()
        }.filter { it.second.isNotEmpty() }
            .map { (title, songs) -> HomeShelf(title, songs = songs.take(12)) }
        _state.value = if (shelves.isEmpty()) {
            HomeUiState(loading = false, error = reason ?: "Gagal memuat beranda")
        } else {
            HomeUiState(loading = false, feed = HomeFeed(shelves))
        }
    }

    private fun readCache(): HomeFeed? = runCatching {
        if (!cacheFile.exists()) return null
        val obj = JSONObject(cacheFile.readText())
        val arr = obj.optJSONArray("shelves") ?: return null
        val shelves = ArrayList<HomeShelf>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val songs = ArrayList<Song>()
            val sa = s.optJSONArray("songs")
            if (sa != null) for (j in 0 until sa.length()) {
                val x = sa.optJSONObject(j) ?: continue
                songs.add(x.toSong())
            }
            val playlists = ArrayList<PlaylistRef>()
            val pa = s.optJSONArray("playlists")
            if (pa != null) for (j in 0 until pa.length()) {
                val x = pa.optJSONObject(j) ?: continue
                playlists.add(
                    PlaylistRef(
                        x.optString("browseId"),
                        x.optString("title"),
                        x.optString("subtitle"),
                        x.optString("thumbnail"),
                    ),
                )
            }
            shelves.add(HomeShelf(s.optString("title"), songs, playlists))
        }
        HomeFeed(shelves)
    }.getOrNull()

    private fun writeCache(feed: HomeFeed) {
        runCatching {
            val arr = JSONArray()
            feed.shelves.forEach { shelf ->
                val songs = JSONArray()
                shelf.songs.forEach { songs.put(it.toJson()) }
                val pls = JSONArray()
                shelf.playlists.forEach { p ->
                    pls.put(
                        JSONObject()
                            .put("browseId", p.browseId)
                            .put("title", p.title)
                            .put("subtitle", p.subtitle)
                            .put("thumbnail", p.thumbnail),
                    )
                }
                arr.put(JSONObject().put("title", shelf.title).put("songs", songs).put("playlists", pls))
            }
            cacheFile.writeText(JSONObject().put("shelves", arr).toString())
        }
    }

    private fun Song.toJson(): JSONObject = JSONObject()
        .put("videoId", videoId)
        .put("title", title)
        .put("artist", artist)
        .put("album", album)
        .put("durationSec", durationSec)
        .put("thumbnail", thumbnail)

    private fun JSONObject.toSong(): Song = Song(
        optString("videoId"),
        optString("title"),
        optString("artist"),
        optString("album"),
        optInt("durationSec"),
        optString("thumbnail"),
    )
}