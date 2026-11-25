package com.thoramp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thoramp.ui.skin.LocalThorSkin
import com.thoramp.ui.theme.winampButtonSurface

enum class TransportGlyph { PREV, PLAY, PAUSE, STOP, NEXT, EJECT }

@Composable
fun WinampTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    fontSize: TextUnit = 10.sp
) {
    val skin = LocalThorSkin.current.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(height)
            .winampButtonSurface(pressed = pressed)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = skin.ButtonGlyph,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = if (pressed) Modifier.offset(x = 0.5.dp, y = 0.5.dp) else Modifier
        )
    }
}

@Composable
fun WinampLedToggleButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    fontSize: TextUnit = 9.5.sp,
    ledColor: Color = Color.Unspecified,
    badge: String? = null
) {
    val skin = LocalThorSkin.current.palette
    val resolvedLedColor = if (ledColor == Color.Unspecified) skin.LedGreenBright else ledColor
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Row(
        modifier = modifier
            .height(height)
            .winampButtonSurface(pressed = pressed || active)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Classic Winamp miniature LED indicator pip
        Canvas(modifier = Modifier.size(6.dp)) {
            drawRect(color = skin.ChassisBorderDark)
            drawRect(
                color = if (active) resolvedLedColor else skin.LedOff,
                topLeft = Offset(1f, 1f),
                size = Size(size.width - 2f, size.height - 2f)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (badge != null) "$text $badge" else text,
            color = skin.ButtonGlyph,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = if (pressed) Modifier.offset(x = 0.5.dp, y = 0.5.dp) else Modifier
        )
    }
}

@Composable
fun WinampTransportButton(
    glyph: TransportGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 34.dp,
    activeHighlight: Boolean = false
) {
    val skin = LocalThorSkin.current.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(height)
            .winampButtonSurface(pressed = pressed || activeHighlight)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val glyphOffset = if (pressed) Modifier.offset(0.75.dp, 0.75.dp) else Modifier
        Canvas(modifier = Modifier.size(16.dp).then(glyphOffset)) {
            val w = size.width
            val h = size.height
            val color = if (activeHighlight) Color(0xFF005500) else skin.ButtonGlyph
            val stroke = Stroke(width = 1.4.dp.toPx())

            when (glyph) {
                TransportGlyph.PREV -> {
                    drawRect(color = color, topLeft = Offset(w * 0.12f, h * 0.16f), size = Size(w * 0.14f, h * 0.68f))
                    val tri = Path().apply {
                        moveTo(w * 0.86f, h * 0.16f)
                        lineTo(w * 0.30f, h * 0.50f)
                        lineTo(w * 0.86f, h * 0.84f)
                        close()
                    }
                    drawPath(tri, color = color, style = stroke)
                }
                TransportGlyph.PLAY -> {
                    val tri = Path().apply {
                        moveTo(w * 0.22f, h * 0.14f)
                        lineTo(w * 0.86f, h * 0.50f)
                        lineTo(w * 0.22f, h * 0.86f)
                        close()
                    }
                    drawPath(tri, color = color, style = stroke)
                }
                TransportGlyph.PAUSE -> {
                    drawRect(color = color, topLeft = Offset(w * 0.20f, h * 0.16f), size = Size(w * 0.22f, h * 0.68f), style = stroke)
                    drawRect(color = color, topLeft = Offset(w * 0.58f, h * 0.16f), size = Size(w * 0.22f, h * 0.68f), style = stroke)
                }
                TransportGlyph.STOP -> {
                    drawRect(color = color, topLeft = Offset(w * 0.20f, h * 0.20f), size = Size(w * 0.60f, h * 0.60f), style = stroke)
                }
                TransportGlyph.NEXT -> {
                    val tri = Path().apply {
                        moveTo(w * 0.14f, h * 0.16f)
                        lineTo(w * 0.70f, h * 0.50f)
                        lineTo(w * 0.14f, h * 0.84f)
                        close()
                    }
                    drawPath(tri, color = color, style = stroke)
                    drawRect(color = color, topLeft = Offset(w * 0.74f, h * 0.16f), size = Size(w * 0.14f, h * 0.68f))
                }
                TransportGlyph.EJECT -> {
                    val tri = Path().apply {
                        moveTo(w * 0.16f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.16f)
                        lineTo(w * 0.84f, h * 0.56f)
                        close()
                    }
                    drawPath(tri, color = color, style = stroke)
                    drawRect(color = color, topLeft = Offset(w * 0.16f, h * 0.70f), size = Size(w * 0.68f, h * 0.14f))
                }
            }
        }
    }
}

