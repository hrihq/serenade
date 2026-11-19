package com.glasstune.app.ui.features.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glasstune.app.data.InnerTube
import com.glasstune.app.data.PlaylistDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlaylistUiState(
    val loading: Boolean = true,
    val detail: PlaylistDetail? = null,
    val error: String? = null,
)

class PlaylistViewModel(private val browseId: String) : ViewModel() {
    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = PlaylistUiState(loading = true)
        viewModelScope.launch {
            try {
                val detail = InnerTube.playlist(browseId)
                _state.value = PlaylistUiState(loading = false, detail = detail)
            } catch (e: Exception) {
                _state.value = PlaylistUiState(loading = false, error = e.message ?: "Gagal memuat playlist")
            }
        }
    }
}