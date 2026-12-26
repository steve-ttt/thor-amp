package com.thoramp.ui.decks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.ui.skin.ClassicMainDeck
import com.thoramp.ui.skin.ClassicShadeDeck
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.audio.AudioStreamInfo
import com.thoramp.audio.VisualizerSnapshot
import com.thoramp.data.RepeatMode
import com.thoramp.data.skin.WszAtlases
import com.thoramp.data.Track
import com.thoramp.data.VisualizerMode
import com.thoramp.ui.components.LedTimeDisplay
import com.thoramp.ui.components.SpectrumCanvas
import com.thoramp.ui.components.ThorMjolnirEmblemButton
import com.thoramp.ui.components.TransportGlyph
import com.thoramp.ui.components.WinampHorizontalSlider
import com.thoramp.ui.components.WinampLedToggleButton
import com.thoramp.ui.components.WinampMarquee
import com.thoramp.ui.components.WinampSeekBar
import com.thoramp.ui.components.WinampTitleBar
import com.thoramp.ui.components.WinampTransportButton
import com.thoramp.ui.theme.winampChassis
import com.thoramp.ui.theme.winampRecessedLcd

data class MainDeckState(
    val currentTrack: Track? = null,
    val currentTrackIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val balance: Float = 0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val showEq: Boolean = true,
    val showPlaylist: Boolean = true,
    val windowShade: Boolean = false,
    val showRemainingTime: Boolean = false,
    val keepScreenOn: Boolean = false,
    val singleTapToPlay: Boolean = true,
    val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM,
    val streamInfo: AudioStreamInfo = AudioStreamInfo(),
    val isLive: Boolean = false,
    val nowPlaying: String = "",
    val isBuffering: Boolean = false,
    val playbackError: String? = null,
    val wifiOnlyStreams: Boolean = false
)

