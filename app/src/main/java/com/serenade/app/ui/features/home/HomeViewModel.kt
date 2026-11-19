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
        loadedEventCount = (context.applicationContext as com.serenade.app.SerenadeApp).library.events.value.size
        viewModelScope.launch {
            val cached = readCache()
            _state.value = if (cached != null) {
                HomeUiState(loading = false, feed = cached)
            } else {
                HomeUiState(loading = true)
            }
            try {
                val feed = runCatching { fetchFeed() }.getOrNull()
                if (feed != null && feed.shelves.isNotEmpty()) {
                    _state.value = HomeUiState(loading = false, feed = feed)
                    writeCache(feed)
                } else if (cached == null) {
                    _state.value = HomeUiState(
                        loading = false,
                        error = "Tidak bisa terhubung ke server musik.\nPeriksa koneksi internet, lalu coba lagi.",
                    )
                }
            } catch (e: Exception) {
                if (cached == null) {
                    // Jangan pernah tampilkan pesan exception mentah ke pengguna.
                    _state.value = HomeUiState(
                        loading = false,
                        error = "Tidak bisa terhubung ke server musik.\nPeriksa koneksi internet, lalu coba lagi.",
                    )
                }
            }
        }
    }

    /**
     * Beranda = rak lagu dari browse YouTube Music + kategori lagu dari
     * pencarian paralel, semuanya LAGU (tanpa playlist), memanjang ke bawah.
     */
    private suspend fun fetchFeed(): HomeFeed = coroutineScope {
        // ── Rak personal dari riwayat putar (algortima sederhana:
        //    lagu paling sering diputar + artis favorit dicari lagi) ──
        val library = (context.applicationContext as com.serenade.app.SerenadeApp).library
        val events = library.events.value
        val personal = ArrayList<HomeShelf>()
        if (events.size >= 3) {
            val top = com.serenade.app.data.Stats.topSongs(events, 12)
            if (top.isNotEmpty()) {
                personal.add(HomeShelf("Sering Anda putar", songs = top.map { it.first }))
            }
            val artists = com.serenade.app.data.Stats.topArtists(events, 2)
            val artistJobs = artists.map { (artist, _) ->
                async { artist to runCatching { InnerTube.searchSongs(artist) }.getOrDefault(emptyList()) }
            }
            artistJobs.awaitAll().forEach { (artist, songs) ->
                if (songs.isNotEmpty()) {
                    personal.add(HomeShelf("Karena suka $artist", songs = songs.take(12)))
                }
            }
        }

        val browse = async { runCatching { InnerTube.home() }.getOrNull() }
        val cats = Categories.map { (q, title) ->
            async { title to runCatching { InnerTube.searchSongs(q) }.getOrDefault(emptyList()) }
        }
        val shelves = ArrayList<HomeShelf>()
        shelves.addAll(personal)

        // ── Daily Mix: deterministik per tanggal, dari artis favorit ──
        val cal = java.util.Calendar.getInstance()
        val daySeed = cal.get(java.util.Calendar.YEAR) * 1000L + cal.get(java.util.Calendar.DAY_OF_YEAR)
        val mixArtists = if (events.size >= 3) {
            com.serenade.app.data.Stats.topArtists(events, 2).map { it.first }
        } else {
            listOf("pop indonesia", "indie indonesia")
        }
        val mixJobs = mixArtists.mapIndexed { i, artist ->
            async { (i to artist) to runCatching { InnerTube.searchSongs(artist) }.getOrDefault(emptyList()) }
        }
        mixJobs.awaitAll().forEach { (pair, songs) ->
            val (i, artist) = pair
            if (songs.isNotEmpty()) {
                val mixed = songs.shuffled(java.util.Random(daySeed + i)).take(12)
                shelves.add(HomeShelf("Daily Mix ${i + 1} • $artist", songs = mixed))
            }
        }

        browse.await()?.shelves?.forEach { s ->
            if (s.songs.isNotEmpty()) shelves.add(HomeShelf(s.title, songs = s.songs))
        }
        cats.awaitAll().forEach { (title, songs) ->
            if (songs.isNotEmpty()) shelves.add(HomeShelf(title, songs = songs.take(12)))
        }
        HomeFeed(shelves)
    }

    private var loadedEventCount = -1

    /** Mood discovery: mix lagu dari query mood, diacak. */
    suspend fun moodMix(query: String): List<Song> =
        runCatching { InnerTube.searchSongs(query) }.getOrDefault(emptyList()).shuffled().take(25)

    /** Dipanggil saat tab Beranda dibuka lagi: muat ulang bila ada putar baru. */
    fun refreshIfStale() {
        val library = (context.applicationContext as com.serenade.app.SerenadeApp).library
        val n = library.events.value.size
        if (n != loadedEventCount) {
            loadedEventCount = n
            load()
        }
    }

    private val Categories = listOf(
        "top hits indonesia" to "Lagi hits",
        "pop indonesia" to "Pop Indonesia",
        "rock indonesia" to "Rock",
        "lofi beats" to "Lo-fi & santai",
        "kpop" to "K-Pop",
        "jazz indonesia" to "Jazz",
        "dangdut" to "Dangdut",
        "akustik indonesia" to "Akustik",
    )

    private fun readCache(): HomeFeed? = runCatching {
        if (!cacheFile.exists()) return null
        val text = cacheFile.readText()
        if (text.isBlank()) return null
        val obj = JSONObject(text)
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