package com.glasstune.app.ui.features.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasstune.app.data.Song
import com.glasstune.app.ui.components.EmptyState
import com.glasstune.app.ui.components.SongRow
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SearchScreen(
    state: SearchUiState,
    currentVideoId: String?,
    isPlaying: Boolean,
    favorites: Set<String>,
    bottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSearchNow: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onToggleFavorite: (Song) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            placeholder = { Text("Cari lagu atau artis…", fontSize = 14.sp) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MiuixTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MiuixTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MiuixTheme.colorScheme.primary,
                unfocusedBorderColor = MiuixTheme.colorScheme.dividerLine,
                focusedTextColor = MiuixTheme.colorScheme.onSurface,
                unfocusedTextColor = MiuixTheme.colorScheme.onSurface,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchNow() }),
        )

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MiuixTheme.colorScheme.primary)
            }
            state.error != null -> EmptyState("Pencarian gagal: ${state.error}")
            !state.searched -> EmptyState("Ketik untuk mencari jutaan lagu dari YouTube Music")
            state.results.isEmpty() -> EmptyState("Tidak ada hasil untuk \"${state.query}\"")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 16.dp),
            ) {
                itemsIndexed(state.results, key = { i, s -> "$i-${s.videoId}" }) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.videoId == currentVideoId,
                        isPlaying = isPlaying,
                        isFavorite = song.videoId in favorites,
                        onClick = { onPlay(state.results, index) },
                        onToggleFavorite = { onToggleFavorite(song) },
                    )
                }
            }
        }
    }
}