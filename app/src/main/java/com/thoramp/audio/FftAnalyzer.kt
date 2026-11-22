package com.thoramp.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin Radix-2 FFT + classic Winamp 19-band logarithmic spectrum analyzer
 * and oscilloscope sampler. Operates directly on our own PCM playback stream so
 * Thor-Amp NEVER needs the creepy RECORD_AUDIO microphone permission!
 */
class FftAnalyzer(
    val fftSize: Int = 1024,
    val bandCount: Int = 19,
    val waveformPoints: Int = 76
) {
    init {
        require(fftSize > 0 && (fftSize and (fftSize - 1)) == 0) { "fftSize must be power of 2" }
    }

    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)

    private val smoothedBands = FloatArray(bandCount)
    private val peakCaps = FloatArray(bandCount)
    private val peakHoldCounters = IntArray(bandCount)

    /**
     * Analyzes [pcmMono] (length >= [fftSize], values in -1..1) at [sampleRate] Hz
     * and returns a fresh immutable [VisualizerSnapshot].
     */
    fun analyze(pcmMono: FloatArray, sampleRate: Int): VisualizerSnapshot {
        val sr = if (sampleRate > 0) sampleRate else 44100
        val count = minOf(pcmMono.size, fftSize)

        for (i in 0 until fftSize) {
            val s = if (i < count) pcmMono[i] else 0f
            real[i] = s * hannWindow[i]
            imag[i] = 0f
        }

        fftInPlace(real, imag)

        // Compute 19 logarithmically spaced bands from ~55 Hz to min(16500 Hz, Nyquist)
        val nyquist = sr / 2f
        val minFreq = 55f
        val maxFreq = minOf(16500f, nyquist * 0.95f)
        val ratio = (maxFreq / minFreq).toDouble()
        val binHz = sr.toFloat() / fftSize.toFloat()
        val halfBins = fftSize / 2

        val rawBands = FloatArray(bandCount)
        for (b in 0 until bandCount) {
            val fStart = (minFreq * ratio.pow(b.toDouble() / bandCount)).toFloat()
            val fEnd = (minFreq * ratio.pow((b + 1).toDouble() / bandCount)).toFloat()

            val binStart = (fStart / binHz).toInt().coerceIn(1, halfBins - 1)
            val binEnd = maxOf(binStart, (fEnd / binHz).toInt().coerceIn(1, halfBins - 1))

            var peakMag = 0f
            for (k in binStart..binEnd) {
                val re = real[k]
                val im = imag[k]
                // Compensate Hann window coherent gain (~0.5) & N/2 scaling
                val mag = sqrt(re * re + im * im) / (fftSize * 0.25f)
                if (mag > peakMag) peakMag = mag
            }

            // Convert amplitude to 0..1 with -58 dB floor and slight high-frequency tilt like classic Winamp
            val db = if (peakMag > 1e-6f) 20f * log10(peakMag) else -100f
            val tiltDb = b * 0.35f
            val normalized = ((db + tiltDb + 58f) / 58f).coerceIn(0f, 1f)
            rawBands[b] = normalized
        }

        // Smooth bars (fast attack, vintage Winamp decay) + gravity peak-hold dots
        for (b in 0 until bandCount) {
            val target = rawBands[b]
            smoothedBands[b] = if (target >= smoothedBands[b]) {
                smoothedBands[b] * 0.25f + target * 0.75f
            } else {
                maxOf(target, smoothedBands[b] - 0.075f)
            }

            if (smoothedBands[b] >= peakCaps[b]) {
                peakCaps[b] = smoothedBands[b]
                peakHoldCounters[b] = 8
            } else if (peakHoldCounters[b] > 0) {
                peakHoldCounters[b]--
            } else {
                peakCaps[b] = maxOf(0f, peakCaps[b] - 0.035f)
            }
        }

        // Downsample raw waveform for classic oscilloscope display
        val waveform = FloatArray(waveformPoints)
        val stride = maxOf(1, count / waveformPoints)
        for (i in 0 until waveformPoints) {
            val idx = (i * stride).coerceAtMost(count - 1)
            waveform[i] = if (idx >= 0) pcmMono[idx].coerceIn(-1f, 1f) else 0f
        }

        return VisualizerSnapshot(
            bands = smoothedBands.copyOf(),
            peaks = peakCaps.copyOf(),
            waveform = waveform,
            isActive = true
        )
    }

    fun decayToIdle(): VisualizerSnapshot {
        var anyNonZero = false
        for (b in 0 until bandCount) {
            smoothedBands[b] = maxOf(0f, smoothedBands[b] - 0.1f)
            peakCaps[b] = maxOf(0f, peakCaps[b] - 0.06f)
            if (smoothedBands[b] > 0.001f || peakCaps[b] > 0.001f) anyNonZero = true
        }
        return VisualizerSnapshot(
            bands = smoothedBands.copyOf(),
            peaks = peakCaps.copyOf(),
            waveform = FloatArray(waveformPoints),
            isActive = anyNonZero
        )
    }

    fun reset() {
        smoothedBands.fill(0f)
        peakCaps.fill(0f)
        peakHoldCounters.fill(0)
    }

    companion object {
        fun fftInPlace(real: FloatArray, imag: FloatArray) {
            val n = real.size
            // Bit-reversal permutation
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    val tr = real[i]; real[i] = real[j]; real[j] = tr
                    val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
                }
            }

            // Cooley-Tukey butterflies
            var len = 2
            while (len <= n) {
                val half = len shr 1
                val angle = -2.0 * PI / len
                val wStepRe = cos(angle).toFloat()
                val wStepIm = sin(angle).toFloat()
                var i = 0
                while (i < n) {
                    var wRe = 1f
                    var wIm = 0f
                    for (k in 0 until half) {
                        val uRe = real[i + k]
                        val uIm = imag[i + k]
                        val vRe = real[i + k + half] * wRe - imag[i + k + half] * wIm
                        val vIm = real[i + k + half] * wIm + imag[i + k + half] * wRe
                        real[i + k] = uRe + vRe
                        imag[i + k] = uIm + vIm
                        real[i + k + half] = uRe - vRe
                        imag[i + k + half] = uIm - vIm
                        val nextRe = wRe * wStepRe - wIm * wStepIm
                        wIm = wRe * wStepIm + wIm * wStepRe
                        wRe = nextRe
                    }
                    i += len
                }
                len = len shl 1
            }
        }
    }
}

data class VisualizerSnapshot(
    val bands: FloatArray = FloatArray(19),
    val peaks: FloatArray = FloatArray(19),
    val waveform: FloatArray = FloatArray(76),
    val isActive: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerSnapshot) return false
        return isActive == other.isActive &&
            bands.contentEquals(other.bands) &&
            peaks.contentEquals(other.peaks) &&
            waveform.contentEquals(other.waveform)
    }

    override fun hashCode(): Int {
        var result = bands.contentHashCode()
        result = 31 * result + peaks.contentHashCode()
        result = 31 * result + waveform.contentHashCode()
        result = 31 * result + isActive.hashCode()
        return result
    }
}
