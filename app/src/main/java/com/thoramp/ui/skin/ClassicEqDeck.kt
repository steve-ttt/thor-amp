package com.thoramp.ui.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.thoramp.audio.EqState
import com.thoramp.data.skin.SkinSprites
import com.thoramp.data.skin.SpriteRect
import com.thoramp.data.skin.WszAtlases
import kotlin.math.roundToInt

private const val EQ_WIDTH = 275f
private const val EQ_HEIGHT = 116f

/**
 * Authentic Winamp 2.x equalizer, rendered from `eqmain.bmp` at 275×116:
 * skin background/titlebar, ON/AUTO/PRESETS buttons, response graph, preamp and
 * ten faders using the 28 pre-rendered 14×63 slider backgrounds plus 11×11 thumbs.
 */
@Composable
fun ClassicEqDeck(
    eqState: EqState,
    atlases: WszAtlases,
    onToggleEnabled: () -> Unit,
    onToggleAuto: () -> Unit,
    onPreampChange: (Float) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onOpenPresets: () -> Unit,
    onCloseEq: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    val sheet = atlases.eqmain ?: return
    var pressedId by remember { mutableIntStateOf(0) }

    ClassicSurface(
        designWidth = EQ_WIDTH,
        designHeight = EQ_HEIGHT,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.size(EQ_WIDTH.dp, EQ_HEIGHT.dp)) {
                val unit = size.width / EQ_WIDTH
                blitSheet(sheet, SkinSprites.EQ_BACKGROUND, 0f, 0f, unit)
                blitSheet(sheet, SkinSprites.EQ_TITLEBAR_ACTIVE, 0f, 0f, unit)
                blitSheet(
                    sheet,
                    if (pressedId == 4) SkinSprites.EQ_CLOSE_ACTIVE else SkinSprites.EQ_CLOSE,
                    264f, 3f, unit
                )

                blitSheet(
                    sheet,
                    when {
                        eqState.enabled && pressedId == 1 -> SkinSprites.EQ_ON_SELECTED_DEPRESSED
                        eqState.enabled -> SkinSprites.EQ_ON_SELECTED
                        pressedId == 1 -> SkinSprites.EQ_ON_DEPRESSED
                        else -> SkinSprites.EQ_ON_OFF
                    },
                    14f, 18f, unit
                )
                blitSheet(
                    sheet,
                    when {
                        eqState.autoEnabled && pressedId == 2 -> SkinSprites.EQ_AUTO_SELECTED_DEPRESSED
                        eqState.autoEnabled -> SkinSprites.EQ_AUTO_SELECTED
                        pressedId == 2 -> SkinSprites.EQ_AUTO_DEPRESSED
                        else -> SkinSprites.EQ_AUTO_OFF
                    },
                    40f, 18f, unit
                )
                blitSheet(
                    sheet,
                    if (pressedId == 3) SkinSprites.EQ_PRESETS_PRESSED else SkinSprites.EQ_PRESETS,
                    217f, 18f, unit
                )

                // Response graph
                blitSheet(sheet, SkinSprites.EQ_GRAPH, 86f, 17f, unit)
                drawEqSpline(eqState, skin, unit)

                drawFader(sheet, preampPercent(eqState.preampDb), 21f, unit)
                eqState.bandGainsDb.forEachIndexed { index, gain ->
                    drawFader(sheet, gainPercent(gain), 78f + index * 18f, unit)
                }
            }

            // --- buttons -----------------------------------------------------
            ClassicPressArea(14f, 18f, 26f, 12f, { pressedId = if (it) 1 else 0 }, onToggleEnabled)
            ClassicPressArea(40f, 18f, 32f, 12f, { pressedId = if (it) 2 else 0 }, onToggleAuto)
            ClassicPressArea(217f, 18f, 44f, 12f, { pressedId = if (it) 3 else 0 }, onOpenPresets)
            ClassicPressArea(264f, 3f, 9f, 9f, { pressedId = if (it) 4 else 0 }, onCloseEq)

            // --- quick gain shortcuts ---------------------------------------
            ClassicTapArea(45f, 36f, 22f, 8f) { eqState.bandGainsDb.indices.forEach { onBandChange(it, 12f) } }
            ClassicTapArea(45f, 64f, 22f, 8f) { eqState.bandGainsDb.indices.forEach { onBandChange(it, 0f) } }
            ClassicTapArea(45f, 95f, 22f, 8f) { eqState.bandGainsDb.indices.forEach { onBandChange(it, -12f) } }

            // --- faders ------------------------------------------------------
            ClassicVerticalDragArea(21f, 38f, 14f, 63f) { fraction ->
                onPreampChange(dbFromFraction(fraction))
            }
            repeat(10) { index ->
                ClassicVerticalDragArea(78f + index * 18f, 38f, 14f, 63f) { fraction ->
                    onBandChange(index, dbFromFraction(fraction))
                }
            }
        }
    }
}

private fun preampPercent(db: Float): Float = ((db + 12f) / 24f * 100f).coerceIn(0f, 100f)

private fun gainPercent(db: Float): Float = ((db + 12f) / 24f * 100f).coerceIn(0f, 100f)

private fun dbFromFraction(fraction: Float): Float {
    val gain = 12f - fraction.coerceIn(0f, 1f) * 24f
    return (gain * 10f).roundToInt() / 10f
}

private fun DrawScope.drawFader(
    sheet: ImageBitmap,
    percent: Float,
    x: Float,
    unit: Float
) {
    blitSheet(sheet, SkinSprites.eqSliderFrame(percent), x, SkinSprites.EQ_FADER_TOP, unit)
    val thumbY = SkinSprites.EQ_FADER_TOP +
        (1f - percent / 100f) * SkinSprites.EQ_THUMB_TRAVEL
    blitSheet(sheet, SkinSprites.EQ_THUMB, x + 1f, thumbY, unit)
}

private fun DrawScope.drawEqSpline(
    eqState: EqState,
    skin: SkinPalette,
    unit: Float
) {
    val graphLeft = 86f
    val graphTop = 17f
    val graphWidth = 113f
    val graphHeight = 19f
    val count = eqState.bandGainsDb.size
    if (count == 0) return

    val path = Path()
    eqState.bandGainsDb.forEachIndexed { index, gain ->
        val x = (graphLeft + (index + 0.5f) * (graphWidth / count)) * unit
        val normalized = ((gain + 12f) / 24f).coerceIn(0f, 1f)
        val y = (graphTop + (1f - normalized) * graphHeight) * unit
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = if (eqState.enabled) skin.LedGreenBright else skin.LabelMuted,
        style = Stroke(width = 1.3f * unit)
    )
}

private fun DrawScope.blitSheet(
    sheet: ImageBitmap,
    rect: SpriteRect,
    x: Float,
    y: Float,
    unit: Float
) {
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
