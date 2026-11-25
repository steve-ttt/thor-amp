package com.thoramp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.skin.SkinPalette
import com.thoramp.audio.VisualizerSnapshot
import com.thoramp.data.VisualizerMode

/**
 * Authentic Winamp 2.x 19-band segmented spectrum analyzer (with falling peak dots)
 * and classic neon-green oscilloscope mode. Tap to cycle Spectrum -> Oscilloscope -> Off.
 */
@Composable
fun SpectrumCanvas(
    snapshot: VisualizerSnapshot,
    mode: VisualizerMode,
    onCycleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Canvas(
        modifier = modifier.clickable(onClick = onCycleMode)
    ) {
        drawRect(color = skin.LcdBlack)

        // Subtle dotted blue baseline just like classic Winamp 2.x
        val dotStep = 4.dp.toPx()
        var dx = 2f
        while (dx < size.width) {
            drawRect(
                color = skin.ScopeGrid,
                topLeft = Offset(dx, size.height - 2f),
                size = Size(2f, 2f)
            )
            dx += dotStep
        }

        when (mode) {
            VisualizerMode.OFF -> Unit
            VisualizerMode.SPECTRUM -> drawSpectrumBars(snapshot, skin)
            VisualizerMode.OSCILLOSCOPE -> drawOscilloscope(snapshot, skin)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpectrumBars(
    snapshot: VisualizerSnapshot,
    skin: SkinPalette
) {
    val bands = snapshot.bands
    val peaks = snapshot.peaks
    val count = bands.size
    if (count == 0) return

    val gapX = 1.6.dp.toPx()
    val totalGap = gapX * (count - 1)
    val barW = ((size.width - totalGap) / count).coerceAtLeast(1.5f)
    val usableH = (size.height - 4f).coerceAtLeast(4f)

    // Classic Winamp discrete horizontal LED bricks
    val brickCount = 14
    val brickGap = 1.dp.toPx()
    val brickH = ((usableH - brickGap * (brickCount - 1)) / brickCount).coerceAtLeast(1.2f)

    for (i in 0 until count) {
        val x = i * (barW + gapX)
        val level = bands[i].coerceIn(0f, 1f)
        val litBricks = (level * brickCount).toInt()

        for (b in 0 until litBricks) {
            val frac = b.toFloat() / (brickCount - 1).coerceAtLeast(1)
            val y = usableH - (b + 1) * brickH - b * brickGap
            drawRect(
                color = skin.heatColorForFraction(frac),
                topLeft = Offset(x, y),
                size = Size(barW, brickH)
            )
        }

        val peak = peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
        if (peak > 0.04f) {
            val peakBrick = ((peak * brickCount).toInt()).coerceIn(0, brickCount - 1)
            val py = (usableH - (peakBrick + 1) * brickH - peakBrick * brickGap).coerceAtLeast(0f)
            drawRect(
                color = skin.PeakCap,
                topLeft = Offset(x, py),
                size = Size(barW, brickH.coerceAtMost(2.dp.toPx()))
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOscilloscope(
    snapshot: VisualizerSnapshot,
    skin: SkinPalette
) {
    val wave = snapshot.waveform
    if (wave.isEmpty()) return

    val midY = size.height / 2f
    val amp = (size.height * 0.44f)
    val path = Path()
    val stepX = size.width / (wave.size - 1).coerceAtLeast(1)

    for (i in wave.indices) {
        val x = i * stepX
        val y = (midY - wave[i] * amp).coerceIn(1f, size.height - 1f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    drawPath(
        path = path,
        color = skin.LedGreenBright,
        style = Stroke(width = 1.5.dp.toPx())
    )
    // Center hairline glow
    drawLine(
        color = Color(0xFF0A2E14),
        start = Offset(0f, midY),
        end = Offset(size.width, midY),
        strokeWidth = 0.8f
    )
}
