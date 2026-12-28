package com.thoramp.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.audio.VisualizerSnapshot
import com.thoramp.data.RepeatMode
import com.thoramp.data.Track
import com.thoramp.data.VisualizerMode
import com.thoramp.data.skin.SkinSprites
import com.thoramp.data.skin.SpriteRect
import com.thoramp.data.skin.WszAtlases
import com.thoramp.ui.components.rememberSystemAnimationsEnabled
import com.thoramp.ui.decks.MainDeckState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val DESIGN_WIDTH = 275f
private const val DESIGN_HEIGHT = 116f

/**
 * Authentic Winamp 2.x main window renderer for imported `.wsz` skins.
 *
 * Draws the skin's own `main.bmp`, `titlebar.bmp`, `cbuttons.bmp`, `shufrep.bmp`,
 * `posbar.bmp`, `volume.bmp`, `balance.bmp`, `numbers.bmp`/`nums_ex.bmp`,
 * `playpaus.bmp`, `monoster.bmp` and `text.bmp` at the canonical 275×116 geometry,
 * then scales the whole composition uniformly with [ClassicSurface].
 */
@Composable
fun ClassicMainDeck(
    state: MainDeckState,
    visualizer: VisualizerSnapshot,
    atlases: WszAtlases,
    onPrevious: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    val marqueeText = buildMarqueeText(state)

    var marqueeStep by remember { mutableIntStateOf(0) }
    var pressedId by remember { mutableIntStateOf(0) }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    LaunchedEffect(marqueeText, animationsEnabled) {
        marqueeStep = 0
        if (!animationsEnabled) return@LaunchedEffect
        while (true) {
            delay(220)
            marqueeStep++
        }
    }

    val scrollable = marqueeText.length >= 31
    val looped = if (scrollable) "$marqueeText  ***  " else marqueeText
    val step = if (scrollable && looped.isNotEmpty()) marqueeStep % looped.length else 0
    val windowed = if (scrollable) {
        (looped + looped).substring(step, (step + 31).coerceAtMost((looped + looped).length))
    } else {
        marqueeText
    }
    val bitmapMarquee = atlases.text != null && SkinSprites.canRenderWithBitmapFont(windowed)

    val timeText = Track.formatLedTimer(state.positionMs, state.showRemainingTime, state.durationMs)
    val digits = timeText.filter { it.isDigit() }.padStart(4, '0').takeLast(4)
    val showMinus = timeText.startsWith("-")

    val bitrate = state.streamInfo.bitrateKbps.takeIf { it > 0 }
        ?: state.currentTrack?.bitrateKbps?.takeIf { it > 0 }
        ?: 0
    val sampleRate = state.streamInfo.sampleRateKhz.takeIf { it > 0 }
        ?: ((state.currentTrack?.sampleRateHz ?: 44100) / 1000)
    val isStereo = (state.streamInfo.channelCount.takeIf { it > 0 }
        ?: state.currentTrack?.channelCount ?: 2) >= 2

    ClassicSurface(
        designWidth = DESIGN_WIDTH,
        designHeight = DESIGN_HEIGHT,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(Modifier.fillMaxWidth().clipToBounds()) {
            Canvas(Modifier.size(DESIGN_WIDTH.dp, DESIGN_HEIGHT.dp)) {
                val u = size.width / DESIGN_WIDTH
                drawClassicDeck(
                    atlases = atlases,
                    skin = skin,
                    state = state,
                    visualizer = visualizer,
                    digits = digits,
                    showMinus = showMinus,
                    bitrate = bitrate,
                    sampleRate = sampleRate,
                    isStereo = isStereo,
                    marquee = if (bitmapMarquee) windowed else "",
                    unit = u,
                    pressed = pressedId
                )
            }

            if (!bitmapMarquee && marqueeText.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .offset(111.dp, 24.dp)
                        .size(154.dp, 12.dp)
                        .clipToBounds()
                ) {
                    Text(
                        text = marqueeText,
                        color = skin.LedGreen,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(
                                iterations = Int.MAX_VALUE,
                                repeatDelayMillis = 1200,
                                velocity = 28.dp
                            )
                    )
                }
            }

            // --- title bar buttons -------------------------------------------
            ClassicPressArea(6f, 3f, 9f, 9f, { pressedId = if (it) 11 else 0 }, onOpenAbout)
            ClassicPressArea(244f, 3f, 9f, 9f, { pressedId = if (it) 12 else 0 }, onOpenAbout)
            ClassicPressArea(254f, 3f, 9f, 9f, { pressedId = if (it) 13 else 0 }, onToggleWindowShade)
            ClassicPressArea(264f, 3f, 9f, 9f, { pressedId = if (it) 14 else 0 }, onOpenAbout)

            // --- clutter bar (O A I D V) ------------------------------------
            ClassicTapArea(10f, 25f, 8f, 8f, onOpenAbout)
            ClassicTapArea(10f, 33f, 8f, 7f, onToggleKeepScreenOn)
            ClassicTapArea(10f, 40f, 8f, 7f, onOpenTrackInfo)
            ClassicTapArea(10f, 47f, 8f, 8f, onToggleSingleTap)
            ClassicTapArea(10f, 55f, 8f, 7f, onCycleVisualizer)

            // --- time + visualizer ------------------------------------------
            ClassicTapArea(39f, 26f, 59f, 13f, onToggleTimeMode)
            ClassicTapArea(24f, 43f, 76f, 16f, onCycleVisualizer)

            // --- volume / balance -------------------------------------------
            ClassicDragArea(
                x = 107f, y = 57f, width = 68f, height = 13f,
                onFraction = { onVolumeChange(it) }
            )
            ClassicDragArea(
                x = 177f, y = 57f, width = 38f, height = 13f,
                onFraction = { onBalanceChange(it * 2f - 1f) }
            )

            // --- EQ / PL toggles --------------------------------------------
            ClassicPressArea(219f, 58f, 23f, 12f, { pressedId = if (it) 9 else 0 }, onToggleEq)
            ClassicPressArea(242f, 58f, 23f, 12f, { pressedId = if (it) 10 else 0 }, onTogglePlaylist)

            // --- seek / live retry -------------------------------------------
            if (state.isLive) {
                if (state.playbackError != null) {
                    ClassicTapArea(16f, 72f, 248f, 10f, onRetryStream)
                }
            } else {
                ClassicDragArea(
                    x = 16f, y = 72f, width = 248f, height = 10f,
                    onFraction = {},
                    onFinish = onSeekFinish
                )
            }

            // --- transport ---------------------------------------------------
            ClassicPressArea(16f, 88f, 23f, 18f, { pressedId = if (it) 1 else 0 }, onPrevious)
            ClassicPressArea(39f, 88f, 23f, 18f, { pressedId = if (it) 2 else 0 }, onPlay)
            ClassicPressArea(62f, 88f, 23f, 18f, { pressedId = if (it) 3 else 0 }, onPause)
            ClassicPressArea(85f, 88f, 23f, 18f, { pressedId = if (it) 4 else 0 }, onStop)
            ClassicPressArea(108f, 88f, 22f, 18f, { pressedId = if (it) 5 else 0 }, onNext)
            ClassicPressArea(136f, 89f, 22f, 16f, { pressedId = if (it) 6 else 0 }, onEject)

            // --- shuffle / repeat -------------------------------------------
            ClassicPressArea(164f, 89f, 47f, 15f, { pressedId = if (it) 7 else 0 }, onToggleShuffle)
            ClassicPressArea(211f, 89f, 28f, 15f, { pressedId = if (it) 8 else 0 }, onCycleRepeat)

            // --- About logo ---------------------------------------------------
            ClassicTapArea(253f, 91f, 13f, 15f, onOpenAbout)
        }
    }
}

