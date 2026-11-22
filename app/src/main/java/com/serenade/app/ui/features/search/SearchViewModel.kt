package com.serenade.app.ui.features.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serenade.app.data.InnerTube
import com.serenade.app.data.PlaylistRef
import com.serenade.app.data.Song
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SearchType { SONGS, PLAYLISTS, NETEASE }

data class SearchUiState(
    val query: String = "",
    val type: SearchType = SearchType.SONGS,
    val loading: Boolean = false,
    val results: List<Song> = emptyList(),
    val playlistResults: List<PlaylistRef> = emptyList(),
    val searched: Boolean = false,
    val error: String? = null,
)

class SearchViewModel(
    private val onSearched: (String) -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state
    private var job: Job? = null

    fun setQuery(q: String) {
        _state.value = _state.value.copy(query = q)
        job?.cancel()
        if (q.isBlank()) {
            _state.value = _state.value.copy(
                results = emptyList(),
                playlistResults = emptyList(),
                searched = false,
                loading = false,
                error = null,
            )
            return
        }
        // Debounce 450ms supaya tidak spam API tiap ketikan.
        job = viewModelScope.launch {
            delay(450)
            search(q, _state.value.type)
        }
    }

    fun setType(t: SearchType) {
        if (_state.value.type == t) return
        _state.value = _state.value.copy(type = t)
        val q = _state.value.query
        if (q.isNotBlank()) {
            job?.cancel()
            job = viewModelScope.launch { search(q, t) }
        }
    }

    fun searchNow() {
        job?.cancel()
        val q = _state.value.query
        if (q.isNotBlank()) viewModelScope.launch { search(q, _state.value.type) }
    }

    /** Pilih dari riwayat / chip suasana: isi kolom lalu cari langsung. */
    fun pickQuery(q: String) {
        job?.cancel()
        _state.value = _state.value.copy(query = q)
        viewModelScope.launch { search(q, _state.value.type) }
    }

    private suspend fun search(q: String, type: SearchType) {
        // Hasil lama tetap tampil selama loading (tidak kedip kosong).
        _state.value = _state.value.copy(loading = true, error = null)
        try {
            when (type) {
                SearchType.SONGS -> {
                    val results = InnerTube.searchSongs(q)
                    _state.value = _state.value.copy(loading = false, results = results, searched = true)
                    if (results.isNotEmpty()) onSearched(q)
                }
                SearchType.PLAYLISTS -> {
                    val playlists = InnerTube.searchPlaylists(q)
                    _state.value = _state.value.copy(loading = false, playlistResults = playlists, searched = true)
                    if (playlists.isNotEmpty()) onSearched(q)
                }
                SearchType.NETEASE -> {
                    val results = com.serenade.app.data.NetEase.searchSongs(q)
                    _state.value = _state.value.copy(loading = false, results = results, searched = true)
                    if (results.isNotEmpty()) onSearched(q)
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                loading = false,
                searched = true,
                error = e.message ?: "Pencarian gagal",
            )
        }
    }
}