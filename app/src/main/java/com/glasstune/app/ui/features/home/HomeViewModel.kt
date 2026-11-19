package com.glasstune.app.ui.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glasstune.app.data.HomeFeed
import com.glasstune.app.data.InnerTube
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val feed: HomeFeed? = null,
    val error: String? = null,
)

class HomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = HomeUiState(loading = true)
        viewModelScope.launch {
            try {
                val feed = InnerTube.home()
                _state.value = if (feed.shelves.isEmpty()) {
                    HomeUiState(loading = false, error = "Beranda kosong")
                } else {
                    HomeUiState(loading = false, feed = feed)
                }
            } catch (e: Exception) {
                _state.value = HomeUiState(loading = false, error = e.message ?: "Gagal memuat beranda")
            }
        }
    }
}