private fun buildMarqueeText(state: MainDeckState): String {
    val track = state.currentTrack
    return if (track != null && state.currentTrackIndex >= 0) {
        val duration = if (track.isStream) {
            "LIVE"
        } else {
            Track.formatDuration(state.durationMs.takeIf { it > 0L } ?: track.durationMs)
        }
        val now = if (track.isStream) {
            state.nowPlaying.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
        } else ""
        "${state.currentTrackIndex + 1}. ${track.displayLabel}$now ($duration)   ***   ".uppercase()
    } else {
        "THOR-AMP 1.0  ***  100% OFFLINE LOCAL AUDIO  ***  TAP EJECT OR ADD TO LOAD MUSIC   ***   "
    }
}

private fun DrawScope.drawClassicDeck(
    atlases: WszAtlases,
    skin: SkinPalette,
    state: MainDeckState,
    visualizer: VisualizerSnapshot,
    digits: String,
    showMinus: Boolean,
    bitrate: Int,
    sampleRate: Int,
    isStereo: Boolean,
    marquee: String,
    unit: Float,
    pressed: Int
) {
    // Background art
    atlases.main?.let { image ->
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(
                (DESIGN_WIDTH * unit).roundToInt(),
                (DESIGN_HEIGHT * unit).roundToInt()
            ),
            filterQuality = FilterQuality.None
        )
    }

    // Titlebar and window buttons (narrow sheets place the bar at x=0)
    val titlebarBar = if ((atlases.titlebar?.width ?: 0) >= 302) {
        SkinSprites.TITLEBAR_ACTIVE
    } else {
        SkinSprites.TITLEBAR_ACTIVE_COMPACT
    }
    blit(atlases.titlebar, titlebarBar, 0f, 0f, unit)
    blit(
        atlases.titlebar,
        if (pressed == 11) SkinSprites.OPTIONS_BUTTON_DEPRESSED else SkinSprites.OPTIONS_BUTTON,
        6f, 3f, unit
    )
    blit(
        atlases.titlebar,
        if (pressed == 12) SkinSprites.MINIMIZE_BUTTON_DEPRESSED else SkinSprites.MINIMIZE_BUTTON,
        244f, 3f, unit
    )
    blit(
        atlases.titlebar,
        if (pressed == 13) SkinSprites.SHADE_BUTTON_DEPRESSED else SkinSprites.SHADE_BUTTON,
        254f, 3f, unit
    )
    blit(
        atlases.titlebar,
        if (pressed == 14) SkinSprites.CLOSE_BUTTON_DEPRESSED else SkinSprites.CLOSE_BUTTON,
        264f, 3f, unit
    )

    // Clutterbar
    blit(atlases.titlebar, SkinSprites.CLUTTER_BACKGROUND, 10f, 22f, unit)
    if (state.keepScreenOn) blit(atlases.titlebar, SkinSprites.CLUTTER_A, 10f, 33f, unit)
    if (state.currentTrack != null) blit(atlases.titlebar, SkinSprites.CLUTTER_I, 10f, 40f, unit)
    if (!state.singleTapToPlay) blit(atlases.titlebar, SkinSprites.CLUTTER_D, 10f, 47f, unit)
    if (state.visualizerMode != VisualizerMode.OFF) {
        blit(atlases.titlebar, SkinSprites.CLUTTER_V, 10f, 55f, unit)
    }

    // Play / pause indicator
    val indicator = when {
        state.isPaused -> SkinSprites.INDICATOR_PAUSED
        state.isPlaying -> SkinSprites.INDICATOR_PLAYING
        else -> SkinSprites.INDICATOR_STOPPED
    }
    blit(atlases.playpaus, indicator, 26f, 28f, unit)

    // Clock: live streams use the skin's bitmap font instead of the digit sheet.
    if (state.isLive) {
        drawBitmapText(atlases.text, "LIVE", 48f, 26f, unit, maxChars = 4)
        drawRect(
            color = skin.LedRed,
            topLeft = Offset(39f * unit, 31f * unit),
            size = Size(3f * unit, 3f * unit)
        )
        val status = when {
            state.playbackError != null -> "ERROR - TAP RETRY"
            state.isBuffering -> "BUFFERING"
            else -> null
        }
        if (status != null) {
            drawBitmapText(atlases.text, status, 20f, 73f, unit, maxChars = 31)
        }
    } else {
        val numberSheet = atlases.numsEx ?: atlases.numbers
        val digitX = floatArrayOf(48f, 60f, 78f, 90f)
        digits.forEachIndexed { index, char ->
            val digit = char.digitToIntOrNull() ?: return@forEachIndexed
            blit(numberSheet, SkinSprites.digit(digit), digitX[index], 26f, unit)
        }
        if (showMinus) {
            drawRect(
                color = skin.LedGreen,
                topLeft = Offset(38f * unit, 32f * unit),
                size = Size(5f * unit, 1.4f * unit)
            )
        }
    }

    // Spectrum / oscilloscope
    drawVisualizer(visualizer, state.visualizerMode, skin, unit)

    // Marquee (bitmap font; Compose fallback handles Unicode outside the canvas)
    if (marquee.isNotEmpty()) {
        drawBitmapText(atlases.text, marquee, 111f, 26f, unit, maxChars = 31)
    }

    // kbps / kHz bitmap text
    if (bitrate > 0) {
        drawBitmapText(atlases.text, bitrate.toString(), 111f, 43f, unit, maxChars = 3)
    }
    drawBitmapText(atlases.text, sampleRate.toString(), 156f, 43f, unit, maxChars = 2)

    // mono / stereo
    blit(atlases.monoster, if (isStereo) SkinSprites.MONO_OFF else SkinSprites.MONO_ON, 212f, 41f, unit)
    blit(atlases.monoster, if (isStereo) SkinSprites.STEREO_ON else SkinSprites.STEREO_OFF, 239f, 41f, unit)

    // Volume
    blit(atlases.volume, SkinSprites.volumeFrame(state.volume), 107f, 57f, unit)
    blit(
        atlases.volume,
        SkinSprites.volumeThumb(atlases.volume?.height ?: 433),
        107f + state.volume.coerceIn(0f, 1f) * 54f,
        58f,
        unit
    )

    // Balance
    val balanceFraction = (state.balance.coerceIn(-1f, 1f) + 1f) / 2f
    blit(atlases.balance, SkinSprites.balanceFrame(state.balance), 177f, 57f, unit)
    blit(
        atlases.balance,
        SkinSprites.balanceThumb(atlases.balance?.height ?: 433),
        177f + balanceFraction * 24f,
        58f,
        unit
    )

    // EQ / playlist toggles
    blit(
        atlases.shufrep,
        when {
            state.showEq && pressed == 9 -> SkinSprites.EQ_BUTTON_ON_PRESSED
            state.showEq -> SkinSprites.EQ_BUTTON_ON
            pressed == 9 -> SkinSprites.EQ_BUTTON_PRESSED
            else -> SkinSprites.EQ_BUTTON
        },
        219f, 58f, unit
    )
    blit(
        atlases.shufrep,
        when {
            state.showPlaylist && pressed == 10 -> SkinSprites.PL_BUTTON_ON_PRESSED
            state.showPlaylist -> SkinSprites.PL_BUTTON_ON
            pressed == 10 -> SkinSprites.PL_BUTTON_PRESSED
            else -> SkinSprites.PL_BUTTON
        },
        242f, 58f, unit
    )

    // Seek bar
    blit(atlases.posbar, SkinSprites.SEEK_BACKGROUND, 16f, 72f, unit)
    if (!state.isLive && state.durationMs > 0L) {
        val progress = (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        blit(atlases.posbar, SkinSprites.SEEK_THUMB, 16f + progress * 219f, 72f, unit)
    }

    // Transport
    blit(atlases.cbuttons, if (pressed == 1) SkinSprites.PREV_PRESSED else SkinSprites.PREV, 16f, 88f, unit)
    blit(atlases.cbuttons, if (pressed == 2) SkinSprites.PLAY_PRESSED else SkinSprites.PLAY, 39f, 88f, unit)
    blit(atlases.cbuttons, if (pressed == 3) SkinSprites.PAUSE_PRESSED else SkinSprites.PAUSE, 62f, 88f, unit)
    blit(atlases.cbuttons, if (pressed == 4) SkinSprites.STOP_PRESSED else SkinSprites.STOP, 85f, 88f, unit)
    blit(atlases.cbuttons, if (pressed == 5) SkinSprites.NEXT_PRESSED else SkinSprites.NEXT, 108f, 88f, unit)
    blit(atlases.cbuttons, if (pressed == 6) SkinSprites.EJECT_PRESSED else SkinSprites.EJECT, 136f, 89f, unit)

    // Shuffle / repeat
    blit(
        atlases.shufrep,
        when {
            state.shuffleEnabled && pressed == 7 -> SkinSprites.SHUFFLE_ON_PRESSED
            state.shuffleEnabled -> SkinSprites.SHUFFLE_ON
            pressed == 7 -> SkinSprites.SHUFFLE_PRESSED
            else -> SkinSprites.SHUFFLE
        },
        164f, 89f, unit
    )
    blit(
        atlases.shufrep,
        when {
            state.repeatMode != RepeatMode.OFF && pressed == 8 -> SkinSprites.REPEAT_ON_PRESSED
            state.repeatMode != RepeatMode.OFF -> SkinSprites.REPEAT_ON
            pressed == 8 -> SkinSprites.REPEAT_PRESSED
            else -> SkinSprites.REPEAT
        },
        211f, 89f, unit
    )
}

