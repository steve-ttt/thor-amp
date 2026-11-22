package com.thoramp.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Custom Media3 PCM AudioProcessor implementing:
 *  1. Preamp (-12..+12 dB)
 *  2. Classic Winamp 10-band Graphic Equalizer (60Hz .. 16KHz Biquad Peaking Bank)
 *  3. Stereo Balance (-1.0 Left .. +1.0 Right)
 *  4. Warm soft-clipping limiter above 0.90 FS
 *  5. Zero-permission 60fps FFT & Oscilloscope PCM tap
 */
@OptIn(UnstableApi::class)
class ThorAudioProcessor : BaseAudioProcessor() {

    private val filters = Array(EqPreset.BAND_COUNT) { BiquadFilter() }
    private val fftAnalyzer = FftAnalyzer()
    private val monoRing = FloatArray(fftAnalyzer.fftSize)
    private var ringPos = 0
    private var lastPublishNs = 0L

    @Volatile private var eqEnabled = true
    @Volatile private var preampGainLinear = 1.0f
    @Volatile private var leftBalanceGain = 1.0f
    @Volatile private var rightBalanceGain = 1.0f
    @Volatile private var configuredSampleRate = 44100
    @Volatile private var pendingBandGains = FloatArray(EqPreset.BAND_COUNT)
    @Volatile private var filtersDirty = true

    init {
        applyEqState(ThorDspBus.eqState.value)
        ThorDspBus.onEqChangedListener = { state -> applyEqState(state) }
    }

    fun applyEqState(state: EqState) {
        eqEnabled = state.enabled
        preampGainLinear = 10.0.pow(state.preampDb.coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB) / 20.0).toFloat()

        val bal = state.balance.coerceIn(-1f, 1f)
        leftBalanceGain = if (bal > 0f) 1f - bal else 1f
        rightBalanceGain = if (bal < 0f) 1f + bal else 1f

        val copy = FloatArray(EqPreset.BAND_COUNT) { idx ->
            state.bandGainsDb.getOrElse(idx) { 0f }.coerceIn(EqPreset.MIN_DB, EqPreset.MAX_DB)
        }
        pendingBandGains = copy
        filtersDirty = true
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        configuredSampleRate = inputAudioFormat.sampleRate
        filtersDirty = true
        reconfigureFiltersIfNeeded()
        return inputAudioFormat
    }

    private fun reconfigureFiltersIfNeeded() {
        if (!filtersDirty) return
        val gains = pendingBandGains
        val sr = configuredSampleRate.toFloat()
        for (i in 0 until EqPreset.BAND_COUNT) {
            filters[i].configurePeaking(
                sampleRate = sr,
                centerFreqHz = EqPreset.BAND_FREQUENCIES_HZ[i],
                gainDb = gains[i],
                q = 1.41f
            )
        }
        filtersDirty = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        reconfigureFiltersIfNeeded()

        val out = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val applyEq = eqEnabled
        val preamp = if (applyEq) preampGainLinear else 1f
        val lGain = leftBalanceGain
        val rGain = rightBalanceGain

        if (isFloat) {
            val frameCount = remaining / (4 * channels)
            for (f in 0 until frameCount) {
                var monoSum = 0f
                for (ch in 0 until channels) {
                    var s = inputBuffer.float
                    if (applyEq) {
                        s *= preamp
                        for (b in 0 until EqPreset.BAND_COUNT) {
                            s = filters[b].processSample(s, ch)
                        }
                    }
                    s = applyBalance(s, ch, channels, lGain, rGain)
                    s = softLimit(s)
                    out.putFloat(s)
                    monoSum += s
                }
                pushMonoSample(monoSum / channels)
            }
        } else {
            // 16-bit PCM little-endian
            val frameCount = remaining / (2 * channels)
            for (f in 0 until frameCount) {
                var monoSum = 0f
                for (ch in 0 until channels) {
                    var s = inputBuffer.short / 32768f
                    if (applyEq) {
                        s *= preamp
                        for (b in 0 until EqPreset.BAND_COUNT) {
                            s = filters[b].processSample(s, ch)
                        }
                    }
                    s = applyBalance(s, ch, channels, lGain, rGain)
                    s = softLimit(s)
                    val outInt = (s * 32767f).toInt().coerceIn(-32768, 32767)
                    out.putShort(outInt.toShort())
                    monoSum += s
                }
                pushMonoSample(monoSum / channels)
            }
        }

        out.flip()
    }

    private fun applyBalance(sample: Float, channel: Int, channels: Int, lGain: Float, rGain: Float): Float {
        if (channels < 2) return sample
        return when (channel) {
            0 -> sample * lGain
            1 -> sample * rGain
            else -> sample
        }
    }

    private fun softLimit(x: Float): Float {
        val ax = abs(x)
        if (ax <= 0.90f) return x
        // Smooth tanh knee between 0.90 and 1.0 to avoid harsh digital clipping
        val sign = if (x >= 0f) 1f else -1f
        return sign * (0.90f + 0.10f * tanh(((ax - 0.90f) * 5.0)).toFloat())
    }

    private fun pushMonoSample(sample: Float) {
        monoRing[ringPos++] = sample
        if (ringPos >= monoRing.size) {
            ringPos = 0
            val now = System.nanoTime()
            // Cap visualizer updates to ~60 Hz
            if (now - lastPublishNs >= 16_000_000L) {
                lastPublishNs = now
                val snapshot = fftAnalyzer.analyze(monoRing, configuredSampleRate)
                ThorDspBus.publishVisualizer(snapshot)
            }
        }
    }

    override fun onFlush() {
        for (f in filters) f.reset()
        ringPos = 0
    }

    override fun onReset() {
        for (f in filters) f.reset()
        fftAnalyzer.reset()
        ringPos = 0
        ThorDspBus.clearVisualizer()
    }
}
