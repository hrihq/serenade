package com.serenade.app.playback

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * BassBoost / Virtualizer
 * memakai efek sistem bila ROM menyediakannya.
 *
 * Semua panggilan API efek dibungkus runCatching — sebagian perangkat
 * tidak menyediakan efek tertentu; UI menampilkan "tidak tersedia".
 */
class AudioEffects(context: Context) {

    companion object {
        private const val TAG = "SerenadeAudio"
    }

    private val prefs = context.getSharedPreferences("serenade_settings", Context.MODE_PRIVATE)

    private val _bassOn = MutableStateFlow(prefs.getBoolean("bass_on", false))
    val bassOn: StateFlow<Boolean> = _bassOn
    private val _bassStrength = MutableStateFlow(prefs.getInt("bass_strength", 600))
    val bassStrength: StateFlow<Int> = _bassStrength

    private val _virtOn = MutableStateFlow(prefs.getBoolean("virt_on", false))
    val virtOn: StateFlow<Boolean> = _virtOn
    private val _virtStrength = MutableStateFlow(prefs.getInt("virt_strength", 500))
    val virtStrength: StateFlow<Int> = _virtStrength

    private val _autoplayRadio = MutableStateFlow(prefs.getBoolean("autoplay_radio", true))
    val autoplayRadio: StateFlow<Boolean> = _autoplayRadio

    /** Peralihan halus antar lagu: volume turun di detik akhir, naik di awal lagu berikutnya. */
    private val _smoothTransition = MutableStateFlow(prefs.getBoolean("smooth_transition", true))
    val smoothTransition: StateFlow<Boolean> = _smoothTransition

    /** Notifikasi melayang saat ganti lagu & preview lagu berikutnya. */
    private val _trackChangeNotification = MutableStateFlow(prefs.getBoolean("track_change_notification", true))
    val trackChangeNotification: StateFlow<Boolean> = _trackChangeNotification

    /** Lewati hening / potong keheningan otomatis bawaan ExoPlayer. */
    private val _skipSilence = MutableStateFlow(prefs.getBoolean("skip_silence", false))
    val skipSilence: StateFlow<Boolean> = _skipSilence

    /** Ketuk 2x cover art untuk seek -10s / +10s. */
    private val _doubleTapSeek = MutableStateFlow(prefs.getBoolean("double_tap_seek", true))
    val doubleTapSeek: StateFlow<Boolean> = _doubleTapSeek

    /** Goyang HP untuk putar lagu acak. */
    private val _shakeToShuffle = MutableStateFlow(prefs.getBoolean("shake_to_shuffle", false))
    val shakeToShuffle: StateFlow<Boolean> = _shakeToShuffle

    /** Mode hemat kuota (ambil bitrate hemat di jaringan seluler). */
    private val _dataSaver = MutableStateFlow(prefs.getBoolean("data_saver", false))
    val dataSaver: StateFlow<Boolean> = _dataSaver

    /** Smart pre-cache: otomatis download 1 lagu berikutnya di antrean. */
    private val _smartPreCache = MutableStateFlow(prefs.getBoolean("smart_pre_cache", true))
    val smartPreCache: StateFlow<Boolean> = _smartPreCache

    private var exoPlayerRef: ExoPlayer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var boundSessionId = -1

    fun attach(player: ExoPlayer) {
        exoPlayerRef = player
        player.skipSilenceEnabled = _skipSilence.value
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                bind(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Sebagian ROM baru mengizinkan efek ketika audio benar-benar
                // mengalir. Bila belum terikat, coba lagi saat playback mulai.
                if (isPlaying && boundSessionId != player.audioSessionId) bind(player.audioSessionId)
            }
        })
        val id = player.audioSessionId
        if (id > 0) bind(id)
    }

    private fun bind(sessionId: Int) {
        if (sessionId <= 0) return
        if (boundSessionId == sessionId) return
        release()
        boundSessionId = sessionId
        bassBoost = createEffect(sessionId, "BassBoost") { BassBoost(0, it) }?.apply {
            runCatching {
                enabled = _bassOn.value
                setStrength(_bassStrength.value.toShort())
            }
        }
        virtualizer = createEffect(sessionId, "Virtualizer") { Virtualizer(0, it) }?.apply {
            runCatching {
                enabled = _virtOn.value
                setStrength(_virtStrength.value.toShort())
            }
        }
    }

    /**
     * Coba ikat efek ke audio session player. Bila perangkat menolak (umum di
     * beberapa ROM yang mengunci efek per-session), jatuh ke output mix global
     * (session 0) supaya efek tetap tersedia dan berfungsi.
     */
    private fun <T : AudioEffect> createEffect(
        sessionId: Int,
        name: String,
        create: (Int) -> T,
    ): T? {
        val specific = runCatching { create(sessionId) }
        if (specific.isSuccess) return specific.getOrNull()
        Log.w(TAG, "$name session=$sessionId ditolak: ${specific.exceptionOrNull()?.message}; coba output mix")
        val global = runCatching { create(0) }
        if (global.isFailure) {
            Log.e(TAG, "$name output-mix gagal: ${global.exceptionOrNull()?.message}")
        }
        return global.getOrNull()
    }

    // ── Setter (persist + terap langsung) ─────────────────────────────────

    fun setBassOn(on: Boolean) {
        _bassOn.value = on
        prefs.edit().putBoolean("bass_on", on).apply()
        runCatching { bassBoost?.enabled = on }
    }

    fun setBassStrength(v: Int) {
        _bassStrength.value = v
        prefs.edit().putInt("bass_strength", v).apply()
        runCatching { bassBoost?.setStrength(v.toShort()) }
    }

    fun setVirtOn(on: Boolean) {
        _virtOn.value = on
        prefs.edit().putBoolean("virt_on", on).apply()
        runCatching { virtualizer?.enabled = on }
    }

    fun setVirtStrength(v: Int) {
        _virtStrength.value = v
        prefs.edit().putInt("virt_strength", v).apply()
        runCatching { virtualizer?.setStrength(v.toShort()) }
    }

    fun setSmoothTransition(on: Boolean) {
        _smoothTransition.value = on
        prefs.edit().putBoolean("smooth_transition", on).apply()
    }

    fun setAutoplayRadio(on: Boolean) {
        _autoplayRadio.value = on
        prefs.edit().putBoolean("autoplay_radio", on).apply()
    }

    fun setTrackChangeNotification(on: Boolean) {
        _trackChangeNotification.value = on
        prefs.edit().putBoolean("track_change_notification", on).apply()
    }

    fun setSkipSilence(on: Boolean) {
        _skipSilence.value = on
        prefs.edit().putBoolean("skip_silence", on).apply()
        exoPlayerRef?.skipSilenceEnabled = on
    }

    fun setDoubleTapSeek(on: Boolean) {
        _doubleTapSeek.value = on
        prefs.edit().putBoolean("double_tap_seek", on).apply()
    }

    fun setShakeToShuffle(on: Boolean) {
        _shakeToShuffle.value = on
        prefs.edit().putBoolean("shake_to_shuffle", on).apply()
    }

    fun setDataSaver(on: Boolean) {
        _dataSaver.value = on
        prefs.edit().putBoolean("data_saver", on).apply()
    }

    fun setSmartPreCache(on: Boolean) {
        _smartPreCache.value = on
        prefs.edit().putBoolean("smart_pre_cache", on).apply()
    }

    private fun release() {
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        bassBoost = null
        virtualizer = null
        boundSessionId = -1
    }

}