private fun DrawScope.drawVisualizer(
    snapshot: VisualizerSnapshot,
    mode: VisualizerMode,
    skin: SkinPalette,
    unit: Float
) {
    if (mode == VisualizerMode.OFF) return
    val left = 24f * unit
    val top = 43f * unit
    val width = 75f * unit
    val height = 16f * unit

    when (mode) {
        VisualizerMode.SPECTRUM -> {
            val bands = snapshot.bands
            if (bands.isEmpty()) return
            val gap = 0.6f * unit
            val barWidth = ((width - gap * (bands.size - 1)) / bands.size).coerceAtLeast(0.8f)
            val bricks = 14
            val brickHeight = height / bricks
            bands.forEachIndexed { index, raw ->
                val level = raw.coerceIn(0f, 1f)
                val lit = (level * bricks).toInt()
                val x = left + index * (barWidth + gap)
                for (brick in 0 until lit) {
                    val fraction = brick.toFloat() / (bricks - 1)
                    drawRect(
                        color = skin.heatColorForFraction(fraction),
                        topLeft = Offset(x, top + height - (brick + 1) * brickHeight),
                        size = Size(barWidth, (brickHeight - 0.15f * unit).coerceAtLeast(0.6f))
                    )
                }
                val peak = snapshot.peaks.getOrElse(index) { 0f }.coerceIn(0f, 1f)
                if (peak > 0.04f) {
                    val peakBrick = (peak * bricks).toInt().coerceIn(0, bricks - 1)
                    drawRect(
                        color = skin.PeakCap,
                        topLeft = Offset(x, top + height - (peakBrick + 1) * brickHeight),
                        size = Size(barWidth, 1.2f * unit)
                    )
                }
            }
        }
        VisualizerMode.OSCILLOSCOPE -> {
            val wave = snapshot.waveform
            if (wave.isEmpty()) return
            val mid = top + height / 2f
            val amplitude = height * 0.44f
            val path = Path()
            val stepX = width / (wave.size - 1).coerceAtLeast(1)
            wave.forEachIndexed { index, sample ->
                val x = left + index * stepX
                val y = (mid - sample * amplitude).coerceIn(top + 1f, top + height - 1f)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = skin.LedGreenBright, style = Stroke(width = 1.2f * unit))
        }
        VisualizerMode.OFF -> Unit
    }
}

