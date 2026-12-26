package com.thoramp.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class VisualizerPipelineTest {

    @Test
    fun disabledTapIgnoresSamples() {
        val tap = VisualizerTap(capacity = 8)
        assertFalse(tap.isEnabled)
        tap.push(1f)
        val out = FloatArray(4)
        assertEquals(0L, tap.copyLatest(out))
        assertTrue(out.all { it == 0f })
    }

    @Test
    fun enabledTapReturnsLatestSamplesInChronologicalOrderAcrossWrap() {
        val tap = VisualizerTap(capacity = 8)
        tap.isEnabled = true
        for (i in 1..12) tap.push(i.toFloat())
        val out = FloatArray(4)
        assertEquals(12L, tap.copyLatest(out))
        assertEquals(listOf(9f, 10f, 11f, 12f), out.toList())
    }

    @Test
    fun tapZeroPadsBeforeEnoughSamplesExist() {
        val tap = VisualizerTap(capacity = 8)
        tap.isEnabled = true
        tap.push(1f)
        tap.push(2f)
        tap.push(3f)
        val out = FloatArray(4)
        tap.copyLatest(out)
        assertEquals(listOf(0f, 1f, 2f, 3f), out.toList())
    }

    @Test
    fun tapResetClearsHistory() {
        val tap = VisualizerTap(capacity = 8)
        tap.isEnabled = true
        tap.push(1f)
        tap.push(2f)
        tap.reset()
        assertEquals(0L, tap.samplesWritten)
        val out = FloatArray(2)
        tap.copyLatest(out)
        assertEquals(listOf(0f, 0f), out.toList())
    }

    @Test
    fun pumpOnlyAnalyzesWhenNewSamplesArrive() {
        val tap = VisualizerTap(capacity = 4096)
        val pump = VisualizerPump(tap, FftAnalyzer(fftSize = 1024, bandCount = 19))

        assertNull("No audio yet should not publish", pump.analyzeLatest(44100))

        tap.isEnabled = true
        repeat(1024) { tap.push(0.1f) }
        assertNotNull("New samples should produce a snapshot", pump.analyzeLatest(44100))
        assertNull("Unchanged samples should be skipped", pump.analyzeLatest(44100))

        repeat(512) { tap.push(0.2f) }
        assertNotNull("More samples should produce a new snapshot", pump.analyzeLatest(44100))

        // Resetting then refilling to the same sample count must still trigger analysis.
        tap.reset()
        repeat(1536) { tap.push(0.2f) }
        assertNotNull("Refilled frame after reset should be analyzed", pump.analyzeLatest(44100))
    }

    @Test
    fun pumpDetectsSineToneThroughTap() {
        val sr = 44100
        val tap = VisualizerTap(capacity = 4096)
        tap.isEnabled = true
        val analyzer = FftAnalyzer(fftSize = 1024, bandCount = 19)
        val pump = VisualizerPump(tap, analyzer)
        var snapshot: VisualizerSnapshot? = null
        // Run a few consecutive frames of the steady sine tone so smoothing settles.
        for (round in 0 until 5) {
            repeat(1024) { i ->
                val sampleIndex = round * 1024 + i
                tap.push(0.8f * sin(2.0 * PI * 1000.0 * sampleIndex / sr).toFloat())
            }
            snapshot = pump.analyzeLatest(sr)
            assertNotNull(snapshot)
        }
        val peakIdx = snapshot!!.bands.indices.maxByOrNull { snapshot.bands[it] } ?: -1
        assertTrue("Expected 1kHz peak around band 8..11, got $peakIdx", peakIdx in 8..11)
    }

    @Test
    fun audioProcessorCapturesPcmWithoutPublishingOnAudioThread() {
        val processor = ThorAudioProcessor()
        processor.visualizerTap.isEnabled = true
        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val before = ThorDspBus.visualizer.value
        val frames = 256
        val buffer = ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames * 2) { buffer.putShort(0) }
        buffer.flip()

        processor.queueInput(buffer)

        assertEquals(frames.toLong(), processor.visualizerTap.samplesWritten)
        assertSame(
            "FFT publication must never happen synchronously inside queueInput",
            before,
            ThorDspBus.visualizer.value
        )
        processor.flush()
        processor.reset()
    }

    @Test
    fun uiActiveFlagReflectsLifecycleUpdates() {
        ThorDspBus.setUiActive(true)
        assertTrue(ThorDspBus.uiActive.value)
        ThorDspBus.setUiActive(false)
        assertFalse(ThorDspBus.uiActive.value)
    }
}
