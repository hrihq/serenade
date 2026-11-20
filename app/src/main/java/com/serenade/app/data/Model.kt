package com.serenade.app.data

/** Lagu dari katalog YouTube Music, atau file lokal (localUri terisi). */
data class Song(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSec: Int = 0,
    val thumbnail: String = "",
    /** URI content:// file audio lokal (MediaStore); kosong = lagu katalog. */
    val localUri: String = "",
)

/** Referensi playlist / album dari beranda. */
data class PlaylistRef(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnail: String = "",
)

/** Satu rak di beranda: bisa berisi lagu langsung atau playlist. */
data class HomeShelf(
    val title: String,
    val songs: List<Song> = emptyList(),
    val playlists: List<PlaylistRef> = emptyList(),
)

data class HomeFeed(val shelves: List<HomeShelf>)

data class PlaylistDetail(
    val title: String,
    val subtitle: String = "",
    val thumbnail: String = "",
    val songs: List<Song>,
)

/** Hasil resolve stream dari NewPipeExtractor. */
data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val durationSec: Int,
)

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val synced: List<LyricLine>, val plain: String)

/** Satu kejadian pemutaran — fondasi rekomendasi personal & recap. */
data class PlayEvent(val song: Song, val atMs: Long)

/** Playlist buatan pengguna (lokal, persisten). */
data class LocalPlaylist(
    val id: String,
    val name: String,
    val songs: List<Song> = emptyList(),
    /** Path file foto sampul pilihan pengguna; kosong = pakai artwork lagu pertama. */
    val coverPath: String = "",
)