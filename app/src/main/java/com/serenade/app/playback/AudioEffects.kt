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
 * Equalizer software selalu tersedia untuk PCM; BassBoost / Virtualizer tetap
 * memakai efek sistem bila ROM menyediakannya.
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

    val softwareEqualizer = SoftwareEqualizerAudioProcessor()

    private val _eqOn = MutableStateFlow(prefs.getBoolean("eq_on", true))
    val eqOn: StateFlow<Boolean> = _eqOn
    private val _eqPreset = MutableStateFlow(prefs.getInt("eq_preset", -1)) // -1 = custom
    val eqPreset: StateFlow<Int> = _eqPreset
    private val _eqBands = MutableStateFlow(loadBands())
    val eqBands: StateFlow<List<Int>> = _eqBands
    private val _eqInfo = MutableStateFlow(
        EqInfo(
            listOf(60, 250, 1000, 4000, 12000),
            -1200,
            1200,
            listOf("Flat", "Bass", "Treble", "Vocal", "Dance"),
        ),
    )
    val eqInfo: StateFlow<EqInfo> = _eqInfo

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

    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var boundSessionId = -1

    init {
        softwareEqualizer.setEnabled(_eqOn.value)
        softwareEqualizer.setLevels(_eqBands.value)
    }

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
        softwareEqualizer.setEnabled(_eqOn.value)
        softwareEqualizer.setLevels(_eqBands.value)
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

    // ── Setter (persist + terap langsung) ─────────────────────────────────

    fun setEqOn(on: Boolean) {
        _eqOn.value = on
        prefs.edit().putBoolean("eq_on", on).apply()
        softwareEqualizer.setEnabled(on)
    }

    fun setEqPreset(i: Int) {
        _eqPreset.value = i
        prefs.edit().putInt("eq_preset", i).apply()
        _eqBands.value = presetLevels(i)
        persistBands()
        softwareEqualizer.setLevels(_eqBands.value)
    }

    fun setBand(b: Int, level: Int) {
        val list = _eqBands.value.toMutableList()
        if (b !in list.indices) return
        list[b] = level
        _eqBands.value = list
        _eqPreset.value = -1
        prefs.edit().putInt("eq_preset", -1).apply()
        persistBands()
        softwareEqualizer.setLevels(list)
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
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        bassBoost = null
        virtualizer = null
        boundSessionId = -1
    }

    private fun loadBands(): List<Int> =
        prefs.getString("eq_bands", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }
            .takeIf { it.size == SoftwareEqualizerAudioProcessor.BAND_COUNT }
            ?: SoftwareEqualizerAudioProcessor.DEFAULT_LEVELS

    private fun presetLevels(index: Int): List<Int> = when (index) {
        1 -> listOf(650, 400, 0, -150, -250)
        2 -> listOf(-250, -100, 0, 400, 650)
        3 -> listOf(-150, 0, 350, 550, 150)
        4 -> listOf(450, 100, -100, 400, 550)
        else -> SoftwareEqualizerAudioProcessor.DEFAULT_LEVELS
    }

    private fun persistBands() {
        prefs.edit().putString("eq_bands", _eqBands.value.joinToString(",").toString()).apply()
    }
}
