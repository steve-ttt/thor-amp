package com.thoramp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thoramp.ui.skin.LocalThorSkin

/**
 * Classic 90s brushed Winamp deck chassis with 2px outer 3D bevel.
 * Reads the active skin palette from [LocalThorSkin].
 */
@Composable
fun Modifier.winampChassis(): Modifier {
    val skin = LocalThorSkin.current.palette
    return this.drawBehind {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    skin.ChassisTop,
                    skin.ChassisMid,
                    skin.ChassisBottom
                )
            )
        )
        val stroke = 1.5.dp.toPx()
        // Outer top & left highlight
        drawLine(skin.ChassisBorderLight, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
        drawLine(skin.ChassisBorderLight, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
        // Outer bottom & right deep shadow
        drawLine(skin.ChassisBorderDark, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
        drawLine(skin.ChassisBorderDark, Offset(size.width - stroke / 2, 0f), Offset(size.width - stroke / 2, size.height), stroke)
        // Inner subtle metallic bevel
        val inset = stroke * 1.5f
        drawRect(
            color = skin.ChassisBorderMid.copy(alpha = 0.45f),
            topLeft = Offset(inset, inset),
            size = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )
    }
}

/**
 * Sunken pitch-black LCD display well (timer, spectrum, marquee, bitrate, playlist).
 * Pass [background] to override the skin's LCD black (e.g. playlist background).
 */
@Composable
fun Modifier.winampRecessedLcd(
    background: Color? = null,
    bevelWidth: Dp = 1.5.dp
): Modifier {
    val skin = LocalThorSkin.current.palette
    return this.drawBehind {
        drawRect(color = background ?: skin.LcdBlack)
        val s = bevelWidth.toPx()
        // Top & Left dark shadow
        drawLine(skin.LcdBevelTopLeft, Offset(0f, s / 2), Offset(size.width, s / 2), s)
        drawLine(skin.LcdBevelTopLeft, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
        // Bottom & Right metallic catch-light
        drawLine(skin.LcdBevelBottomRight, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
        drawLine(skin.LcdBevelBottomRight, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)
    }
}

/**
 * Raised or depressed classic Winamp metallic button surface.
 */
@Composable
fun Modifier.winampButtonSurface(pressed: Boolean = false): Modifier {
    val skin = LocalThorSkin.current.palette
    return this.drawBehind {
        val brush = if (pressed) {
            Brush.verticalGradient(listOf(skin.ButtonFacePressedTop, skin.ButtonFacePressedBottom))
        } else {
            Brush.verticalGradient(listOf(skin.ButtonFaceTop, skin.ButtonFaceBottom))
        }
        drawRect(brush = brush)

        val s = 1.25.dp.toPx()
        val tl = if (pressed) skin.ButtonShadow else skin.ButtonHighlight
        val br = if (pressed) skin.ButtonHighlight else skin.ButtonShadow

        drawLine(tl, Offset(0f, s / 2), Offset(size.width, s / 2), s)
        drawLine(tl, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
        drawLine(br, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
        drawLine(br, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)

        // Crisp outer 1px dark separator so adjacent transport buttons pop
        drawRect(
            color = skin.ChassisBorderDark.copy(alpha = 0.7f),
            topLeft = Offset.Zero,
            size = size,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.75.dp.toPx())
        )
    }
}
