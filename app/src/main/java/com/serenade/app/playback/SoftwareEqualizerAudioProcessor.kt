package com.serenade.app.playback

import androidx.media3.common.C
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.exp
import kotlin.math.PI

/** A small PCM equalizer that does not depend on vendor AudioEffect support. */
@OptIn(UnstableApi::class)
class SoftwareEqualizerAudioProcessor : BaseAudioProcessor() {
    @Volatile private var enabled = true
    @Volatile private var gains = FloatArray(BAND_COUNT) { 1f }
    private var low = FloatArray(0)
    private var crossoverAlpha = floatArrayOf()

    fun setEnabled(value: Boolean) { enabled = value }

    fun setLevels(value: List<Int>) {
        gains = FloatArray(BAND_COUNT) { band ->
            exp((value.getOrElse(band) { 0 }).coerceIn(-1200, 1200) / 2000f * LN10)
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) return AudioProcessor.AudioFormat.NOT_SET
        return if (inputAudioFormat.channelCount > 0 && inputAudioFormat.sampleRate > 0) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 also queues EMPTY_BUFFER while polling/draining the pipeline.
        // Before the first allocation it is also BaseAudioProcessor's output buffer;
        // put(inputBuffer) would then attempt to copy the buffer to itself.
        if (!inputBuffer.hasRemaining()) return
        val bytes = inputBuffer.remaining()
        val output = replaceOutputBuffer(bytes)
        val input = inputBuffer.order(java.nio.ByteOrder.nativeOrder())
        val gainsSnapshot = gains
        if (!enabled || gainsSnapshot.all { it == 1f }) {
            if (filterRunning) low.fill(0f)
            filterRunning = false
            output.put(input)
            output.flip()
            return
        }
        filterRunning = true
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (input.hasRemaining()) output.putFloat(process(input.getFloat(), gainsSnapshot))
        } else {
            while (input.remaining() >= 2) {
                val sample = input.getShort().toFloat() / Short.MAX_VALUE
                val processed = process(sample, gainsSnapshot)
                output.putShort((processed * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        }
        output.flip()
    }

    private fun process(sample: Float, gains: FloatArray): Float {
        val channel = nextChannel
        nextChannel++
        if (nextChannel == inputAudioFormat.channelCount) nextChannel = 0
        var lowerBand = 0f
        var result = 0f
        for (crossover in 0 until BAND_COUNT - 1) {
            val slot = channel * (BAND_COUNT - 1) + crossover
            val lowPass = low[slot] + crossoverAlpha[crossover] * (sample - low[slot])
            low[slot] = lowPass
            val band = lowPass - lowerBand
            result += band * gains[crossover]
            lowerBand = lowPass
        }
        val highBand = sample - lowerBand
        result += highBand * gains[BAND_COUNT - 1]
        return result.coerceIn(-1f, 1f)
    }

    private var nextChannel = 0
    private var filterRunning = false

    override fun onFlush() {
        nextChannel = 0
        filterRunning = false
        low = FloatArray(inputAudioFormat.channelCount.coerceAtLeast(0) * (BAND_COUNT - 1))
        crossoverAlpha = if (inputAudioFormat.sampleRate > 0) CROSSOVERS.map { frequency ->
            val bounded = frequency.coerceAtMost((inputAudioFormat.sampleRate * 0.45f).toInt())
            (1.0 - exp(-2.0 * PI * bounded / inputAudioFormat.sampleRate)).toFloat()
        }.toFloatArray() else floatArrayOf()
    }

    override fun onReset() {
        low = FloatArray(0)
        crossoverAlpha = floatArrayOf()
    }

    companion object {
        const val BAND_COUNT = 5
        val DEFAULT_LEVELS = List(BAND_COUNT) { 0 }
        private const val LN10 = 2.3025851f
        private val CROSSOVERS = intArrayOf(125, 500, 2000, 8000)
    }
}
