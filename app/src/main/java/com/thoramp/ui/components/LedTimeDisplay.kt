package com.thoramp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.thoramp.data.Track
import com.thoramp.ui.theme.ThorColors

/**
 * Classic Winamp glowing neon-green 7-segment LED clock with play/pause/stop glyph.
 * Tap to toggle elapsed vs. remaining time.
 */
@Composable
fun LedTimeDisplay(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isPaused: Boolean,
    showRemaining: Boolean,
    onToggleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatted = Track.formatLedTimer(positionMs, remaining = showRemaining, totalMs = durationMs)
    val isNegative = formatted.startsWith("-")
    val digits = formatted.removePrefix("-") // "MM:SS"

    Row(
        modifier = modifier.clickable(onClick = onToggleMode),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Play / Pause / Stop indicator + tiny red/green dual status LED
        Canvas(modifier = Modifier.width(18.dp).height(24.dp)) {
            val w = size.width
            val h = size.height
            // Small status LEDs on left
            drawRect(
                color = if (isPlaying) ThorColors.LedGreen else ThorColors.LedGreenDim,
                topLeft = Offset(0f, h * 0.16f),
                size = Size(w * 0.22f, w * 0.22f)
            )
            drawRect(
                color = if (isPaused) ThorColors.LedAmber else if (!isPlaying) ThorColors.LedRed.copy(alpha = 0.7f) else Color(0xFF280808),
                topLeft = Offset(0f, h * 0.56f),
                size = Size(w * 0.22f, w * 0.22f)
            )

            // Play / Pause / Stop icon
            val ix = w * 0.36f
            val iw = w * 0.58f
            when {
                isPlaying -> {
                    val p = Path().apply {
                        moveTo(ix, h * 0.14f)
                        lineTo(ix + iw, h * 0.50f)
                        lineTo(ix, h * 0.86f)
                        close()
                    }
                    drawPath(p, color = ThorColors.LedGreen)
                }
                isPaused -> {
                    drawRect(ThorColors.LedGreen, Offset(ix, h * 0.18f), Size(iw * 0.36f, h * 0.64f))
                    drawRect(ThorColors.LedGreen, Offset(ix + iw * 0.58f, h * 0.18f), Size(iw * 0.36f, h * 0.64f))
                }
                else -> {
                    drawRect(ThorColors.LedGreen.copy(alpha = 0.85f), Offset(ix, h * 0.24f), Size(iw * 0.85f, h * 0.52f))
                }
            }
        }

        Spacer(Modifier.width(4.dp))

        // 7-segment clock canvas
        Canvas(modifier = Modifier.width(78.dp).height(26.dp)) {
            val lit = ThorColors.LedGreen
            val dim = ThorColors.LedGreenDim
            var cursorX = 0f

            // Optional minus sign for remaining time
            if (isNegative) {
                drawRect(lit, Offset(cursorX, size.height * 0.45f), Size(6.dp.toPx(), 2.2.dp.toPx()))
                cursorX += 8.dp.toPx()
            } else {
                cursorX += 3.dp.toPx()
            }

            val digitW = 13.dp.toPx()
            val digitH = size.height
            val gap = 3.5.dp.toPx()

            for (ch in digits) {
                if (ch == ':') {
                    val dotSize = 2.6.dp.toPx()
                    drawRect(lit, Offset(cursorX, digitH * 0.26f), Size(dotSize, dotSize))
                    drawRect(lit, Offset(cursorX, digitH * 0.64f), Size(dotSize, dotSize))
                    cursorX += dotSize + gap
                } else {
                    drawSevenSegmentDigit(ch - '0', cursorX, 0f, digitW, digitH, lit, dim)
                    cursorX += digitW + gap
                }
            }
        }
    }
}

private val SEGMENT_MASKS = intArrayOf(
    0b1111110, // 0: a b c d e f
    0b0110000, // 1: b c
    0b1101101, // 2: a b d e g
    0b1111001, // 3: a b c d g
    0b0110011, // 4: b c f g
    0b1011011, // 5: a c d f g
    0b1011111, // 6: a c d e f g
    0b1110000, // 7: a b c
    0b1111111, // 8: all
    0b1111011  // 9: a b c d f g
)

private fun DrawScope.drawSevenSegmentDigit(
    digit: Int,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    lit: Color,
    dim: Color
) {
    val mask = SEGMENT_MASKS[digit.coerceIn(0, 9)]
    val t = 2.1.dp.toPx()
    val pad = 1.0.dp.toPx()
    val halfH = h / 2f

    fun col(bit: Int): Color = if ((mask and bit) != 0) lit else dim

    // a (top)
    drawRect(col(0b1000000), Offset(x + t, y), Size(w - 2 * t, t))
    // b (top-right)
    drawRect(col(0b0100000), Offset(x + w - t, y + pad), Size(t, halfH - t / 2 - pad))
    // c (bottom-right)
    drawRect(col(0b0010000), Offset(x + w - t, halfH + pad), Size(t, halfH - t / 2 - pad))
    // d (bottom)
    drawRect(col(0b0001000), Offset(x + t, y + h - t), Size(w - 2 * t, t))
    // e (bottom-left)
    drawRect(col(0b0000100), Offset(x, halfH + pad), Size(t, halfH - t / 2 - pad))
    // f (top-left)
    drawRect(col(0b0000010), Offset(x, y + pad), Size(t, halfH - t / 2 - pad))
    // g (middle)
    drawRect(col(0b0000001), Offset(x + t, halfH - t / 2f), Size(w - 2 * t, t))
}