@Composable
fun MainDeck(
    state: MainDeckState,
    visualizer: VisualizerSnapshot,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onEject: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleEq: () -> Unit,
    onTogglePlaylist: () -> Unit,
    onToggleWindowShade: () -> Unit,
    onToggleTimeMode: () -> Unit,
    onCycleVisualizer: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleSingleTap: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onSeekFinish: (Float) -> Unit,
    onOpenTrackInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    onRetryStream: () -> Unit,
    modifier: Modifier = Modifier,
    atlases: WszAtlases? = null
) {
    if (atlases?.main != null && state.windowShade) {
        ClassicShadeDeck(
            state = state,
            atlases = atlases,
            onPrevious = onPrev,
            onPlay = onPlay,
            onPause = onPause,
            onStop = onStop,
            onNext = onNext,
            onEject = onEject,
            onToggleTimeMode = onToggleTimeMode,
            onToggleWindowShade = onToggleWindowShade,
            onSeekFinish = onSeekFinish,
            onOpenAbout = onOpenAbout,
            modifier = modifier
        )
        return
    }

    if (atlases?.main != null) {
        ClassicMainDeck(
            state = state,
            visualizer = visualizer,
            atlases = atlases,
            onPrevious = onPrev,
            onPlay = onPlay,
            onPause = onPause,
            onStop = onStop,
            onNext = onNext,
            onEject = onEject,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onToggleEq = onToggleEq,
            onTogglePlaylist = onTogglePlaylist,
            onToggleWindowShade = onToggleWindowShade,
            onToggleTimeMode = onToggleTimeMode,
            onCycleVisualizer = onCycleVisualizer,
            onToggleKeepScreenOn = onToggleKeepScreenOn,
            onToggleSingleTap = onToggleSingleTap,
            onVolumeChange = onVolumeChange,
            onBalanceChange = onBalanceChange,
            onSeekFinish = onSeekFinish,
            onOpenTrackInfo = onOpenTrackInfo,
            onOpenAbout = onOpenAbout,
            onRetryStream = onRetryStream,
            modifier = modifier
        )
        return
    }

    val skin = LocalThorSkin.current.palette
    val marqueeText = if (state.currentTrack != null && state.currentTrackIndex >= 0) {
        val dur = if (state.currentTrack.isStream) {
            "LIVE"
        } else {
            Track.formatDuration(state.durationMs.takeIf { it > 0L } ?: state.currentTrack.durationMs)
        }
        val now = if (state.currentTrack.isStream) {
            state.nowPlaying.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
        } else ""
        "${state.currentTrackIndex + 1}. ${state.currentTrack.displayLabel}$now ($dur)   ***   "
    } else {
        "THOR-AMP 1.0  ***  100% OFFLINE LOCAL AUDIO  ***  TAP EJECT OR ADD TO LOAD MUSIC   ***   "
    }

    val effectiveBitrate = state.streamInfo.bitrateKbps.takeIf { it > 0 }
        ?: state.currentTrack?.bitrateKbps?.takeIf { it > 0 }
        ?: 0
    val effectiveKhz = state.streamInfo.sampleRateKhz.takeIf { it > 0 }
        ?: ((state.currentTrack?.sampleRateHz ?: 44100) / 1000)
    val isStereo = (state.streamInfo.channelCount.takeIf { it > 0 } ?: state.currentTrack?.channelCount ?: 2) >= 2

    Column(
        modifier = modifier
            .fillMaxWidth()
            .winampChassis()
            .padding(2.dp)
    ) {
        WinampTitleBar(
            title = "THOR-AMP",
            active = true,
            showLeftBolt = true,
            onLeftClick = onOpenAbout,
            onShadeClick = onToggleWindowShade,
            onCloseClick = onOpenAbout
        )

        if (state.windowShade) {
            // Compact classic Winamp Windowshade mini-bar!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .winampRecessedLcd()
                        .clickable(onClick = onToggleTimeMode)
                        .padding(horizontal = 5.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (state.isLive) {
                            "LIVE"
                        } else {
                            Track.formatLedTimer(state.positionMs, state.showRemainingTime, state.durationMs)
                        },
                        color = skin.LedGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                WinampMarquee(text = marqueeText, modifier = Modifier.weight(1f))
                WinampTransportButton(TransportGlyph.PREV, onPrev, height = 24.dp, modifier = Modifier.width(24.dp))
                WinampTransportButton(
                    if (state.isPlaying) TransportGlyph.PAUSE else TransportGlyph.PLAY,
                    if (state.isPlaying) onPause else onPlay,
                    height = 24.dp,
                    modifier = Modifier.width(24.dp)
                )
                WinampTransportButton(TransportGlyph.NEXT, onNext, height = 24.dp, modifier = Modifier.width(24.dp))
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // TOP LCD ROW: Left (OAIDV + LED Clock + Spectrum) | Right (Marquee + kbps/kHz/Stereo + Vol/Bal/EQ/PL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Top
            ) {
                // LEFT RECESSED DISPLAY WELL
                Row(
                    modifier = Modifier
                        .width(136.dp)
                        .height(74.dp)
                        .winampRecessedLcd()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Classic vertical O A I D V clutterbar
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.height(66.dp)
                    ) {
                        ClutterLetter("O", active = false, onClick = onOpenAbout)
                        ClutterLetter("A", active = state.keepScreenOn, onClick = onToggleKeepScreenOn)
                        ClutterLetter("I", active = state.currentTrack != null, onClick = onOpenTrackInfo)
                        ClutterLetter("D", active = !state.singleTapToPlay, onClick = onToggleSingleTap)
                        ClutterLetter("V", active = state.visualizerMode != VisualizerMode.OFF, onClick = onCycleVisualizer)
                    }

                    // Right side of left LCD: Clock above, Spectrum/Oscilloscope below
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (state.isLive) {
                            LiveTimeBadge(onToggle = onToggleTimeMode)
                        } else {
                            LedTimeDisplay(
                                positionMs = state.positionMs,
                                durationMs = state.durationMs,
                                isPlaying = state.isPlaying,
                                isPaused = state.isPaused,
                                showRemaining = state.showRemainingTime,
                                onToggleMode = onToggleTimeMode
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        SpectrumCanvas(
                            snapshot = visualizer,
                            mode = state.visualizerMode,
                            onCycleMode = onCycleVisualizer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                        )
                    }
                }

                // RIGHT PANEL: Marquee, Format Readout, Volume/Balance & EQ/PL Toggles
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    WinampMarquee(text = marqueeText)

                    // kbps | kHz | mono / stereo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiniLcdBadge(if (effectiveBitrate > 0) "$effectiveBitrate" else "---")
                            Text("kbps", color = skin.LabelLight, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                            MiniLcdBadge("$effectiveKhz")
                            Text("kHz", color = skin.LabelLight, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "mono",
                                color = if (!isStereo) skin.LedGreen else skin.LabelMuted.copy(alpha = 0.55f),
                                fontSize = 9.5.sp,
                                fontWeight = if (!isStereo) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "stereo",
                                color = if (isStereo) skin.LedGreen else skin.LabelMuted.copy(alpha = 0.55f),
                                fontSize = 9.5.sp,
                                fontWeight = if (isStereo) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    // Volume Slider | Balance Slider | EQ & PL Toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        WinampHorizontalSlider(
                            value = state.volume,
                            onValueChange = onVolumeChange,
                            isBalance = false,
                            modifier = Modifier.weight(1.2f)
                        )
                        WinampHorizontalSlider(
                            value = (state.balance + 1f) / 2f,
                            onValueChange = { onBalanceChange(it * 2f - 1f) },
                            isBalance = true,
                            onDoubleTapReset = { onBalanceChange(0f) },
                            modifier = Modifier.weight(0.75f)
                        )
                        WinampLedToggleButton(
                            text = "EQ",
                            active = state.showEq,
                            onClick = onToggleEq,
                            height = 22.dp,
                            fontSize = 9.sp
                        )
                        WinampLedToggleButton(
                            text = "PL",
                            active = state.showPlaylist,
                            onClick = onTogglePlaylist,
                            height = 22.dp,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            // SEEKBAR (full width gold thumb)
            val progress = if (state.durationMs > 0L) {
                (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            if (state.isLive) {
                LiveSeekStrip(
                    text = when {
                        state.playbackError != null -> "STREAM ERROR · TAP TO RETRY"
                        state.isBuffering -> "BUFFERING…"
                        else -> "LIVE STREAM · SEEK DISABLED"
                    },
                    wifiOnly = state.wifiOnlyStreams,
                    isError = state.playbackError != null,
                    onClick = if (state.playbackError != null) onRetryStream else null
                )
            } else {
                WinampSeekBar(
                    progress = progress,
                    onSeekChange = {},
                    onSeekFinish = onSeekFinish
                )
            }

            // TRANSPORT CONTROLS + SHUFFLE / REPEAT + THOR MJÖLNIR EMBLEM
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                WinampTransportButton(TransportGlyph.PREV, onPrev, modifier = Modifier.weight(1f))
                WinampTransportButton(
                    TransportGlyph.PLAY,
                    onPlay,
                    activeHighlight = state.isPlaying,
                    modifier = Modifier.weight(1f)
                )
                WinampTransportButton(
                    TransportGlyph.PAUSE,
                    onPause,
                    activeHighlight = state.isPaused,
                    modifier = Modifier.weight(1f)
                )
                WinampTransportButton(TransportGlyph.STOP, onStop, modifier = Modifier.weight(1f))
                WinampTransportButton(TransportGlyph.NEXT, onNext, modifier = Modifier.weight(1f))

                Spacer(Modifier.width(4.dp))
                WinampTransportButton(TransportGlyph.EJECT, onEject, modifier = Modifier.width(34.dp))
                Spacer(Modifier.width(4.dp))

                WinampLedToggleButton(
                    text = "SHUFFLE",
                    active = state.shuffleEnabled,
                    onClick = onToggleShuffle,
                    height = 30.dp,
                    fontSize = 8.5.sp
                )
                WinampLedToggleButton(
                    text = "REP",
                    active = state.repeatMode != RepeatMode.OFF,
                    badge = if (state.repeatMode == RepeatMode.ONE) "1" else null,
                    ledColor = if (state.repeatMode == RepeatMode.ONE) skin.LedAmber else skin.LedGreenBright,
                    onClick = onCycleRepeat,
                    height = 30.dp,
                    fontSize = 8.5.sp
                )

                Spacer(Modifier.width(2.dp))
                ThorMjolnirEmblemButton(onClick = onOpenAbout)
            }
        }
    }
}

@Composable
private fun ClutterLetter(letter: String, active: Boolean, onClick: () -> Unit) {
    val skin = LocalThorSkin.current.palette
    Text(
        text = letter,
        color = if (active) skin.LedAmber else Color(0xFF3E465E),
        fontSize = 8.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        lineHeight = 9.sp,
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun MiniLcdBadge(value: String) {
    val skin = LocalThorSkin.current.palette
    Box(
        modifier = Modifier
            .winampRecessedLcd(bevelWidth = 1.dp)
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value,
            color = skin.LedGreen,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}


@Composable
private fun LiveTimeBadge(onToggle: () -> Unit) {
    val skin = LocalThorSkin.current.palette
    Row(
        modifier = Modifier
            .height(24.dp)
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("●", color = skin.LedRed, fontSize = 10.sp)
        Text(
            text = "LIVE",
            color = skin.LedGreen,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun LiveSeekStrip(
    text: String,
    wifiOnly: Boolean,
    isError: Boolean,
    onClick: (() -> Unit)?
) {
    val skin = LocalThorSkin.current.palette
    val color = when {
        isError -> skin.LedRed
        text.startsWith("BUFFERING") -> skin.LedAmber
        else -> skin.LedGreen
    }
    val clickable = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .winampRecessedLcd(bevelWidth = 1.dp)
            .then(clickable)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text("●", color = color, fontSize = 9.sp)
        Text(
            text = if (wifiOnly) "$text · WI-FI ONLY" else text,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
    }
}
