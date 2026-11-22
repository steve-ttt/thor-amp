package com.thoramp.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class BiquadFilterTest {

    private val sampleRate = 44100f

    @Test
    fun unityGainPassesSignalUnchanged() {
        val filter = BiquadFilter()
        filter.configurePeaking(sampleRate, 1000f, 0f)
        for (i in 0 until 200) {
            val sample = sin(2.0 * PI * 1000.0 * i / sampleRate).toFloat()
            assertEquals(sample, filter.processSample(sample, 0), 1e-6f)
        }
    }

    @Test
    fun peakingBoostIncreasesTargetFrequencyWithinTolerance() {
        val filter = BiquadFilter()
        filter.configurePeaking(sampleRate, 1000f, 12f, q = 1.41f)

        val measuredAt1k = measureGainDb(filter, 1000f)
        filter.reset()
        val measuredAt60 = measureGainDb(filter, 60f)

        assertEquals(12f, measuredAt1k, 0.35f)
        assertTrue("Low frequency should be largely unaffected, got $measuredAt60 dB", abs(measuredAt60) < 0.5f)
        assertEquals(12f, filter.magnitudeDbAt(1000f, sampleRate), 0.1f)
    }

    @Test
    fun peakingCutAttenuatesTargetFrequency() {
        val filter = BiquadFilter()
        filter.configurePeaking(sampleRate, 3000f, -12f, q = 1.41f)

        val measuredAt3k = measureGainDb(filter, 3000f)
        assertEquals(-12f, measuredAt3k, 0.35f)
    }

    @Test
    fun lowFrequency60HzFilterRemainsStableOverLongRun() {
        val filter = BiquadFilter()
        filter.configurePeaking(sampleRate, 60f, 12f, q = 1.41f)
        var last = 0f
        for (i in 0 until 100_000) {
            val s = 0.2f * sin(2.0 * PI * 60.0 * i / sampleRate).toFloat()
            last = filter.processSample(s, 0)
            assertFalse("Filter diverged to NaN at sample $i", last.isNaN())
            assertFalse("Filter diverged to Inf at sample $i", last.isInfinite())
        }
        assertTrue("Output magnitude should remain bounded", abs(last) < 2.0f)
    }

    private fun measureGainDb(filter: BiquadFilter, freqHz: Float): Float {
        val totalSamples = 8192
        val settleSamples = 2048
        var inSumSq = 0.0
        var outSumSq = 0.0
        for (i in 0 until totalSamples) {
            val x = 0.25f * sin(2.0 * PI * freqHz * i / sampleRate).toFloat()
            val y = filter.processSample(x, 0)
            if (i >= settleSamples) {
                inSumSq += x * x
                outSumSq += y * y
            }
        }
        val inRms = sqrt(inSumSq / (totalSamples - settleSamples))
        val outRms = sqrt(outSumSq / (totalSamples - settleSamples))
        return (20.0 * log10(outRms / inRms)).toFloat()
    }
}
