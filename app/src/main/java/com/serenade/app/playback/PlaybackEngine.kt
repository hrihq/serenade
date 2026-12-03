package com.serenade.app.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.serenade.app.data.InnerTube
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.Song
import com.serenade.app.data.StreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Mesin pemutar tunggal se-aplikasi: ExoPlayer + antrian + resolusi stream.
 *
 * UI membaca StateFlow di sini langsung; [PlaybackService] membungkus player
 * yang sama dengan MediaSession untuk notifikasi / kontrol lockscreen.
 * URL stream di-resolve lazy lewat NewPipeExtractor dan di-prefetch untuk
 * lagu berikutnya supaya transisi mulus.
 */
@OptIn(UnstableApi::class)
class PlaybackEngine(
    private val context: Context,
    private val library: LibraryStore,
    private val offline: com.serenade.app.data.OfflineStore,
    private val effects: AudioEffects,
) {
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue

    private val _index = MutableStateFlow(-1)
    val index: StateFlow<Int> = _index

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs

    fun restoreSession() {
        if (_queue.value.isNotEmpty()) return
        val sess = library.lastSession.value ?: return
        _queue.value = listOf(sess.song)
        _index.value = 0
        rebuildOrder(keepCurrent = true)
        _positionMs.value = sess.positionMs.coerceAtLeast(0L)
        _durationMs.value = if (sess.song.durationSec > 0) sess.song.durationSec * 1000L else 0L
        pendingSeekMs = sess.positionMs
    }

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs

    private val _resolving = MutableStateFlow(false)
    val resolving: StateFlow<Boolean> = _resolving

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle

    /** 0 = off, 1 = all, 2 = one. */
    private val _repeat = MutableStateFlow(0)
    val repeat: StateFlow<Int> = _repeat

    val currentSong: Song?
        get() = _queue.value.getOrNull(_index.value)

    /** Timer tidur (hitung mundur detik tersisa; null = tidak aktif, -1 = akhir lagu). */
    private val _sleepTimerSec = MutableStateFlow<Int?>(null)
    val sleepTimerSec: StateFlow<Int?> = _sleepTimerSec
    private var sleepTimerJob: Job? = null
    private var sleepTimerEndOfTrack = false

    // Urutan pemutaran (indeks ke _queue); berubah saat shuffle.
    private var order: List<Int> = emptyList()
    private var orderPos: Int = 0
    private var playJob: Job? = null
    private var highlightJob: Job? = null
    private var consecutiveFailures = 0
    private var radioAppending = false
    private var pendingSeekMs: Long? = null
    // Posisi yang harus dilompati saat player pertama kali siap (lanjutkan sesi).

    /** Putar untuk recap/story: setelah lagu habis, BERHENTI (jangan lanjut radio). */
    private var highlightMode = false

    // Kacak song ID untuk retry saat error IO (direset saat player READY, di-set saat error).
    private var ioRetrySongId: String? = null

    // Peralihan halus antar lagu (volume ramp), bisa dimatikan di Pengaturan → Audio.
    private val fadeOutMs = 3400L
    private val fadeInMs = 2400L
    private val fadePollMs = 100L
    private var fadeJob: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                val s = currentSong
                if (s != null) library.saveLastSession(s, player.currentPosition.coerceAtLeast(0))
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    ioRetrySongId = null
                    val d = player.duration
                    if (d > 0) _durationMs.value = d
                }
                if (state == Player.STATE_ENDED) {
                    // Hitung putar HANYA bila lagu selesai sampai habis.
                    currentSong?.let { library.recordPlay(it) }
                    handleEnded()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Lagu baru mulai → volume naik perlahan dari 0.
                fadeIn()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("SerenadePlayback", "Playback failed: ${error.errorCodeName}", error)
                val cause = generateSequence(error as Throwable) { it.cause }.last()
                val detail = buildString {
                    append(cause.javaClass.simpleName)
                    cause.message?.takeIf { it.isNotBlank() }?.let { append(": ").append(it.take(120)) }
                    if (error.errorCode == PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK) {
                        cause.stackTrace.firstOrNull()?.let {
                            append(" @ ").append(it.className.substringAfterLast('.'))
                            append('.').append(it.methodName).append(':').append(it.lineNumber)
                        }
                    }
                }
                // URL stream bisa kedaluwarsa/ditolak (EOF / IO error) walau
                // masih di cache. Buang cache + resolve URL segar sekali.
                val song = currentSong
                val ioFailure = error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                if (ioFailure && song != null && ioRetrySongId != song.videoId &&
                    !song.videoId.startsWith("ne:") && song.localUri.isBlank() &&
                    offline.fileFor(song.videoId) == null
                ) {
                    ioRetrySongId = song.videoId
                    StreamResolver.invalidate(song.videoId)
                    player.playWhenReady = false
                    _error.value = null
                    playCurrent()
                    return
                }
                _error.value = "Gagal memutar: ${error.errorCodeName} ($detail)"
                consecutiveFailures++
                _resolving.value = false
                player.playWhenReady = false
            }
        })
        // Poll posisi untuk seekbar UI + akumulasi menit dengar REAL
        // (wall-clock selama player benar-benar berbunyi; buffering/pause
        // tidak dihitung karena isPlaying=false).
        scope.launch {
            var lastTick = System.currentTimeMillis()
            while (true) {
                val now = System.currentTimeMillis()
                val dt = now - lastTick
                lastTick = now
                if (_isPlaying.value) {
                    library.addListenMs(dt.coerceAtMost(1500))
                    _positionMs.value = player.currentPosition.coerceAtLeast(0)
                    val s = currentSong
                    if (s != null && _positionMs.value > 1000) library.saveLastSession(s, _positionMs.value)
                    val d = player.duration
                    if (d > 0) _durationMs.value = d
                    // Peralihan halus: volume menurun di detik-detik terakhir lagu
                    // sehingga lagu berikutnya masuk tanpa hentakan.
                    if (effects.smoothTransition.value && fadeJob?.isActive != true && d > 0) {
                        val remaining = d - player.currentPosition
                        val t = (remaining.toFloat() / fadeOutMs).coerceIn(0f, 1f)
                        player.volume = if (remaining in 1..fadeOutMs) t * t else 1f
                    } else if (!effects.smoothTransition.value) {
                        player.volume = 1f
                    }
                }
                delay(fadePollMs)
            }
        }
        effects.attach(player)
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        ioRetrySongId = null
        highlightMode = false
        _queue.value = songs
        _index.value = startIndex.coerceIn(0, songs.lastIndex)
        rebuildOrder(keepCurrent = true)
        playCurrent()
    }

    fun playSong(song: Song) = playQueue(listOf(song), 0)

    /**
     * Putar lagu untuk recap story: mulai dari TENGAH lagu (bagian yang
     * biasanya paling dikenali), bukan dari awal. Seek menunggu durasi
     * asli diketahui dari player.
     */
    fun playHighlight(song: Song) {
        playQueue(listOf(song), 0)
        highlightMode = true
        highlightJob?.cancel()
        highlightJob = scope.launch {
            // Tunggu player READY (durasi asli diketahui) baru seek ke tengah.
            var waited = 0
            while (waited < 20_000 && player.playbackState != Player.STATE_READY) {
                delay(200)
                waited += 200
                if (currentSong?.videoId != song.videoId) return@launch
            }
            if (currentSong?.videoId == song.videoId && player.playbackState == Player.STATE_READY) {
                val d = player.duration
                if (d > 10_000) seekTo(d / 2)
            }
        }
    }

    fun appendToQueue(songs: List<Song>) {
        val cur = _queue.value
        val fresh = songs.filter { s -> cur.none { it.videoId == s.videoId } }
        if (fresh.isEmpty()) return
        _queue.value = cur + fresh
        rebuildOrder(keepCurrent = true)
    }

    /** Pindahkan lagu di antrian (drag di layar Antrian). */
    fun moveInQueue(from: Int, to: Int) {
        val q = _queue.value
        if (from !in q.indices || to !in q.indices || from == to) return
        val m = q.toMutableList()
        val moved = m.removeAt(from)
        m.add(to, moved)
        val cur = _index.value
        // Indeks lagu yang sedang diputar ikut bergeser saat ditimpa.
        _index.value = when {
            cur == from -> to
            from < cur && to >= cur -> cur - 1
            from > cur && to <= cur -> cur + 1
            else -> cur
        }
        _queue.value = m
        rebuildOrder(keepCurrent = true)
    }

    /** Hapus lagu dari antrian (geser baris ke kiri di layar Antrian). */
    fun removeFromQueue(index: Int) {
        val q = _queue.value
        if (index !in q.indices) return
        val wasCurrent = index == _index.value
        val remaining = q.toMutableList().also { it.removeAt(index) }
        if (remaining.isEmpty()) {
            stop()
            return
        }
        _queue.value = remaining
        _index.value = when {
            // Yang dihapus sedang diputar → lanjut ke lagu berikutnya di antrian.
            wasCurrent -> index.coerceAtMost(remaining.lastIndex)
            index < _index.value -> _index.value - 1
            else -> _index.value
        }
        rebuildOrder(keepCurrent = true)
        if (wasCurrent) playCurrent()
    }

    /** Sisipkan lagu tepat setelah lagu yang sedang diputar. */
    fun playNext(song: Song) {
        val cur = currentSong
        if (cur == null || _queue.value.isEmpty()) { playSong(song); return }
        val m = _queue.value.toMutableList()
        m.removeAll { it.videoId == song.videoId }
        val curAt = m.indexOfFirst { it.videoId == cur.videoId }.coerceAtLeast(0)
        m.add((curAt + 1).coerceAtMost(m.size), song)
        _queue.value = m
        _index.value = m.indexOfFirst { it.videoId == cur.videoId }.coerceAtLeast(0)
        rebuildOrder(keepCurrent = true)
        // Shuffle aktif sekalipun: lagu baru tetap dipaksa jadi yang berikutnya.
        val inserted = m.indexOfFirst { it.videoId == song.videoId }
        val at = order.indexOf(_index.value)
        if (inserted >= 0 && at >= 0) {
            order = order.toMutableList().also { o -> o.remove(inserted); o.add(at + 1, inserted) }
        }
        prefetchNext()
    }

    fun jumpTo(index: Int) {
        if (index !in _queue.value.indices) return
        _index.value = index
        orderPos = order.indexOf(index).coerceAtLeast(0)
        playCurrent()
    }

    private fun playCurrent() {
        val song = currentSong ?: return
        playJob?.cancel()
        _error.value = null
        _resolving.value = true
        _positionMs.value = 0
        _durationMs.value = if (song.durationSec > 0) song.durationSec * 1000L else 0L
        library.addHistory(song)
        playJob = scope.launch {
            try {
                // Mode offline: file lokal menang — tanpa resolve, tanpa jaringan.
                // Lagu lokal perangkat (FLAC dll): langsung dari content URI.
                // Lagu NetEase (ne:<id>): resolve via eapi (FLAC bila VIP).
                val local = offline.fileFor(song.videoId)
                val deviceUri = song.localUri.takeIf { it.isNotBlank() }
                val neId = song.videoId.takeIf { it.startsWith("ne:") }?.removePrefix("ne:")
                val stream = when {
                    local != null || deviceUri != null -> null
                    neId != null -> com.serenade.app.data.NetEase.resolve(neId)
                    else -> StreamResolver.resolve(song.videoId, lowBitrate = effects.dataSaver.value)
                }
                consecutiveFailures = 0
                val item = MediaItem.Builder()
                    .setUri(
                        when {
                            local != null -> Uri.fromFile(local)
                            deviceUri != null -> Uri.parse(deviceUri)
                            else -> Uri.parse(stream!!.url)
                        },
                    )
                    .setMediaId(song.videoId)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(song.title)
                            .setArtist(song.artist)
                            .setAlbumTitle(song.album.ifBlank { null })
                            .setArtworkUri(if (song.thumbnail.isNotBlank()) Uri.parse(song.thumbnail) else null)
                            .build(),
                    )
                    .build()
                player.setMediaItem(item)
                player.prepare()
                player.playWhenReady = true
                _resolving.value = false
                if (stream != null && stream.durationSec > 0) _durationMs.value = stream.durationSec * 1000L
                startService()
                prefetchNext()
                // Cache otomatis gaya Spotify: lagu yang diputar tersimpan
                // untuk offline (dibatasi, LRU; unduhan manual tak di-evict).
                if (stream != null) offline.autoCacheSong(song)
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Dibatalkan karena ganti lagu / stop — bukan error, jangan ditampilkan.
                throw e
            } catch (e: Exception) {
                _resolving.value = false
                _error.value = if (!isOnline()) {
                    "Tidak ada internet — lagu ini belum tersimpan offline."
                } else {
                    "Gagal mengambil stream: ${e.message?.take(240) ?: "error"}"
                }
                consecutiveFailures++
                // Keep the selected track visible so the user can retry or choose another.
                runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
            }
        }
    }

    /** Naikkan volume dari 0 → 1 selama [fadeInMs]; dibatalkan dengan aman. */
    private fun fadeIn() {
        fadeJob?.cancel()
        if (!effects.smoothTransition.value) {
            player.volume = 1f
            return
        }
        fadeJob = scope.launch {
            try {
                val steps = 28
                player.volume = 0f
                repeat(steps) { i ->
                    val t = (i + 1).toFloat() / steps
                    player.volume = 1f - (1f - t) * (1f - t)
                    delay(fadeInMs / steps)
                }
                player.volume = 1f
            } finally {
                player.volume = 1f
            }
        }
    }

    private fun prefetchNext() {
        val nextIdx = peekNextIndex() ?: return
        val song = _queue.value.getOrNull(nextIdx) ?: return
        if (offline.fileFor(song.videoId) != null || song.localUri.isNotBlank()) return
        scope.launch {
            runCatching {
                if (effects.smartPreCache.value) {
                    offline.autoCacheSong(song)
                } else if (song.videoId.startsWith("ne:")) {
                    com.serenade.app.data.NetEase.resolve(song.videoId.removePrefix("ne:"))
                } else {
                    StreamResolver.resolve(song.videoId, lowBitrate = effects.dataSaver.value)
                }
            }
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerEndOfTrack = false
        if (minutes <= 0) {
            _sleepTimerSec.value = null
            player.volume = 1f
            return
        }
        _sleepTimerSec.value = minutes * 60
        sleepTimerJob = scope.launch {
            while (isActive && (_sleepTimerSec.value ?: 0) > 0) {
                delay(1000)
                val left = (_sleepTimerSec.value ?: 0) - 1
                _sleepTimerSec.value = left
                if (left in 1..15) {
                    player.volume = (left / 15f).coerceIn(0f, 1f)
                }
            }
            if (isActive) {
                player.pause()
                player.volume = 1f
                _sleepTimerSec.value = null
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepTimerEndOfTrack = true
        _sleepTimerSec.value = -1
    }

    fun resumeLastSession() {
        val sess = library.lastSession.value ?: return
        playSong(sess.song)
        scope.launch {
            var waited = 0
            while (waited < 10_000 && player.playbackState != Player.STATE_READY) {
                delay(100)
                waited += 100
                if (currentSong?.videoId != sess.song.videoId) return@launch
            }
            if (currentSong?.videoId == sess.song.videoId && sess.positionMs > 0) {
                seekTo(sess.positionMs)
            }
        }
    }

    private fun rebuildOrder(keepCurrent: Boolean) {
        val n = _queue.value.size
        if (n == 0) { order = emptyList(); orderPos = 0; return }
        val cur = _index.value.coerceIn(0, n - 1)
        order = if (_shuffle.value) {
            val rest = (0 until n).filter { it != cur }.shuffled()
            listOf(cur) + rest
        } else {
            (0 until n).toList()
        }
        orderPos = if (keepCurrent) order.indexOf(cur).coerceAtLeast(0) else 0
    }

    fun peekNextSong(): Song? {
        val q = _queue.value
        if (q.isEmpty()) return null
        val nxt = peekNextIndex() ?: return null
        return q.getOrNull(nxt)
    }

    private fun peekNextIndex(): Int? {
        if (order.isEmpty()) return null
        return if (orderPos + 1 < order.size) order[orderPos + 1]
        else if (_repeat.value == 1) order.firstOrNull()
        else null
    }

    fun next() {
        if (_queue.value.isEmpty()) return
        val nxt = peekNextIndex()
        if (nxt != null) {
            orderPos = order.indexOf(nxt).coerceAtLeast(0)
            _index.value = nxt
            playCurrent()
        } else if (highlightMode) {
            stop()
        } else {
            // Ujung antrian: autoplay radio dari lagu terakhir.
            autoplayRadio()
        }
    }

    fun previous() {
        if (_queue.value.isEmpty()) return
        // Kalau sudah berjalan >3 detik, ulang dari awal dulu (perilaku umum).
        if (player.currentPosition > 3000) {
            player.seekTo(0)
            _positionMs.value = 0
            return
        }
        if (orderPos > 0) {
            orderPos--
            _index.value = order[orderPos]
            playCurrent()
        } else {
            player.seekTo(0)
            _positionMs.value = 0
        }
    }

    private fun handleEnded() {
        if (sleepTimerEndOfTrack) {
            sleepTimerEndOfTrack = false
            _sleepTimerSec.value = null
            player.pause()
            return
        }
        if (highlightMode) {
            // Recap/story: lagu habis = berhenti, jangan lanjut ke radio.
            stop()
            return
        }
        when (_repeat.value) {
            2 -> { player.seekTo(0); player.play() }
            else -> next()
        }
    }

    private fun autoplayRadio() {
        if (!effects.autoplayRadio.value) return
        if (radioAppending) return
        val last = currentSong ?: return
        radioAppending = true
        scope.launch {
            try {
                // SMART QUEUE: radio lagu terakhir + selipan lagu dari artis
                // yang paling sering didengar pengguna (2 radio : 1 personal).
                val radio = runCatching { InnerTube.radio(last.videoId) }.getOrDefault(emptyList())
                val events = library.events.value
                val personal = if (events.size >= 3) {
                    com.serenade.app.data.Stats.topArtists(events, 2).flatMap { (artist, _) ->
                        runCatching { InnerTube.searchSongs(artist) }.getOrDefault(emptyList()).take(6)
                    }
                } else {
                    emptyList()
                }
                val cur = _queue.value
                val seen = cur.map { it.videoId }.toHashSet()
                val radioFresh = radio.filter { seen.add(it.videoId) }
                val personalFresh = personal.filter { seen.add(it.videoId) }
                val merged = ArrayList<Song>()
                var ri = 0
                var pi = 0
                while (ri < radioFresh.size || pi < personalFresh.size) {
                    repeat(2) { if (ri < radioFresh.size) merged.add(radioFresh[ri++]) }
                    if (pi < personalFresh.size) merged.add(personalFresh[pi++])
                }
                if (merged.isNotEmpty()) {
                    _queue.value = cur + merged
                    rebuildOrder(keepCurrent = true)
                    // Lanjut ke lagu baru tepat setelah yang sekarang.
                    val nxt = peekNextIndex()
                    if (nxt != null) {
                        orderPos = order.indexOf(nxt)
                        _index.value = nxt
                        playCurrent()
                    }
                }
            } catch (_: Exception) {
                // Radio gagal: berhenti saja, bukan error keras.
            } finally {
                radioAppending = false
            }
        }
    }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else if (player.playbackState == Player.STATE_IDLE && currentSong != null) {
            playCurrent()
        } else {
            player.play()
            startService()
        }
    }

    /** Set an explicit playback state for synchronized listening rooms. */
    fun setPlaying(playing: Boolean) {
        if (!playing) {
            player.pause()
        } else if (player.playbackState == Player.STATE_IDLE && currentSong != null) {
            playCurrent()
        } else {
            player.playWhenReady = true
            startService()
        }
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceIn(0, player.duration.coerceAtLeast(0)))
        _positionMs.value = ms
    }

    fun toggleShuffle() {
        _shuffle.value = !_shuffle.value
        rebuildOrder(keepCurrent = true)
    }

    fun cycleRepeat() {
        _repeat.value = (_repeat.value + 1) % 3
    }

    fun clearError() {
        _error.value = null
    }

    fun stop() {
        fadeJob?.cancel()
        player.volume = 1f
        playJob?.cancel()
        player.stop()
        player.clearMediaItems()
        _queue.value = emptyList()
        _index.value = -1
        _isPlaying.value = false
        _positionMs.value = 0
        _durationMs.value = 0
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return false
        val n = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(n)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun startService() {
        // startService() biasa, BUKAN startForegroundService(): MediaSessionService
        // mempromosikan diri ke foreground sendiri saat notifikasi media diposting
        // (playback aktif). Kontrak 5 detik startForegroundService bisa dilanggar
        // saat stream masih buffering → ForegroundServiceDidNotStartInTimeException.
        // Aman karena dipanggil dari foreground (aksi putar pengguna).
        runCatching {
            context.startService(Intent(context, PlaybackService::class.java))
        }
    }
}