/**
 * Iconic Thor-Amp bottom-right badge combining Mjölnir steel hammer + Winamp golden lightning bolt.
 * Tapping opens the offline Privacy Proof & About dialog.
 */
@Composable
fun ThorMjolnirEmblemButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalThorSkin.current.palette
    Box(
        modifier = modifier
            .size(34.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height

            // Mjölnir steel hammer silhouette
            val hammerHead = Path().apply {
                moveTo(w * 0.14f, h * 0.18f)
                lineTo(w * 0.86f, h * 0.18f)
                lineTo(w * 0.92f, h * 0.28f)
                lineTo(w * 0.92f, h * 0.46f)
                lineTo(w * 0.86f, h * 0.52f)
                lineTo(w * 0.14f, h * 0.52f)
                lineTo(w * 0.08f, h * 0.46f)
                lineTo(w * 0.08f, h * 0.28f)
                close()
            }
            drawPath(hammerHead, color = skin.ThorSteel)
            drawPath(hammerHead, color = skin.ChassisBorderDark, style = Stroke(width = 1.2f))
            // Hammer top bevel highlight
            drawLine(
                color = skin.ThorSteelLight,
                start = Offset(w * 0.16f, h * 0.22f),
                end = Offset(w * 0.84f, h * 0.22f),
                strokeWidth = 2f
            )
            // Handle: warm wood with a bright centre stripe so it reads clearly
            // against both the steel head and the dark chassis.
            val handleLeft = w * 0.36f
            val handleTop = h * 0.52f
            val handleWidth = w * 0.28f
            val handleHeight = h * 0.36f
            drawRect(
                color = Color(0xFF9A6634),
                topLeft = Offset(handleLeft, handleTop),
                size = Size(handleWidth, handleHeight)
            )
            drawRect(
                color = Color(0xFFD9A45B),
                topLeft = Offset(w * 0.47f, handleTop + h * 0.02f),
                size = Size(w * 0.06f, handleHeight - h * 0.04f)
            )
            drawRect(
                color = Color(0xFF33200E),
                topLeft = Offset(handleLeft, handleTop),
                size = Size(handleWidth, handleHeight),
                style = Stroke(width = 1.2f)
            )
            // Small pommel cap
            drawRect(
                color = Color(0xFFC08A48),
                topLeft = Offset(w * 0.32f, h * 0.87f),
                size = Size(w * 0.36f, h * 0.05f)
            )
            drawRect(
                color = Color(0xFF33200E),
                topLeft = Offset(w * 0.32f, h * 0.87f),
                size = Size(w * 0.36f, h * 0.05f),
                style = Stroke(width = 1f)
            )

            // Golden Winamp-style lightning bolt, smaller and tilted 45°, kept over
            // the hammer head so the handle stays visible.
            val bolt = Path().apply {
                moveTo(w * 0.60f, h * 0.06f)
                lineTo(w * 0.28f, h * 0.50f)
                lineTo(w * 0.52f, h * 0.50f)
                lineTo(w * 0.38f, h * 0.94f)
                lineTo(w * 0.78f, h * 0.40f)
                lineTo(w * 0.54f, h * 0.40f)
                close()
            }
            val innerBolt = Path().apply {
                moveTo(w * 0.57f, h * 0.14f)
                lineTo(w * 0.36f, h * 0.47f)
                lineTo(w * 0.53f, h * 0.47f)
                lineTo(w * 0.44f, h * 0.80f)
                lineTo(w * 0.70f, h * 0.43f)
                lineTo(w * 0.52f, h * 0.43f)
                close()
            }
            // Centered on the emblem and doubled in size, tilted 45°.
            val boltPivot = Offset(w * 0.5f, h * 0.5f)
            withTransform({
                scale(0.92f, 0.92f, boltPivot)
                rotate(45f, boltPivot)
            }) {
                drawPath(bolt, color = skin.ThorGold)
                drawPath(bolt, color = skin.ThorGoldDark, style = Stroke(width = 1.3f))
                drawPath(innerBolt, color = skin.ThorGoldBright)
            }
        }
    }
}
