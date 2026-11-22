package com.thoramp.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Classic 90s brushed blue-slate Winamp deck chassis with 2px outer 3D bevel.
 */
fun Modifier.winampChassis(): Modifier = this.drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                ThorColors.ChassisTop,
                ThorColors.ChassisMid,
                ThorColors.ChassisBottom
            )
        )
    )
    val stroke = 1.5.dp.toPx()
    // Outer top & left highlight
    drawLine(ThorColors.ChassisBorderLight, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
    drawLine(ThorColors.ChassisBorderLight, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
    // Outer bottom & right deep shadow
    drawLine(ThorColors.ChassisBorderDark, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
    drawLine(ThorColors.ChassisBorderDark, Offset(size.width - stroke / 2, 0f), Offset(size.width - stroke / 2, size.height), stroke)
    // Inner subtle metallic bevel
    val inset = stroke * 1.5f
    drawRect(
        color = ThorColors.ChassisBorderMid.copy(alpha = 0.45f),
        topLeft = Offset(inset, inset),
        size = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
    )
}

/**
 * Sunken pitch-black LCD display well (timer, spectrum, marquee, bitrate, playlist).
 */
fun Modifier.winampRecessedLcd(
    background: Color = ThorColors.LcdBlack,
    bevelWidth: Dp = 1.5.dp
): Modifier = this.drawBehind {
    drawRect(color = background)
    val s = bevelWidth.toPx()
    // Top & Left dark shadow
    drawLine(ThorColors.LcdBevelTopLeft, Offset(0f, s / 2), Offset(size.width, s / 2), s)
    drawLine(ThorColors.LcdBevelTopLeft, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
    // Bottom & Right metallic catch-light
    drawLine(ThorColors.LcdBevelBottomRight, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
    drawLine(ThorColors.LcdBevelBottomRight, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)
}

/**
 * Raised or depressed classic Winamp metallic silver-blue button surface.
 */
fun Modifier.winampButtonSurface(pressed: Boolean = false): Modifier = this.drawBehind {
    val brush = if (pressed) {
        Brush.verticalGradient(listOf(ThorColors.ButtonFacePressedTop, ThorColors.ButtonFacePressedBottom))
    } else {
        Brush.verticalGradient(listOf(ThorColors.ButtonFaceTop, ThorColors.ButtonFaceBottom))
    }
    drawRect(brush = brush)

    val s = 1.25.dp.toPx()
    val tl = if (pressed) ThorColors.ButtonShadow else ThorColors.ButtonHighlight
    val br = if (pressed) ThorColors.ButtonHighlight else ThorColors.ButtonShadow

    drawLine(tl, Offset(0f, s / 2), Offset(size.width, s / 2), s)
    drawLine(tl, Offset(s / 2, 0f), Offset(s / 2, size.height), s)
    drawLine(br, Offset(0f, size.height - s / 2), Offset(size.width, size.height - s / 2), s)
    drawLine(br, Offset(size.width - s / 2, 0f), Offset(size.width - s / 2, size.height), s)

    // Crisp outer 1px dark separator so adjacent transport buttons pop
    drawRect(
        color = ThorColors.ChassisBorderDark.copy(alpha = 0.7f),
        topLeft = Offset.Zero,
        size = size,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.75.dp.toPx())
    )
}
