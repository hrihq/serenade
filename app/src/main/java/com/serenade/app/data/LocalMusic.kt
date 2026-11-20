package com.serenade.app.data

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Musik lokal di perangkat (MediaStore) — termasuk FLAC.
 * YouTube Music tidak menyediakan stream FLAC, jadi dukungan FLAC =
 * memutar file audio lokal (FLAC/MP3/M4A/OGG/OPUS/WAV) lewat ExoPlayer.
 */
object LocalMusic {

    data class Track(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val uri: String,
        val format: String,
    )

    fun permissionName(): String =
        if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO
        else android.Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, permissionName()) == PackageManager.PERMISSION_GRANTED

    suspend fun scan(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val out = ArrayList<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    val path = c.getString(dataIdx).orEmpty()
                    val title = c.getString(titleIdx).orEmpty().ifBlank { path.substringAfterLast('/') }
                    out.add(
                        Track(
                            id = id,
                            title = title,
                            artist = c.getString(artistIdx).orEmpty().ifBlank { "Unknown" },
                            album = c.getString(albumIdx).orEmpty(),
                            durationMs = c.getLong(durIdx),
                            uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(),
                            format = formatOf(c.getString(mimeIdx).orEmpty(), path),
                        ),
                    )
                }
            }
        }
        out
    }

    fun toSong(t: Track): Song = Song(
        videoId = "local:${t.id}",
        title = t.title,
        artist = t.artist,
        album = t.album,
        durationSec = (t.durationMs / 1000).toInt(),
        thumbnail = "",
        localUri = t.uri,
    )

    private fun formatOf(mime: String, path: String): String {
        val m = mime.lowercase()
        return when {
            m.contains("flac") -> "FLAC"
            m.contains("mpeg") || m.contains("mp3") -> "MP3"
            m.contains("mp4") || m.contains("m4a") -> "M4A"
            m.contains("aac") -> "AAC"
            m.contains("opus") -> "OPUS"
            m.contains("ogg") -> "OGG"
            m.contains("wav") -> "WAV"
            else -> path.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
        }
    }
}
