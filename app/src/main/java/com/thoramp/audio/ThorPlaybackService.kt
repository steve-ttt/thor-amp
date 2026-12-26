package com.thoramp.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.thoramp.MainActivity
import com.thoramp.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Strictly offline background playback service powered by Media3 ExoPlayer
 * and our custom [ThorAudioProcessor] 10-band DSP + zero-permission FFT pipeline.
 */
@OptIn(UnstableApi::class)
class ThorPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var audioProcessor: ThorAudioProcessor
    private lateinit var visualizerPump: VisualizerPump
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val visualizerActive = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()

        audioProcessor = ThorAudioProcessor()
        visualizerPump = VisualizerPump(audioProcessor.visualizerTap)

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                // Generous PCM buffer rides out CPU/scheduler spikes when heavy apps launch
                // in the background, preventing AudioTrack underruns and audible dropouts.
                val bufferSizeProvider = DefaultAudioTrackBufferSizeProvider.Builder()
                    .setMinPcmBufferDurationUs(PCM_BUFFER_MIN_US)
                    .setMaxPcmBufferDurationUs(PCM_BUFFER_MAX_US)
                    .build()
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioProcessor))
                    .setAudioTrackBufferSizeProvider(bufferSizeProvider)
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL) // Local CPU wake lock only (zero network wake locks)
            .build()

        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
            ) {
                val sr = if (format.sampleRate != Format.NO_VALUE) format.sampleRate else 44100
                val ch = if (format.channelCount != Format.NO_VALUE) format.channelCount else 2
                val rawBitrate = when {
                    format.bitrate != Format.NO_VALUE && format.bitrate > 0 -> format.bitrate
                    format.averageBitrate != Format.NO_VALUE && format.averageBitrate > 0 -> format.averageBitrate
                    format.peakBitrate != Format.NO_VALUE && format.peakBitrate > 0 -> format.peakBitrate
                    else -> 0
                }
                val kbps = if (rawBitrate > 0) rawBitrate / 1000 else 0
                ThorDspBus.updateStreamInfo(
                    AudioStreamInfo(
                        bitrateKbps = kbps,
                        sampleRateKhz = sr / 1000,
                        sampleRateHz = sr,
                        channelCount = ch,
                        mimeType = format.sampleMimeType ?: ""
                    )
                )
            }
        })

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateVisualizerActive()
                if (!isPlaying) {
                    ThorDspBus.clearVisualizer()
                }
            }
        })

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_thor_notification)
        setMediaNotificationProvider(notificationProvider)

        serviceScope.launch(Dispatchers.Main.immediate) {
            ThorDspBus.uiActive.collect { updateVisualizerActive() }
        }
        startVisualizerLoop()
    }

    /**
     * Only capture/analyze FFT data while audio is playing AND the UI is visible.
     * When backgrounded, the audio thread performs zero visualizer work and the UI
     * isn't woken by spectrum updates.
     */
    private fun updateVisualizerActive() {
        if (!::player.isInitialized) return
        val active = player.isPlaying && ThorDspBus.uiActive.value
        audioProcessor.visualizerTap.isEnabled = active
        visualizerActive.value = active
    }

    private fun startVisualizerLoop() {
        serviceScope.launch {
            while (isActive) {
                // Suspend with zero wakeups until playback is active and the UI is visible.
                visualizerActive.first { it }
                while (isActive && visualizerActive.value) {
                    delay(VISUALIZER_FRAME_MS)
                    if (!visualizerActive.value) break
                    val snapshot = visualizerPump.analyzeLatest(audioProcessor.outputSampleRate) ?: continue
                    if (isActive) {
                        ThorDspBus.publishVisualizer(snapshot)
                    }
                }
                visualizerPump.reset()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        visualizerActive.value = false
        audioProcessor.visualizerTap.isEnabled = false
        serviceScope.cancel()
        ThorDspBus.onEqChangedListener = null
        ThorDspBus.clearVisualizer()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private companion object {
        // ~3s PCM buffer absorbs Samsung One UI's "Olaf" app-freezer pauses (~1-1.5s)
        // during app switches / recents without starving AudioTrack.
        const val PCM_BUFFER_MIN_US = 3_000_000
        const val PCM_BUFFER_MAX_US = 4_000_000

        const val VISUALIZER_FRAME_MS = 33L
    }
}
