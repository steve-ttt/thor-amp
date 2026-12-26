package com.thoramp.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Stereo/multi-channel Peaking EQ Biquad Filter (Audio EQ Cookbook, Direct Form II Transposed).
 * Uses Double precision internally to guarantee rock-solid stability down to 60 Hz.
 */
class BiquadFilter(private val maxChannels: Int = 8) {

    // Coefficients are configured and consumed on the audio processing thread only.
    // Keeping them non-volatile avoids memory barriers on every sample.
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var bypass = true

    private val z1 = DoubleArray(maxChannels)
    private val z2 = DoubleArray(maxChannels)

    fun configurePeaking(
        sampleRate: Float,
        centerFreqHz: Float,
        gainDb: Float,
        q: Float = 1.41f
    ) {
        if (sampleRate <= 0f || abs(gainDb) < 0.05f) {
            b0 = 1.0
            b1 = 0.0
            b2 = 0.0
            a1 = 0.0
            a2 = 0.0
            bypass = true
            return
        }

        val clampedFreq = centerFreqHz.coerceIn(20f, sampleRate * 0.45f)
        val clampedGain = gainDb.coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB)

        val a = 10.0.pow(clampedGain / 40.0)
        val omega = 2.0 * PI * clampedFreq / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q.toDouble())

        val nb0 = 1.0 + alpha * a
        val nb1 = -2.0 * cosW
        val nb2 = 1.0 - alpha * a
        val na0 = 1.0 + alpha / a
        val na1 = -2.0 * cosW
        val na2 = 1.0 - alpha / a

        b0 = nb0 / na0
        b1 = nb1 / na0
        b2 = nb2 / na0
        a1 = na1 / na0
        a2 = na2 / na0
        bypass = false
    }

    fun processSample(input: Float, channel: Int): Float {
        if (bypass) return input
        val ch = channel.coerceIn(0, maxChannels - 1)
        val x = input.toDouble()
        val y = b0 * x + z1[ch]
        z1[ch] = b1 * x - a1 * y + z2[ch]
        z2[ch] = b2 * x - a2 * y
        return y.toFloat()
    }

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    /** Exact frequency response in dB at [freqHz] for plotting or DSP verification. */
    fun magnitudeDbAt(freqHz: Float, sampleRate: Float): Float {
        if (bypass || sampleRate <= 0f) return 0f
        val omega = 2.0 * PI * freqHz / sampleRate
        val cos1 = cos(omega)
        val sin1 = sin(omega)
        val cos2 = cos(2.0 * omega)
        val sin2 = sin(2.0 * omega)

        val numRe = b0 + b1 * cos1 + b2 * cos2
        val numIm = -(b1 * sin1 + b2 * sin2)
        val denRe = 1.0 + a1 * cos1 + a2 * cos2
        val denIm = -(a1 * sin1 + a2 * sin2)

        val mag = sqrt((numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm).coerceAtLeast(1e-20))
        return (20.0 * log10(mag.coerceAtLeast(1e-10))).toFloat()
    }
}
