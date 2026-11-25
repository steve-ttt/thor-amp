package com.thoramp.ui.skin

import androidx.compose.ui.graphics.Color
import com.thoramp.ui.theme.ThorColors

/**
 * Complete color token set for one Thor-Amp skin.
 *
 * Property names intentionally mirror [ThorColors] (including capitalization) so every
 * existing `ThorColors.X` reference can be migrated to `skin.X` mechanically and the
 * Classic Slate skin stays byte-identical to the original palette.
 */
data class SkinPalette(
    // Chassis & metallic surfaces
    val AppBackdrop: Color = ThorColors.AppBackdrop,
    val ChassisTop: Color = ThorColors.ChassisTop,
    val ChassisMid: Color = ThorColors.ChassisMid,
    val ChassisBottom: Color = ThorColors.ChassisBottom,
    val ChassisBorderLight: Color = ThorColors.ChassisBorderLight,
    val ChassisBorderMid: Color = ThorColors.ChassisBorderMid,
    val ChassisBorderDark: Color = ThorColors.ChassisBorderDark,

    // Titlebar gold / amber grip bars
    val GoldHighlight: Color = ThorColors.GoldHighlight,
    val GoldMid: Color = ThorColors.GoldMid,
    val GoldShadow: Color = ThorColors.GoldShadow,
    val TitleText: Color = ThorColors.TitleText,
    val TitleTextInactive: Color = ThorColors.TitleTextInactive,

    // Beveled buttons
    val ButtonFaceTop: Color = ThorColors.ButtonFaceTop,
    val ButtonFaceBottom: Color = ThorColors.ButtonFaceBottom,
    val ButtonFacePressedTop: Color = ThorColors.ButtonFacePressedTop,
    val ButtonFacePressedBottom: Color = ThorColors.ButtonFacePressedBottom,
    val ButtonHighlight: Color = ThorColors.ButtonHighlight,
    val ButtonShadow: Color = ThorColors.ButtonShadow,
    val ButtonGlyph: Color = ThorColors.ButtonGlyph,
    val ButtonGlyphHighlight: Color = ThorColors.ButtonGlyphHighlight,

    // Recessed LCD displays
    val LcdBlack: Color = ThorColors.LcdBlack,
    val LcdBevelTopLeft: Color = ThorColors.LcdBevelTopLeft,
    val LcdBevelBottomRight: Color = ThorColors.LcdBevelBottomRight,

    // LEDs & labels
    val LedGreen: Color = ThorColors.LedGreen,
    val LedGreenBright: Color = ThorColors.LedGreenBright,
    val LedGreenDim: Color = ThorColors.LedGreenDim,
    val LedOff: Color = ThorColors.LedOff,
    val LedRed: Color = ThorColors.LedRed,
    val LedAmber: Color = ThorColors.LedAmber,
    val LabelMuted: Color = ThorColors.LabelMuted,
    val LabelLight: Color = ThorColors.LabelLight,

    // Spectrum / EQ heat ramp
    val HeatLow: Color = ThorColors.HeatLow,
    val HeatMidLow: Color = ThorColors.HeatMidLow,
    val HeatMid: Color = ThorColors.HeatMid,
    val HeatMidHigh: Color = ThorColors.HeatMidHigh,
    val HeatHigh: Color = ThorColors.HeatHigh,
    val PeakCap: Color = ThorColors.PeakCap,
    val ScopeGrid: Color = ThorColors.ScopeGrid,

    // Playlist editor
    val PlaylistBg: Color = ThorColors.PlaylistBg,
    val PlaylistTrackGreen: Color = ThorColors.PlaylistTrackGreen,
    val PlaylistCurrentWhite: Color = ThorColors.PlaylistCurrentWhite,
    val PlaylistSelectedBg: Color = ThorColors.PlaylistSelectedBg,
    val PlaylistDivider: Color = ThorColors.PlaylistDivider,

    // Mjölnir emblem
    val ThorGoldBright: Color = ThorColors.ThorGoldBright,
    val ThorGold: Color = ThorColors.ThorGold,
    val ThorGoldDark: Color = ThorColors.ThorGoldDark,
    val ThorSteelLight: Color = ThorColors.ThorSteelLight,
    val ThorSteel: Color = ThorColors.ThorSteel
) {
    /** Green -> yellow -> orange -> red heat ramp (overridden per skin). */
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
