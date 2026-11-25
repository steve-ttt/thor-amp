package com.thoramp.ui.components

import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.skin.SkinPalette
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Classic Winamp horizontal slider used for Volume (green -> orange/red ramp)
 * and Balance (center-detent stereo pan).
 */
@Composable
fun WinampHorizontalSlider(
    value: Float, // 0f..1f
    onValueChange: (Float) -> Unit,
    isBalance: Boolean = false,
    onDoubleTapReset: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestReset by rememberUpdatedState(onDoubleTapReset)

    Box(
        modifier = modifier
            .height(24.dp)
            .pointerInput(isBalance) {
                detectTapGestures(
                    onDoubleTap = { latestReset?.invoke() },
                    onTap = { pos ->
                        var frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        if (isBalance && abs(frac - 0.5f) < 0.08f) frac = 0.5f
                        latestOnChange(frac)
                    }
                )
            }
            .pointerInput(isBalance) {
                detectDragGestures { change, _ ->
                    change.consume()
                    var frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    if (isBalance && abs(frac - 0.5f) < 0.06f) frac = 0.5f
                    latestOnChange(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 7.dp.toPx()
            val trackY = (size.height - trackH) / 2f
            val thumbW = 18.dp.toPx()
            val thumbH = 14.dp.toPx()
            val usableW = (size.width - thumbW).coerceAtLeast(1f)
            val clamped = value.coerceIn(0f, 1f)

            // Recessed track groove
            val trackColor = if (isBalance) {
                val dev = abs(clamped - 0.5f) * 2f
                skin.heatColorForFraction(dev)
            } else {
                skin.heatColorForFraction(clamped)
            }

            drawRoundRect(
                color = skin.ChassisBorderDark,
                topLeft = Offset(0f, trackY - 1f),
                size = Size(size.width, trackH + 2f),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(trackColor.copy(alpha = 0.65f), trackColor, trackColor.copy(alpha = 0.75f))
                ),
                topLeft = Offset(1f, trackY),
                size = Size((size.width - 2f).coerceAtLeast(0f), trackH),
                cornerRadius = CornerRadius(2.5.dp.toPx())
            )

            // Center detent tick for balance
            if (isBalance) {
                val cx = size.width / 2f
                drawLine(skin.ChassisBorderDark, Offset(cx, trackY - 2f), Offset(cx, trackY + trackH + 2f), 1.5f)
            }

            // Classic metallic beveled thumb with 3 vertical grip lines
            val tx = clamped * usableW
            val ty = (size.height - thumbH) / 2f
            drawBeveledThumb(tx, ty, thumbW, thumbH, gold = false, verticalGrips = true, skin = skin)
        }
    }
}

/**
 * Full-width classic Winamp seekbar with metallic gold beveled scrubber thumb.
 */
@Composable
fun WinampSeekBar(
    progress: Float, // 0f..1f
    onSeekStart: () -> Unit = {},
    onSeekChange: (Float) -> Unit,
    onSeekFinish: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }
    val displayFraction = if (dragging) dragFraction else progress

    val latestOnChange by rememberUpdatedState(onSeekChange)
    val latestOnFinish by rememberUpdatedState(onSeekFinish)
    val latestOnStart by rememberUpdatedState(onSeekStart)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val frac = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestOnFinish(frac)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { pos ->
                        dragging = true
                        latestOnStart()
                        dragFraction = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestOnChange(dragFraction)
                    },
                    onDragEnd = {
                        dragging = false
                        latestOnFinish(dragFraction)
                    },
                    onDragCancel = {
                        dragging = false
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestOnChange(dragFraction)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grooveH = 10.dp.toPx()
            val grooveY = (size.height - grooveH) / 2f
            val thumbW = 34.dp.toPx()
            val thumbH = 14.dp.toPx()
            val usableW = (size.width - thumbW).coerceAtLeast(1f)
            val clamped = displayFraction.coerceIn(0f, 1f)

            // Recessed dark trough
            drawRect(color = Color(0xFF141824), topLeft = Offset(0f, grooveY), size = Size(size.width, grooveH))
            drawLine(skin.ChassisBorderDark, Offset(0f, grooveY), Offset(size.width, grooveY), 1.5f)
            drawLine(skin.ChassisBorderDark, Offset(0f, grooveY), Offset(0f, grooveY + grooveH), 1.5f)
            drawLine(skin.ChassisBorderLight.copy(alpha = 0.6f), Offset(0f, grooveY + grooveH), Offset(size.width, grooveY + grooveH), 1.2f)
            drawLine(skin.ChassisBorderLight.copy(alpha = 0.6f), Offset(size.width, grooveY), Offset(size.width, grooveY + grooveH), 1.2f)

            // Gold beveled thumb
            val tx = clamped * usableW
            val ty = (size.height - thumbH) / 2f
            drawBeveledThumb(tx, ty, thumbW, thumbH, gold = true, verticalGrips = false, skin = skin)
        }
    }
}

