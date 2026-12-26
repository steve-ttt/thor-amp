package com.thoramp.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioStreamInfo(
    val bitrateKbps: Int = 0,
    val sampleRateKhz: Int = 44,
    val sampleRateHz: Int = 44100,
    val channelCount: Int = 2,
    val mimeType: String = ""
)

data class EqState(
    val enabled: Boolean = true,
    val autoEnabled: Boolean = false,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float> = List(EqPreset.BAND_COUNT) { 0f },
    val activePresetName: String = "Flat",
    val balance: Float = 0f // -1f (Left) .. 0f (Center) .. +1f (Right)
)

/**
 * In-process lock-free bridge between [ThorPlaybackService]'s [ThorAudioProcessor]
 * and the Compose UI. Keeps 60fps spectrum data and real-time DSP knobs completely
 * local and zero-overhead.
 */
object ThorDspBus {
    private val _eqState = MutableStateFlow(EqState())
    val eqState: StateFlow<EqState> = _eqState.asStateFlow()

    private val _visualizer = MutableStateFlow(VisualizerSnapshot())
    val visualizer: StateFlow<VisualizerSnapshot> = _visualizer.asStateFlow()

    private val _streamInfo = MutableStateFlow(AudioStreamInfo())
    val streamInfo: StateFlow<AudioStreamInfo> = _streamInfo.asStateFlow()

    /** True while MainActivity is visible; lets the service pause background visualizer work. */
    private val _uiActive = MutableStateFlow(false)
    val uiActive: StateFlow<Boolean> = _uiActive.asStateFlow()

    fun setUiActive(active: Boolean) {
        _uiActive.value = active
    }

    @Volatile
    var onEqChangedListener: ((EqState) -> Unit)? = null

    fun updateEqState(transform: (EqState) -> EqState) {
        val updated = transform(_eqState.value)
        _eqState.value = updated
        onEqChangedListener?.invoke(updated)
    }

    fun setEqState(state: EqState) {
        _eqState.value = state
        onEqChangedListener?.invoke(state)
    }

    fun publishVisualizer(snapshot: VisualizerSnapshot) {
        _visualizer.value = snapshot
    }

    fun clearVisualizer() {
        _visualizer.value = VisualizerSnapshot()
    }

    fun updateStreamInfo(info: AudioStreamInfo) {
        _streamInfo.value = info
    }
}
