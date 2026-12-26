package com.thoramp.audio

/**
 * Owns the FFT analyzer and reads PCM frames from a [VisualizerTap] on a background
 * thread so heavy spectral analysis never blocks audio rendering.
 */
class VisualizerPump(
    private val tap: VisualizerTap,
    private val analyzer: FftAnalyzer = FftAnalyzer()
) {
    private val frame = FloatArray(analyzer.fftSize)
    private var lastSampleCount = 0L
    private var lastGeneration = 0L

    /**
     * Analyzes the latest frame and returns a fresh snapshot when new samples have arrived
     * since the previous call; returns null when there is no new audio to process.
     */
    fun analyzeLatest(sampleRate: Int): VisualizerSnapshot? {
        val generation = tap.generation
        val count = tap.copyLatest(frame)
        if (count == lastSampleCount && generation == lastGeneration) return null
        lastSampleCount = count
        lastGeneration = generation
        return analyzer.analyze(frame, sampleRate)
    }

    fun reset() {
        analyzer.reset()
        lastSampleCount = tap.samplesWritten
        lastGeneration = tap.generation
    }
}
