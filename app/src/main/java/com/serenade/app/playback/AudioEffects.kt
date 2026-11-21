package com.serenade.app.playback

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Efek audio sistem (Equalizer / BassBoost / Virtualizer) terikat ke
 * audio session ExoPlayer. Setting persisten di SharedPreferences;
 * bind ulang otomatis saat audio session berganti.
 *
 * Semua panggilan API efek dibungkus runCatching — sebagian perangkat
 * tidak menyediakan efek tertentu; UI menampilkan "tidak tersedia".
 */
class AudioEffects(context: Context) {

    companion object {
        private const val TAG = "SerenadeEQ"
    }

    data class EqInfo(
        val bandFreqsHz: List<Int>,
        val minLevel: Int,
        val maxLevel: Int,
        val presetNames: List<String>,
    )

    private val prefs = context.getSharedPreferences("serenade_settings", Context.MODE_PRIVATE)

    private val _eqOn = MutableStateFlow(prefs.getBoolean("eq_on", false))
    val eqOn: StateFlow<Boolean> = _eqOn
    private val _eqPreset = MutableStateFlow(prefs.getInt("eq_preset", -1)) // -1 = custom
    val eqPreset: StateFlow<Int> = _eqPreset
    private val _eqBands = MutableStateFlow(loadBands())
    val eqBands: StateFlow<List<Int>> = _eqBands
    private val _eqInfo = MutableStateFlow<EqInfo?>(null)
    val eqInfo: StateFlow<EqInfo?> = _eqInfo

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

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    fun attach(player: ExoPlayer) {
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                bind(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Sebagian ROM baru mengizinkan efek ketika audio benar-benar
                // mengalir. Bila belum terikat, coba lagi saat playback mulai.
                if (isPlaying && _eqInfo.value == null) bind(player.audioSessionId)
            }
        })
        val id = player.audioSessionId
        if (id > 0) bind(id)
    }

    private fun bind(sessionId: Int) {
        if (sessionId <= 0) return
        release()
        val eq = createEffect(sessionId, "Equalizer") { Equalizer(0, it) }
        if (eq != null) {
            equalizer = eq
            runCatching {
                val nBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val freqs = (0 until nBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
                val presets = (0 until eq.numberOfPresets.toInt()).map {
                    runCatching { eq.getPresetName(it.toShort()) }.getOrDefault("Preset ${it + 1}")
                }
                _eqInfo.value = EqInfo(freqs, range[0].toInt(), range[1].toInt(), presets)
                if (_eqBands.value.size != nBands) {
                    _eqBands.value = (0 until nBands).map { eq.getBandLevel(it.toShort()).toInt() }
                }
                eq.enabled = _eqOn.value
                applyEq()
            }.onFailure { Log.w(TAG, "Equalizer baca properti gagal", it) }
        }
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
     * (session 0) supaya equalizer tetap tersedia dan berfungsi.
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

    private fun applyEq() {
        val eq = equalizer ?: return
        runCatching {
            val p = _eqPreset.value
            if (p >= 0) {
                eq.usePreset(p.toShort())
            } else {
                _eqBands.value.forEachIndexed { b, level ->
                    eq.setBandLevel(b.toShort(), level.toShort())
                }
            }
        }
    }

    // ── Setter (persist + terap langsung) ─────────────────────────────────

    fun setEqOn(on: Boolean) {
        _eqOn.value = on
        prefs.edit().putBoolean("eq_on", on).apply()
        runCatching { equalizer?.enabled = on }
    }

    fun setEqPreset(i: Int) {
        _eqPreset.value = i
        prefs.edit().putInt("eq_preset", i).apply()
        runCatching {
            val eq = equalizer ?: return
            if (i >= 0) {
                eq.usePreset(i.toShort())
                _eqBands.value = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
                persistBands()
            } else {
                applyEq()
            }
        }
    }

    fun setBand(b: Int, level: Int) {
        val list = _eqBands.value.toMutableList()
        if (b !in list.indices) return
        list[b] = level
        _eqBands.value = list
        _eqPreset.value = -1
        prefs.edit().putInt("eq_preset", -1).apply()
        persistBands()
        runCatching { equalizer?.setBandLevel(b.toShort(), level.toShort()) }
    }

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

    private fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    private fun loadBands(): List<Int> =
        prefs.getString("eq_bands", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }

    private fun persistBands() {
        prefs.edit().putString("eq_bands", _eqBands.value.joinToString(",").toString()).apply()
    }
}
