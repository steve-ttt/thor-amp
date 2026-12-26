package com.thoramp.audio

/**
 * Lock-free single-producer / single-consumer ring buffer used to tap mono PCM samples
 * for the visualizer.
 *
 * The audio rendering thread only appends raw samples here: no FFT work, allocations,
 * locks, or StateFlow updates happen on the real-time audio path. A background
 * [VisualizerPump] reads the latest samples and runs the FFT when the UI is visible.
 */
class VisualizerTap(val capacity: Int = 4096) {

    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    private val ring = FloatArray(capacity)

    @Volatile
    private var writeCount: Long = 0L

    @Volatile
    private var resetGeneration: Long = 0L

    @Volatile
    var isEnabled: Boolean = false

    /** Total number of samples written since the last [reset]. */
    val samplesWritten: Long
        get() = writeCount

    /** Increments on every [reset] so consumers can distinguish refilled frames. */
    val generation: Long
        get() = resetGeneration

    /** Writes one mono sample. Safe to call from the audio thread; does nothing when disabled. */
    fun push(sample: Float) {
        if (!isEnabled) return
        val index = (writeCount % capacity).toInt()
        ring[index] = sample
        writeCount = writeCount + 1L
    }

    /**
     * Copies the most recent [out] samples in chronological order into [out] and returns
     * the total sample count. Unwritten slots (before enough samples exist) are zero-filled.
     */
    fun copyLatest(out: FloatArray): Long {
        val end = writeCount
        val size = out.size
        val start = end - size
        val cap = capacity
        for (i in 0 until size) {
            val absolute = start + i
            out[i] = if (absolute < 0L) 0f else ring[(absolute % cap).toInt()]
        }
        return end
    }

    fun reset() {
        writeCount = 0L
        resetGeneration = resetGeneration + 1L
    }
}