/**
 * Classic Winamp vertical EQ / Preamp fader with heat-colored slot (-12..+12 dB),
 * metallic silver beveled cap, and double-tap to snap back to 0 dB.
 */
@Composable
fun WinampVerticalEqSlider(
    gainDb: Float, // -12f..+12f
    onGainChange: (Float) -> Unit,
    onResetZero: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    val latestOnChange by rememberUpdatedState(onGainChange)
    val latestReset by rememberUpdatedState(onResetZero)

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { latestReset() },
                    onTap = { pos ->
                        val frac = 1f - (pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val db = -12f + frac * 24f
                        latestOnChange(if (abs(db) < 0.7f) 0f else db)
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val db = -12f + frac * 24f
                    latestOnChange(if (abs(db) < 0.45f) 0f else db)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frac = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
            val slotW = 7.dp.toPx()
            val slotX = (size.width - slotW) / 2f
            val capW = 14.dp.toPx().coerceAtMost(size.width - 2f)
            val capH = 14.dp.toPx()
            val usableH = (size.height - capH).coerceAtLeast(1f)

            // Color-coded heat slot matching Winamp 2.x (red at +12dB, yellow at 0dB, green at -12dB)
            val slotColor = skin.heatColorForFraction(frac)
            drawRect(
                color = skin.ChassisBorderDark,
                topLeft = Offset(slotX - 1.2f, 0f),
                size = Size(slotW + 2.4f, size.height)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(slotColor.copy(alpha = 0.65f), slotColor, slotColor.copy(alpha = 0.55f))
                ),
                topLeft = Offset(slotX, 1f),
                size = Size(slotW, (size.height - 2f).coerceAtLeast(0f))
            )

            // Subtle 0 dB center notch tick
            val midY = size.height / 2f
            drawLine(
                color = skin.LabelMuted.copy(alpha = 0.5f),
                start = Offset(0f, midY),
                end = Offset(slotX - 2f, midY),
                strokeWidth = 1f
            )
            drawLine(
                color = skin.LabelMuted.copy(alpha = 0.5f),
                start = Offset(slotX + slotW + 2f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1f
            )

            // Metallic beveled fader cap
            val capX = (size.width - capW) / 2f
            val capY = (1f - frac) * usableH
            drawBeveledThumb(capX, capY, capW, capH, gold = false, verticalGrips = false, horizontalEqGrips = true, skin = skin)
        }
    }
}

private fun DrawScope.drawBeveledThumb(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    gold: Boolean,
    verticalGrips: Boolean,
    horizontalEqGrips: Boolean = false,
    skin: SkinPalette
) {
    val brush = if (gold) {
        Brush.verticalGradient(listOf(skin.GoldHighlight, skin.GoldMid, skin.GoldShadow))
    } else {
        Brush.verticalGradient(listOf(skin.ButtonFaceTop, skin.ButtonFaceBottom))
    }
    drawRect(brush = brush, topLeft = Offset(x, y), size = Size(w, h))

    val hi = if (gold) Color(0xFFFFF4C8) else skin.ButtonHighlight
    val sh = if (gold) Color(0xFF473514) else skin.ButtonShadow

    drawLine(hi, Offset(x, y + 0.8f), Offset(x + w, y + 0.8f), 1.6f)
    drawLine(hi, Offset(x + 0.8f, y), Offset(x + 0.8f, y + h), 1.6f)
    drawLine(sh, Offset(x, y + h - 0.8f), Offset(x + w, y + h - 0.8f), 1.6f)
    drawLine(sh, Offset(x + w - 0.8f, y), Offset(x + w - 0.8f, y + h), 1.6f)

    if (verticalGrips) {
        val cx = x + w / 2f
        for (dx in listOf(-3.dp.toPx(), 0f, 3.dp.toPx())) {
            drawLine(skin.ButtonGlyph, Offset(cx + dx, y + 3.dp.toPx()), Offset(cx + dx, y + h - 3.dp.toPx()), 1.2f)
        }
    } else if (horizontalEqGrips) {
        val cy = y + h / 2f
        drawLine(skin.ButtonGlyph, Offset(x + 3.dp.toPx(), cy - 1.5.dp.toPx()), Offset(x + w - 3.dp.toPx(), cy - 1.5.dp.toPx()), 1.2f)
        drawLine(skin.ButtonGlyph, Offset(x + 3.dp.toPx(), cy + 1.5.dp.toPx()), Offset(x + w - 3.dp.toPx(), cy + 1.5.dp.toPx()), 1.2f)
    } else if (gold) {
        // Horizontal groove across gold seekbar thumb
        val cy = y + h / 2f
        drawLine(Color(0xFF5A4218), Offset(x + 3.dp.toPx(), cy), Offset(x + w - 3.dp.toPx(), cy), 1.4f)
        drawLine(Color(0xFFFFF2BC), Offset(x + 3.dp.toPx(), cy + 1.5f), Offset(x + w - 3.dp.toPx(), cy + 1.5f), 1f)
    }
}
