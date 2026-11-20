package com.serenade.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Mode offline: unduh audio lagu ke penyimpanan aplikasi, lalu player
 * memutar file lokal tanpa jaringan (lihat PlaybackEngine.playCurrent).
 *
 * File disimpan di filesDir/offline/<videoId>.<ext>; indeks offline.json.
 * URL stream di-resolve lewat StreamResolver (NewPipeExtractor) tepat
 * sebelum diunduh — URL googlevideo berlaku ~6 jam, cukup untuk transfer.
 */
class OfflineStore(context: Context) {

    data class Entry(
        val videoId: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val bytes: Long,
        val atMs: Long,
    )

    /** Progres batch: (selesai, total, judul aktif, persen file aktif). Null = idle. */
    data class Batch(val done: Int, val total: Int, val current: String, val percent: Int)

    private val dir = File(context.filesDir, "offline").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "offline.json")
    // Scope APPLICATION: unduhan tidak mati saat layar UI ditutup/dipindah.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _saved = MutableStateFlow<Map<String, Entry>>(emptyMap())
    val saved: StateFlow<Map<String, Entry>> = _saved

    private val _progress = MutableStateFlow<Batch?>(null)
    val progress: StateFlow<Batch?> = _progress

    /** Pesan kegagalan batch terakhir (null bila sukses penuh / belum ada). */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    @Volatile
    private var cancelled = false

    @Volatile
    private var batchRunning = false

    init {
        runCatching {
            if (indexFile.exists()) {
                val arr = JSONArray(indexFile.readText())
                val map = HashMap<String, Entry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val vid = o.optString("videoId")
                    val name = o.optString("fileName")
                    if (vid.isBlank() || name.isBlank()) continue
                    // Buang indeks yatim (file hilang / rusak).
                    val f = File(dir, name)
                    if (!f.exists() || f.length() < 50_000) { f.delete(); continue }
                    map[vid] = Entry(vid, name, o.optString("title"), o.optString("artist"), f.length(), o.optLong("atMs"))
                }
                _saved.value = map
            }
        }
    }

    /** File lokal siap putar, atau null bila belum diunduh. */
    fun fileFor(videoId: String): File? {
        val e = _saved.value[videoId] ?: return null
        val f = File(dir, e.fileName)
        return if (f.exists() && f.length() > 0) f else null
    }

    fun totalBytes(): Long = _saved.value.values.sumOf { it.bytes }

    /**
     * Mulai unduh daftar lagu (berurutan, satu per satu). Lagu yang sudah
     * tersimpan dilewati. Aman dipanggil ulang; berjalan di scope aplikasi
     * sehingga tidak tergantung layar UI yang memanggil.
     */
    fun startDownload(songs: List<Song>) {
        if (batchRunning) return
        val todo = songs.filter { fileFor(it.videoId) == null }.distinctBy { it.videoId }
        if (todo.isEmpty()) return
        batchRunning = true
        cancelled = false
        _lastError.value = null
        scope.launch {
            var failed = 0
            try {
                todo.forEachIndexed { i, song ->
                    if (cancelled) return@forEachIndexed
                    _progress.value = Batch(i, todo.size, song.title, 0)
                    val ok = runCatching { downloadOne(song, i, todo.size) }.isSuccess
                    if (!ok) failed++
                    _progress.value = Batch(i + 1, todo.size, song.title, 100)
                }
            } finally {
                batchRunning = false
                _progress.value = null
                if (failed > 0 && !cancelled) {
                    _lastError.value = "$failed lagu gagal diunduh (stream/jaringan). Ketuk unduh lagi untuk mencoba ulang."
                }
            }
        }
    }

    fun cancel() {
        cancelled = true
    }

    fun clearError() {
        _lastError.value = null
    }

    fun delete(videoIds: Collection<String>) {
        val map = _saved.value.toMutableMap()
        videoIds.forEach { vid ->
            map.remove(vid)?.let { File(dir, it.fileName).delete() }
        }
        _saved.value = map
        persist()
    }

    fun deleteAll() = delete(_saved.value.keys.toList())

    private suspend fun downloadOne(song: Song, idx: Int, total: Int): Unit = withContext(Dispatchers.IO) {
        val stream = StreamResolver.resolve(song.videoId)
        val ext = if (stream.mimeType.contains("webm")) "webm" else "m4a"
        val target = File(dir, "${song.videoId}.$ext")
        val part = File(dir, "${song.videoId}.$ext.part")
        val conn = URL(stream.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val fullSize = conn.contentLengthLong
            var written = 0L
            var lastUpdate = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled) throw kotlinx.coroutines.CancellationException("batal")
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        written += n
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate > 300) {
                            lastUpdate = now
                            val pct = if (fullSize > 0) ((written * 100) / fullSize).toInt().coerceIn(0, 99) else 0
                            _progress.value = Batch(idx, total, song.title, pct)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (cancelled) { part.delete(); throw kotlinx.coroutines.CancellationException("batal") }
        if (part.length() < 50_000) {
            part.delete()
            throw IllegalStateException("File terlalu kecil — stream ditolak")
        }
        part.renameTo(target)
        val entry = Entry(song.videoId, target.name, song.title, song.artist, target.length(), System.currentTimeMillis())
        _saved.value = _saved.value + (song.videoId to entry)
        persist()
    }

    private fun persist() {
        runCatching {
            val arr = JSONArray()
            _saved.value.values.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("videoId", e.videoId)
                        .put("fileName", e.fileName)
                        .put("title", e.title)
                        .put("artist", e.artist)
                        .put("atMs", e.atMs),
                )
            }
            indexFile.writeText(arr.toString())
        }
    }

    companion object {
        private const val UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    }
}
