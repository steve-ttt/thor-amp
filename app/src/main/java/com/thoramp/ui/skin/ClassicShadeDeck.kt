package com.thoramp.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.thoramp.data.Track
import com.thoramp.data.skin.SkinSprites
import com.thoramp.data.skin.SpriteRect
import com.thoramp.data.skin.WszAtlases
import com.thoramp.ui.decks.MainDeckState
import kotlin.math.roundToInt

private const val SHADE_WIDTH = 275f
private const val SHADE_HEIGHT = 14f

/**
 * Classic Winamp 2.x windowshade mode: the 275×14 shade titlebar from
 * `titlebar.bmp` with bitmap mini-time, shade position thumb, and hit targets over
 * the skin's own mini transport/window buttons.
 */
@Composable
fun ClassicShadeDeck(
    state: MainDeckState,
    atlases: WszAtlases,
    onPrevious: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onEject: () -> Unit,
    onToggleTimeMode: () -> Unit,
    onToggleWindowShade: () -> Unit,
    onSeekFinish: (Float) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val time = Track.formatLedTimer(state.positionMs, state.showRemainingTime, state.durationMs)
    val digits = time.filter { it.isDigit() }.padStart(4, '0').takeLast(4)
    val showMinus = time.startsWith("-")

    ClassicSurface(
        designWidth = SHADE_WIDTH,
        designHeight = SHADE_HEIGHT,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.size(SHADE_WIDTH.dp, SHADE_HEIGHT.dp)) {
                val unit = size.width / SHADE_WIDTH
                blitSprite(atlases.titlebar, SkinSprites.TITLEBAR_SHADE_ACTIVE, 0f, 0f, unit)
                blitSprite(atlases.titlebar, SkinSprites.SHADE_POSITION_BACKGROUND, 226f, 4f, unit)

                if (atlases.text != null) {
                    if (state.isLive) {
                        drawShadeText(atlases.text, "LIVE", 134f, 4f, unit)
                    } else {
                        if (showMinus) {
                            drawShadeGlyph(atlases.text, '-', 128f, 4f, unit)
                        }
                        val xs = floatArrayOf(134f, 139f, 147f, 152f)
                        digits.forEachIndexed { index, char ->
                            val digit = char.digitToIntOrNull()
                            if (digit != null) drawShadeGlyph(atlases.text, '0' + digit, xs[index], 4f, unit)
                        }
                    }
                }

                if (!state.isLive && state.durationMs > 0L) {
                    val progress = (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    blitSprite(
                        atlases.titlebar,
                        SkinSprites.SHADE_POSITION_THUMB,
                        226f + progress * 14f,
                        4f,
                        unit
                    )
                }
                blitSprite(atlases.titlebar, SkinSprites.SHADE_BUTTON_SELECTED, 254f, 3f, unit)
                blitSprite(atlases.titlebar, SkinSprites.CLOSE_BUTTON, 264f, 3f, unit)
            }

            // Mini transport hit targets over the skin's painted icons
            ClassicTapArea(169f, 2f, 7f, 10f, onPrevious)
            ClassicTapArea(176f, 2f, 10f, 10f, onPlay)
            ClassicTapArea(186f, 2f, 9f, 10f, onPause)
            ClassicTapArea(195f, 2f, 9f, 10f, onStop)
            ClassicTapArea(204f, 2f, 10f, 10f, onNext)
            ClassicTapArea(215f, 2f, 10f, 10f, onEject)

            ClassicTapArea(127f, 4f, 25f, 6f, onToggleTimeMode)
            ClassicDragArea(
                x = 226f, y = 4f, width = 17f, height = 7f,
                onFraction = {},
                onFinish = onSeekFinish
            )
            ClassicTapArea(254f, 3f, 9f, 9f, onToggleWindowShade)
            ClassicTapArea(264f, 3f, 9f, 9f, onOpenAbout)
        }
    }
}

private fun DrawScope.drawShadeText(
    sheet: ImageBitmap,
    value: String,
    x: Float,
    y: Float,
    unit: Float
) {
    var cursor = x
    value.forEach { char ->
        drawShadeGlyph(sheet, char, cursor, y, unit)
        cursor += SkinSprites.GLYPH_WIDTH
    }
}

private fun DrawScope.drawShadeGlyph(
    sheet: ImageBitmap,
    char: Char,
    x: Float,
    y: Float,
    unit: Float
) {
    val glyph = SkinSprites.glyph(char) ?: return
    blitSprite(sheet, glyph, x, y, unit)
}

private fun DrawScope.blitSprite(
    sheet: ImageBitmap?,
    rect: SpriteRect,
    x: Float,
    y: Float,
    unit: Float
) {
    if (sheet == null) return
    if (rect.x + rect.width > sheet.width || rect.y + rect.height > sheet.height) return
    drawImage(
        image = sheet,
        srcOffset = IntOffset(rect.x, rect.y),
        srcSize = IntSize(rect.width, rect.height),
        dstOffset = IntOffset((x * unit).roundToInt(), (y * unit).roundToInt()),
        dstSize = IntSize(
            (rect.width * unit).roundToInt().coerceAtLeast(1),
            (rect.height * unit).roundToInt().coerceAtLeast(1)
        ),
        filterQuality = FilterQuality.None
    )
}
