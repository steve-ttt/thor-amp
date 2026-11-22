package com.thoramp.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Authentic classic Winamp 2.x color palette for Thor-Amp.
 * Structured as tokens so alternate skins or .wsz loaders can plug in cleanly later.
 */
object ThorColors {
    // Chassis & Metallic Slate Surfaces
    val AppBackdrop = Color(0xFF0A0C12)
    val ChassisTop = Color(0xFF2B3046)
    val ChassisMid = Color(0xFF202436)
    val ChassisBottom = Color(0xFF161926)
    val ChassisBorderLight = Color(0xFF565E7E)
    val ChassisBorderMid = Color(0xFF3A415C)
    val ChassisBorderDark = Color(0xFF0B0D14)

    // Titlebar Gold / Amber Grip Bars
    val GoldHighlight = Color(0xFFF0D794)
    val GoldMid = Color(0xFFC5A356)
    val GoldShadow = Color(0xFF6B5322)
    val TitleText = Color(0xFFDDE3F2)
    val TitleTextInactive = Color(0xFF9EA6BD)

    // Classic Silver-Blue Beveled Buttons
    val ButtonFaceTop = Color(0xFFD0D7E5)
    val ButtonFaceBottom = Color(0xFF939DB2)
    val ButtonFacePressedTop = Color(0xFF8C96AC)
    val ButtonFacePressedBottom = Color(0xFFB3BCD0)
    val ButtonHighlight = Color(0xFFF2F5FC)
    val ButtonShadow = Color(0xFF424A5E)
    val ButtonGlyph = Color(0xFF1A1E2E)
    val ButtonGlyphHighlight = Color(0xFFE6ECF7)

    // Recessed Black LCD Displays
    val LcdBlack = Color(0xFF000000)
    val LcdBevelTopLeft = Color(0xFF0D1019)
    val LcdBevelBottomRight = Color(0xFF4A526D)

    // Classic Neon Winamp Green & Status LEDs
    val LedGreen = Color(0xFF00EE00)
    val LedGreenBright = Color(0xFF26FF26)
    val LedGreenDim = Color(0xFF0A2A0A)
    val LedOff = Color(0xFF223026)
    val LedRed = Color(0xFFE82828)
    val LedAmber = Color(0xFFFFB000)
    val LabelMuted = Color(0xFF8C94AB)
    val LabelLight = Color(0xFFC7CFE2)

    // Spectrum Analyzer / EQ Heat Ramp (Green -> Yellow -> Orange -> Red)
    val HeatLow = Color(0xFF00E000)
    val HeatMidLow = Color(0xFF84EE00)
    val HeatMid = Color(0xFFEBD400)
    val HeatMidHigh = Color(0xFFFF7C00)
    val HeatHigh = Color(0xFFFF1800)
    val PeakCap = Color(0xFFD2DAE8)
    val ScopeGrid = Color(0xFF14384E)

    // Classic Winamp Playlist Editor Colors
    val PlaylistBg = Color(0xFF000000)
    val PlaylistTrackGreen = Color(0xFF00E600)
    val PlaylistCurrentWhite = Color(0xFFFFFFFF)
    val PlaylistSelectedBg = Color(0xFF0000C6)
    val PlaylistDivider = Color(0xFF121826)

    // Thor-Amp Mjölnir & Lightning Emblem Colors
    val ThorGoldBright = Color(0xFFFFF176)
    val ThorGold = Color(0xFFFFB300)
    val ThorGoldDark = Color(0xFF8C5800)
    val ThorSteelLight = Color(0xFFB8C2DA)
    val ThorSteel = Color(0xFF7B859E)

    fun heatColorForFraction(fraction: Float): Color {
        val f = fraction.coerceIn(0f, 1f)
        return when {
            f < 0.25f -> lerpColor(HeatLow, HeatMidLow, f / 0.25f)
            f < 0.52f -> lerpColor(HeatMidLow, HeatMid, (f - 0.25f) / 0.27f)
            f < 0.78f -> lerpColor(HeatMid, HeatMidHigh, (f - 0.52f) / 0.26f)
            else -> lerpColor(HeatMidHigh, HeatHigh, (f - 0.78f) / 0.22f)
        }
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * k,
            green = a.green + (b.green - a.green) * k,
            blue = a.blue + (b.blue - a.blue) * k,
            alpha = 1f
        )
    }
}
