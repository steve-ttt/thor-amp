package com.thoramp.ui.skin

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

enum class SkinOrigin { BUILT_IN, IMPORTED_WSZ }

/**
 * One selectable skin. P1 only ships token palettes; [SkinOrigin.IMPORTED_WSZ] and the
 * sprite atlases are added in the `.wsz` import pass without changing this contract.
 */
data class ThorSkin(
    val id: String,
    val name: String,
    val author: String = "Thor-Amp",
    val description: String = "",
    val origin: SkinOrigin = SkinOrigin.BUILT_IN,
    val palette: SkinPalette = SkinPalette(),
    /** Scaled `main.bmp` thumbnail for imported skins. */
    val preview: ImageBitmap? = null,
    /** On-disk sprite folder for imported skins; null for built-ins. */
    val assetDir: String? = null
)

object BuiltInSkins {

    val ClassicSlate = ThorSkin(
        id = "classic-slate",
        name = "Classic Slate",
        description = "The original Thor-Amp chrome.",
        palette = SkinPalette()
    )

    val MjolnirGold = ThorSkin(
        id = "mjolnir-gold",
        name = "Mjölnir Gold",
        description = "Forged bronze chassis with amber LEDs.",
        palette = SkinPalette(
            AppBackdrop = Color(0xFF0B0905),
            ChassisTop = Color(0xFF4A3A1C),
            ChassisMid = Color(0xFF35290F),
            ChassisBottom = Color(0xFF231B08),
            ChassisBorderLight = Color(0xFF9C8448),
            ChassisBorderMid = Color(0xFF6B5522),
            ChassisBorderDark = Color(0xFF120D04),

            GoldHighlight = Color(0xFFFFE39B),
            GoldMid = Color(0xFFD9A83F),
            GoldShadow = Color(0xFF6B4E12),
            TitleText = Color(0xFFF6E9C8),
            TitleTextInactive = Color(0xFFA99A78),

            ButtonFaceTop = Color(0xFFE3D3AE),
            ButtonFaceBottom = Color(0xFFB09A6C),
            ButtonFacePressedTop = Color(0xFF9C8A62),
            ButtonFacePressedBottom = Color(0xFFCBB88C),
            ButtonHighlight = Color(0xFFFFF4D8),
            ButtonShadow = Color(0xFF4C4128),
            ButtonGlyph = Color(0xFF2A1F0C),
            ButtonGlyphHighlight = Color(0xFFFBF3DD),

            LcdBlack = Color(0xFF0A0700),
            LcdBevelTopLeft = Color(0xFF1A1203),
            LcdBevelBottomRight = Color(0xFF7A6530),

            LedGreen = Color(0xFFFFC24A),
            LedGreenBright = Color(0xFFFFD97A),
            LedGreenDim = Color(0xFF3A2A06),
            LedOff = Color(0xFF332B18),
            LedRed = Color(0xFFE85A28),
            LedAmber = Color(0xFFFFE08A),
            LabelMuted = Color(0xFFB5A47E),
            LabelLight = Color(0xFFE7D9B8),

            HeatLow = Color(0xFFE8B23A),
            HeatMidLow = Color(0xFFFFC94F),
            HeatMid = Color(0xFFFF9A2E),
            HeatMidHigh = Color(0xFFFF5E1E),
            HeatHigh = Color(0xFFE01818),
            PeakCap = Color(0xFFF3E3C0),
            ScopeGrid = Color(0xFF3A2C10),

            PlaylistBg = Color(0xFF0A0700),
            PlaylistTrackGreen = Color(0xFFFFC24A),
            PlaylistCurrentWhite = Color(0xFFFFFFFF),
            PlaylistSelectedBg = Color(0xFF3C2C00),
            PlaylistDivider = Color(0xFF241C0C),

            ThorGoldBright = Color(0xFFFFF3A8),
            ThorGold = Color(0xFFFFC24A),
            ThorGoldDark = Color(0xFF8C5E00),
            ThorSteelLight = Color(0xFFD6C7A8),
            ThorSteel = Color(0xFF8F8064)
        )
    )

