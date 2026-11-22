package com.thoramp.audio

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class FftAnalyzerTest {

    @Test
    fun pure1kHzSinePeaksInMidBand() {
        val analyzer = FftAnalyzer(fftSize = 1024, bandCount = 19)
        val sr = 44100
        val pcm = FloatArray(1024) { i ->
            0.8f * sin(2.0 * PI * 1000.0 * i / sr).toFloat()
        }

        // Run a couple frames so smoothing settles
        var snap = analyzer.analyze(pcm, sr)
        repeat(4) { snap = analyzer.analyze(pcm, sr) }

        val peakIdx = snap.bands.indices.maxByOrNull { snap.bands[it] } ?: -1
        // 1000 Hz on 55..16500 Hz log scale over 19 bands is around band 9..10
        assertTrue("Expected 1kHz peak around band 8..11, got $peakIdx", peakIdx in 8..11)
        assertTrue("Peak bar should be high (>0.6), got ${snap.bands[peakIdx]}", snap.bands[peakIdx] > 0.6f)
        assertTrue("Lowest bass band should be very low (<0.2), got ${snap.bands[0]}", snap.bands[0] < 0.2f)
    }

    @Test
    fun silenceProducesZeroBands() {
        val analyzer = FftAnalyzer()
        val snap = analyzer.analyze(FloatArray(1024), 44100)
        assertTrue("All bands should be 0 for silence", snap.bands.all { it == 0f })
    }
}
