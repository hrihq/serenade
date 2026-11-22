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

    /** Tampilkan dynamic island notifikasi preview lagu berikutnya saat mendekati akhir putar. */
    private val _nextTrackPreview = MutableStateFlow(prefs.getBoolean("next_track_preview", true))
    val nextTrackPreview: StateFlow<Boolean> = _nextTrackPreview

    private val _dynamicIslandPlayer = MutableStateFlow(prefs.getBoolean("dynamic_island_player", true))
    val dynamicIslandPlayer: StateFlow<Boolean> = _dynamicIslandPlayer

    private val _systemIslandOverlay = MutableStateFlow(prefs.getBoolean("system_island_overlay", false))
    val systemIslandOverlay: StateFlow<Boolean> = _systemIslandOverlay

    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var boundSessionId = -1

    fun attach(player: ExoPlayer) {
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

    fun setNextTrackPreview(on: Boolean) {
        _nextTrackPreview.value = on
        prefs.edit().putBoolean("next_track_preview", on).apply()
    }

    fun setDynamicIslandPlayer(on: Boolean) {
        _dynamicIslandPlayer.value = on
        prefs.edit().putBoolean("dynamic_island_player", on).apply()
    }

    fun setSystemIslandOverlay(on: Boolean) {
        _systemIslandOverlay.value = on
        prefs.edit().putBoolean("system_island_overlay", on).apply()
    }

    private fun release() {
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        bassBoost = null
        virtualizer = null
        boundSessionId = -1
    }

}