private fun DrawScope.blit(
    sheet: ImageBitmap?,
    rect: SpriteRect?,
    x: Float,
    y: Float,
    unit: Float
) {
    if (sheet == null || rect == null) return
    val w = (rect.width * unit).roundToInt().coerceAtLeast(1)
    val h = (rect.height * unit).roundToInt().coerceAtLeast(1)
    if (rect.x + rect.width > sheet.width || rect.y + rect.height > sheet.height) return
    drawImage(
        image = sheet,
        srcOffset = IntOffset(rect.x, rect.y),
        srcSize = IntSize(rect.width, rect.height),
        dstOffset = IntOffset((x * unit).roundToInt(), (y * unit).roundToInt()),
        dstSize = IntSize(w, h),
        filterQuality = FilterQuality.None
    )
}

private fun DrawScope.drawBitmapText(
    sheet: ImageBitmap?,
    text: String,
    x: Float,
    y: Float,
    unit: Float,
    maxChars: Int = Int.MAX_VALUE
) {
    if (sheet == null) return
    var cursor = x
    text.take(maxChars).forEach { char ->
        val glyph = SkinSprites.glyph(char) ?: SkinSprites.glyph('?') ?: return@forEach
        blit(sheet, glyph, cursor, y, unit)
        cursor += SkinSprites.GLYPH_WIDTH
    }
}
