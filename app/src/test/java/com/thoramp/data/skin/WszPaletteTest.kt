package com.thoramp.data.skin

import androidx.compose.ui.graphics.Color
import com.thoramp.ui.skin.SkinPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WszPaletteTest {

    @Test
    fun viscolorParsesTripletsCommentsAndCrLf() {
        val text = buildString {
            append("; spectrum palette\r\n")
            append("0,0,0\r\n")
            append("0,238,0\r\n")
            append("\r\n")
            append(" 255 , 176 , 0 ; amber\r\n")
            append("not,a,color\r\n")
            append("300,-4,12\r\n")
        }
        val colors = WszPalette.parseViscolor(text)
        assertEquals(4, colors.size)
        assertEquals(Color(0, 238, 0), colors[1])
        assertEquals(Color(255, 176, 0), colors[2])
        // Out-of-range channels are clamped, not rejected.
        assertEquals(Color(255, 0, 12), colors[3])
    }

    @Test
    fun pleditAcceptsHexAndTriplets() {
        val text = """
            [Text]
            Normal=#00FF00
            Current=#FFFFFF
            NormalBG=0,0,0
            SelectedBG=12,34,56
            Font=Arial
        """.trimIndent()
        val colors = WszPalette.parsePledit(text)
        assertEquals(Color(0x00, 0xFF, 0x00), colors.normal)
        assertEquals(Color.White, colors.current)
        assertEquals(Color.Black, colors.normalBg)
        assertEquals(Color(12, 34, 56), colors.selectedBg)
    }

    @Test
    fun buildWithoutMetadataFallsBackToClassicPalette() {
        val palette = WszPalette.build(viscolorText = null, pleditText = null, sample = null)
        assertNotNull(palette)
        assertTrue(WszPalette.contrastRatio(palette.LedGreen, palette.LcdBlack) >= 4.5f)
        assertTrue(WszPalette.contrastRatio(palette.TitleText, palette.ChassisMid) >= 3f)
    }

    @Test
    fun lowContrastLedIsCorrectedAgainstLcd() {
        val sample = SampledColors(
            chassisBase = Color(0xFF303030),
            titleAccent = Color(0xFF806010),
            buttonFace = Color(0xFFC0C0C0),
            glyph = Color(0xFF101010),
            text = Color(0xFF052005), // deliberately unreadable on black
            lcd = Color(0xFF000000)
        )
        val palette = WszPalette.build(
            viscolorText = null,
            pleditText = null,
            sample = sample
        )
        assertTrue(
            "LED contrast ${WszPalette.contrastRatio(palette.LedGreen, palette.LcdBlack)}",
            WszPalette.contrastRatio(palette.LedGreen, palette.LcdBlack) >= 4.5f
        )
        assertTrue(WszPalette.contrastRatio(palette.ButtonGlyph, palette.ButtonFaceTop) >= 3f)
    }

    @Test
    fun viscolorDrivesHeatRamp() {
        val lines = (0 until 24).joinToString("\n") { i ->
            val level = 60 + (i * 195 / 23)
            "$level,$level,0"
        }
        val palette = WszPalette.build(
            viscolorText = lines,
            pleditText = null,
            sample = null
        )
        // Ramp endpoints come from the file, not the Classic Slate defaults.
        assertTrue(palette.HeatLow != SkinPalette().HeatLow)
        assertEquals(Color(255, 255, 0), palette.HeatHigh)
    }

    @Test
    fun pleditOverridesPlaylistColors() {
        val palette = WszPalette.build(
            viscolorText = null,
            pleditText = "Normal=#33CC55\nCurrent=#EEEEEE\nNormalBG=#010203\nSelectedBG=#040506",
            sample = null
        )
        assertEquals(Color(0x33, 0xCC, 0x55), palette.PlaylistTrackGreen)
        assertEquals(Color(0xEE, 0xEE, 0xEE), palette.PlaylistCurrentWhite)
        assertEquals(Color(0x01, 0x02, 0x03), palette.PlaylistBg)
        assertEquals(Color(0x04, 0x05, 0x06), palette.PlaylistSelectedBg)
    }

    @Test
    fun heatColorInterpolatesWithinRamp() {
        val palette = WszPalette.build(null, null, null)
        assertEquals(palette.HeatLow, palette.heatColorForFraction(0f))
        assertEquals(palette.HeatHigh, palette.heatColorForFraction(1f))
        val mid = palette.heatColorForFraction(0.5f)
        assertTrue(WszPalette.luminance(mid) > 0f)
    }
}