    val AmberCrt = ThorSkin(
        id = "amber-crt",
        name = "Amber CRT",
        description = "Black terminal chassis, amber phosphor glow.",
        palette = SkinPalette(
            AppBackdrop = Color(0xFF080807),
            ChassisTop = Color(0xFF26241E),
            ChassisMid = Color(0xFF1A1915),
            ChassisBottom = Color(0xFF10100D),
            ChassisBorderLight = Color(0xFF4A463A),
            ChassisBorderMid = Color(0xFF312E26),
            ChassisBorderDark = Color(0xFF070706),

            GoldHighlight = Color(0xFFE8B85A),
            GoldMid = Color(0xFFB08130),
            GoldShadow = Color(0xFF4E360C),
            TitleText = Color(0xFFE8D9B0),
            TitleTextInactive = Color(0xFF8A7F63),

            ButtonFaceTop = Color(0xFF8A8678),
            ButtonFaceBottom = Color(0xFF555248),
            ButtonFacePressedTop = Color(0xFF3E3B33),
            ButtonFacePressedBottom = Color(0xFF6A6659),
            ButtonHighlight = Color(0xFFB8B3A2),
            ButtonShadow = Color(0xFF211F1A),
            ButtonGlyph = Color(0xFF191710),
            ButtonGlyphHighlight = Color(0xFFE8DFC4),

            LcdBlack = Color(0xFF050402),
            LcdBevelTopLeft = Color(0xFF100E08),
            LcdBevelBottomRight = Color(0xFF4E4530),

            LedGreen = Color(0xFFFFB000),
            LedGreenBright = Color(0xFFFFCC55),
            LedGreenDim = Color(0xFF3A2703),
            LedOff = Color(0xFF2A2318),
            LedRed = Color(0xFFFF4A1E),
            LedAmber = Color(0xFFFFD98A),
            LabelMuted = Color(0xFF9C8E6C),
            LabelLight = Color(0xFFD8C9A4),

            HeatLow = Color(0xFFFFB000),
            HeatMidLow = Color(0xFFFFC43A),
            HeatMid = Color(0xFFFF9A1E),
            HeatMidHigh = Color(0xFFFF6A14),
            HeatHigh = Color(0xFFE83A0A),
            PeakCap = Color(0xFFFFE6B0),
            ScopeGrid = Color(0xFF3A2A10),

            PlaylistBg = Color(0xFF050402),
            PlaylistTrackGreen = Color(0xFFFFB000),
            PlaylistCurrentWhite = Color(0xFFFFE6B0),
            PlaylistSelectedBg = Color(0xFF4A3200),
            PlaylistDivider = Color(0xFF1E180C),

            ThorGoldBright = Color(0xFFFFE6B0),
            ThorGold = Color(0xFFFFB000),
            ThorGoldDark = Color(0xFF8C5800),
            ThorSteelLight = Color(0xFFC9BFA6),
            ThorSteel = Color(0xFF827866)
        )
    )

    val IceBlue = ThorSkin(
        id = "ice-blue",
        name = "Ice Blue",
        description = "Frozen steel with cyan LEDs.",
        palette = SkinPalette(
            AppBackdrop = Color(0xFF050A12),
            ChassisTop = Color(0xFF243549),
            ChassisMid = Color(0xFF182433),
            ChassisBottom = Color(0xFF0E1622),
            ChassisBorderLight = Color(0xFF6B90B8),
            ChassisBorderMid = Color(0xFF3A5674),
            ChassisBorderDark = Color(0xFF060B12),

            GoldHighlight = Color(0xFFC8E8FF),
            GoldMid = Color(0xFF6FA9D8),
            GoldShadow = Color(0xFF22405E),
            TitleText = Color(0xFFE4F4FF),
            TitleTextInactive = Color(0xFF8FA8C0),

            ButtonFaceTop = Color(0xFFD5E8F7),
            ButtonFaceBottom = Color(0xFF8FB0CC),
            ButtonFacePressedTop = Color(0xFF7C9CB8),
            ButtonFacePressedBottom = Color(0xFFB2CEE4),
            ButtonHighlight = Color(0xFFFFFFFF),
            ButtonShadow = Color(0xFF2C4358),
            ButtonGlyph = Color(0xFF0D1A26),
            ButtonGlyphHighlight = Color(0xFFF2FBFF),

            LcdBlack = Color(0xFF000508),
            LcdBevelTopLeft = Color(0xFF081420),
            LcdBevelBottomRight = Color(0xFF3E6E92),

            LedGreen = Color(0xFF38E8FF),
            LedGreenBright = Color(0xFF8CF4FF),
            LedGreenDim = Color(0xFF06323C),
            LedOff = Color(0xFF16262E),
            LedRed = Color(0xFFFF5A5A),
            LedAmber = Color(0xFFFFC85A),
            LabelMuted = Color(0xFF8BA8C0),
            LabelLight = Color(0xFFD3E6F5),

            HeatLow = Color(0xFF00D9C0),
            HeatMidLow = Color(0xFF35E8E0),
            HeatMid = Color(0xFF7AD0FF),
            HeatMidHigh = Color(0xFF9AA8FF),
            HeatHigh = Color(0xFFD06BFF),
            PeakCap = Color(0xFFE8FBFF),
            ScopeGrid = Color(0xFF0E2B3C),

            PlaylistBg = Color(0xFF000508),
            PlaylistTrackGreen = Color(0xFF7CF0FF),
            PlaylistCurrentWhite = Color(0xFFFFFFFF),
            PlaylistSelectedBg = Color(0xFF123C5A),
            PlaylistDivider = Color(0xFF0B1B28),

            ThorGoldBright = Color(0xFFE8FBFF),
            ThorGold = Color(0xFF5FC8E8),
            ThorGoldDark = Color(0xFF1B5878),
            ThorSteelLight = Color(0xFFCBE6F5),
            ThorSteel = Color(0xFF7C9CB4)
        )
    )

    val all: List<ThorSkin> = listOf(ClassicSlate, MjolnirGold, AmberCrt, IceBlue)

    fun byId(id: String?): ThorSkin = all.firstOrNull { it.id == id } ?: ClassicSlate
}

val LocalThorSkin = staticCompositionLocalOf { BuiltInSkins.ClassicSlate }
