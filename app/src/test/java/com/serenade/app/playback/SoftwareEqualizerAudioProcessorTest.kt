package com.serenade.app.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SoftwareEqualizerAudioProcessorTest {
    @Test
    fun emptyInputBeforeAnySamplesDoesNotCopyTheSharedEmptyBufferToItself() {
        val processor = configuredProcessor()
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
    }

    @Test
    fun disabledEqualizerAcceptsEmptyInputAfterReset() {
        val processor = configuredProcessor()
        processor.reset()
        processor.setEnabled(false)
        processor.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
    }

    @Test
    fun emptyInputDoesNotDiscardPendingOutput() {
        val processor = configuredProcessor()
        val samples = byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0)
        processor.queueInput(ByteBuffer.allocateDirect(samples.size).order(ByteOrder.nativeOrder()).apply {
            put(samples)
            flip()
        })
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        val actual = ByteArray(samples.size)
        processor.output.get(actual)
        assertArrayEquals(samples, actual)
    }

    @Test
    fun flatEqualizerStillCopiesAudioAndDrainsAtEndOfStream() {
        val processor = configuredProcessor()
        val samples = byteArrayOf(1, 0, 2, 0)
        processor.queueInput(ByteBuffer.allocateDirect(samples.size).order(ByteOrder.nativeOrder()).apply {
            put(samples)
            flip()
        })
        val actual = ByteArray(samples.size)
        processor.output.get(actual)
        assertArrayEquals(samples, actual)
        processor.queueEndOfStream()
        org.junit.Assert.assertTrue(processor.isEnded)
    }

    private fun configuredProcessor() = SoftwareEqualizerAudioProcessor().apply {
        configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        flush()
    }
}
