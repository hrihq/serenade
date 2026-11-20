package com.serenade.app.data

import android.content.Context
import com.serenade.app.playback.DownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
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
class OfflineStore(private val context: Context) {

    data class Entry(
        val videoId: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val bytes: Long,
        val atMs: Long,
        /** true = cache otomatis (gaya Spotify, bisa di-evict); false = unduhan manual. */
        val auto: Boolean = false,
    )

    /** Progres batch: (selesai, total, judul aktif, persen file aktif). Null = idle. */
    data class Batch(val done: Int, val total: Int, val current: String, val percent: Int)

    private val dir = File(context.filesDir, "offline").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "offline.json")
    private val oprefs = context.getSharedPreferences("serenade_offline", Context.MODE_PRIVATE)
    // Scope APPLICATION: unduhan tidak mati saat layar UI ditutup/dipindah.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _autoCache = MutableStateFlow(oprefs.getBoolean("auto_cache", true))
    val autoCache: StateFlow<Boolean> = _autoCache

    private val _maxAuto = MutableStateFlow(oprefs.getInt("auto_cache_max", MAX_AUTO))
    val maxAuto: StateFlow<Int> = _maxAuto

    fun setAutoCache(on: Boolean) {
        _autoCache.value = on
        oprefs.edit().putBoolean("auto_cache", on).apply()
    }

    fun setMaxAuto(n: Int) {
        _maxAuto.value = n.coerceIn(3, 50)
        oprefs.edit().putInt("auto_cache_max", _maxAuto.value).apply()
        evictAuto()
    }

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

    private var pending: List<Song> = emptyList()

    @Volatile
    private var lastPublish = 0L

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
                    map[vid] = Entry(vid, name, o.optString("title"), o.optString("artist"), f.length(), o.optLong("atMs"), o.optBoolean("auto"))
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
     * Mulai unduh daftar lagu. Berjalan di DownloadService (foreground +
     * notifikasi) supaya TETAP JALAN saat aplikasi ditutup / layar mati.
     * 3 lagu paralel; file .part di-resume lewat HTTP Range (tidak ulang
     * dari nol bila terputus). Aman dipanggil ulang.
     */
    fun startDownload(songs: List<Song>) {
        if (batchRunning) return
        val todo = songs.filter { fileFor(it.videoId) == null }.distinctBy { it.videoId }
        if (todo.isEmpty()) return
        pending = todo
        batchRunning = true
        cancelled = false
        _lastError.value = null
        _progress.value = Batch(0, todo.size, "", 0)
        val started = runCatching {
            context.startForegroundService(android.content.Intent(context, DownloadService::class.java))
        }.isSuccess
        if (!started) {
            // Fallback bila service gagal start: tetap unduh di scope app.
            scope.launch { runBatch() }
        }
    }

    /** Dipanggil oleh DownloadService. Paralel 3, progres agregat. */
    suspend fun runBatch() {
        val todo = pending
        if (todo.isEmpty()) {
            batchRunning = false
            _progress.value = null
            return
        }
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val failed = java.util.concurrent.atomic.AtomicInteger(0)
        val active = java.util.concurrent.ConcurrentHashMap<String, Float>()
        var lastTitle = ""
        fun publish(force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (!force && now - lastPublish < 250) return
            lastPublish = now
            val frac = active.values.sum()
            val pct = (((done.get() + frac) / todo.size) * 100).toInt().coerceIn(0, 99)
            _progress.value = Batch(done.get(), todo.size, lastTitle, pct)
        }
        try {
            kotlinx.coroutines.coroutineScope {
                val sem = kotlinx.coroutines.sync.Semaphore(3)
                todo.forEach { song ->
                    launch {
                        sem.withPermit {
                            if (cancelled) return@withPermit
                            lastTitle = song.title
                            active[song.videoId] = 0f
                            publish(force = true)
                            val ok = runCatching {
                                downloadOne(song, onFraction = { frac ->
                                    active[song.videoId] = frac
                                    publish()
                                })
                            }.isSuccess
                            active.remove(song.videoId)
                            if (ok) done.incrementAndGet() else failed.incrementAndGet()
                            publish(force = true)
                        }
                    }
                }
            }
        } finally {
            batchRunning = false
            pending = emptyList()
            _progress.value = null
            if (failed.get() > 0 && !cancelled) {
                _lastError.value = "${failed.get()} lagu gagal diunduh (stream/jaringan). Ketuk unduh lagi untuk mencoba ulang."
            }
        }
    }

    fun cancel() {
        cancelled = true
    }

    /**
     * Cache otomatis gaya Spotify: lagu yang mulai diputar diunduh di
     * latar belakang supaya bisa diputar lagi tanpa internet. Dibatasi
     * MAX_AUTO lagu — cache lama di-evict (LRU); unduhan manual tidak
     * pernah di-evict. Silent (tanpa notifikasi/progres UI).
     */
    fun autoCacheSong(song: Song) {
        if (!_autoCache.value) return
        if (song.localUri.isNotBlank()) return
        if (fileFor(song.videoId) != null) return
        if (batchRunning) return // unduhan manual sedang jalan: jangan ganggu
        scope.launch {
            runCatching {
                downloadOne(song, onFraction = {}, auto = true, respectCancel = false)
                evictAuto()
            }
        }
    }

    private fun evictAuto() {
        val autos = _saved.value.values.filter { it.auto }.sortedBy { it.atMs }
        val excess = autos.size - _maxAuto.value
        if (excess > 0) delete(autos.take(excess).map { it.videoId })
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

    private suspend fun downloadOne(
        song: Song,
        onFraction: (Float) -> Unit,
        auto: Boolean = false,
        respectCancel: Boolean = true,
    ): Unit = withContext(Dispatchers.IO) {
        val stream = if (song.videoId.startsWith("ne:")) {
            NetEase.resolve(song.videoId.removePrefix("ne:"))
        } else {
            StreamResolver.resolve(song.videoId)
        }
        val ext = when {
            stream.mimeType.contains("flac") -> "flac"
            stream.mimeType.contains("webm") -> "webm"
            else -> "m4a"
        }
        val target = File(dir, "${song.videoId}.$ext")
        val part = File(dir, "${song.videoId}.$ext.part")
        // Resume: bila ada .part dari percobaan sebelumnya, minta Range.
        var existing = if (part.exists()) part.length() else 0L
        val conn = URL(stream.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
            val code = conn.responseCode
            if (code == 200 && existing > 0) {
                // Server mengabaikan Range → mulai ulang file.
                existing = 0
                part.delete()
            }
            if (code != 200 && code != 206) throw IllegalStateException("HTTP $code")
            val append = code == 206
            val fullSize = if (append) existing + conn.contentLengthLong else conn.contentLengthLong
            var written = existing
            conn.inputStream.use { input ->
                java.io.FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (respectCancel && cancelled) throw kotlinx.coroutines.CancellationException("batal")
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        written += n
                        if (fullSize > 0) onFraction((written.toFloat() / fullSize).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (respectCancel && cancelled) { part.delete(); throw kotlinx.coroutines.CancellationException("batal") }
        if (part.length() < 50_000) {
            part.delete()
            throw IllegalStateException("File terlalu kecil — stream ditolak")
        }
        part.renameTo(target)
        val entry = Entry(song.videoId, target.name, song.title, song.artist, target.length(), System.currentTimeMillis(), auto)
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
                        .put("atMs", e.atMs)
                        .put("auto", e.auto),
                )
            }
            indexFile.writeText(arr.toString())
        }
    }

    companion object {
        private const val UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
        /** Batas cache otomatis (gaya Spotify); unduhan manual tak dihitung. */
        const val MAX_AUTO = 10
    }
}
