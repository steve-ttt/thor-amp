package com.thoramp.ui.skin

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Guards the built-in skin catalogue: unique ids, sane heat ramps, and readable
 * foreground/background pairs. Contrast uses the WCAG relative-luminance formula
 * so a future palette edit cannot ship unreadable chrome.
 */
class BuiltInSkinsTest {

    @Test
    fun skinIdsAndNamesAreUnique() {
        val ids = BuiltInSkins.all.map { it.id }
        val names = BuiltInSkins.all.map { it.name }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(names.size, names.toSet().size)
        assertTrue(ids.all { it.isNotBlank() })
    }

    @Test
    fun classicSlateIsTheDefaultFallback() {
        assertEquals("classic-slate", BuiltInSkins.ClassicSlate.id)
        assertEquals(BuiltInSkins.ClassicSlate, BuiltInSkins.byId(null))
        assertEquals(BuiltInSkins.ClassicSlate, BuiltInSkins.byId("does-not-exist"))
    }

    @Test
    fun heatRampEndpointsMatchDeclaredStops() {
        BuiltInSkins.all.forEach { skin ->
            assertEquals(skin.palette.HeatLow, skin.palette.heatColorForFraction(0f))
            assertEquals(skin.palette.HeatHigh, skin.palette.heatColorForFraction(1f))
            assertEquals(skin.palette.HeatLow, skin.palette.heatColorForFraction(-5f))
            assertEquals(skin.palette.HeatHigh, skin.palette.heatColorForFraction(5f))
        }
    }

    @Test
    fun ledAndTextStayReadableOnEverySkin() {
        BuiltInSkins.all.forEach { skin ->
            val p = skin.palette
            assertContrast("${skin.id} LED/LCD", p.LedGreen, p.LcdBlack, 4.5f)
            assertContrast("${skin.id} title/chassis", p.TitleText, p.ChassisMid, 3.0f)
            assertContrast("${skin.id} button glyph", p.ButtonGlyph, p.ButtonFaceTop, 3.0f)
        }
    }

    @Test
    fun everySkinDefinesChassisAndLcdColors() {
        BuiltInSkins.all.forEach { skin ->
            val p = skin.palette
            assertTrue(p.ChassisTop != p.ChassisBottom)
            assertTrue(p.LcdBlack != p.LedGreen)
            assertTrue(p.PlaylistBg != p.PlaylistTrackGreen)
        }
    }

    private fun assertContrast(label: String, fg: Color, bg: Color, minimum: Float) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "$label contrast ${"%.2f".format(ratio)}:1 is below ${minimum}:1",
            ratio >= minimum
        )
    }

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    private fun relativeLuminance(color: Color): Float {
        fun channel(c: Float): Float =
            if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }
}
