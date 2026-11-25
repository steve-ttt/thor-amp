package com.thoramp.data.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinSpritesTest {

    @Test
    fun glyphsAreCaseFoldedAndUseFiveBySixCells() {
        assertEquals(SkinSprites.glyph('a'), SkinSprites.glyph('A'))
        assertEquals(SpriteRect(0, 0, 5, 6), SkinSprites.glyph('a'))
        assertEquals(SpriteRect(0, 6, 5, 6), SkinSprites.glyph('0'))
        assertEquals(SpriteRect(55, 6, 5, 6), SkinSprites.glyph('.'))
        assertEquals(SpriteRect(150, 6, 5, 6), SkinSprites.glyph('#'))
    }

    @Test
    fun bitmapFontSupportsAsciiMarqueesButNotUnicode() {
        assertTrue(SkinSprites.canRenderWithBitmapFont("1. SONG (3:42) ***"))
        assertTrue(SkinSprites.canRenderWithBitmapFont("THOR-AMP 100% OFFLINE"))
        assertFalse(SkinSprites.canRenderWithBitmapFont("日本語のタイトル"))
        assertFalse(SkinSprites.canRenderWithBitmapFont("Sigur Rós – Hoppípolla")) // en dash unsupported
    }

    @Test
    fun digitsAreNineByThirteen() {
        assertEquals(SpriteRect(0, 0, 9, 13), SkinSprites.digit(0))
        assertEquals(SpriteRect(81, 0, 9, 13), SkinSprites.digit(9))
        assertEquals(SpriteRect(81, 0, 9, 13), SkinSprites.digit(99))
    }

    @Test
    fun thumbPositionFollowsActualSheetHeight() {
        assertEquals(408, SkinSprites.volumeThumb(419).y)
        assertEquals(422, SkinSprites.volumeThumb(433).y)
        assertEquals(408, SkinSprites.balanceThumb(419).y)
        assertEquals(422, SkinSprites.balanceThumb(433).y)
    }

    @Test
    fun observedCorpusSheetSizesContainEveryMainDeckRegion() {
        assertFits("titlebar 344x87", 344, 87,
            SkinSprites.TITLEBAR_ACTIVE,
            SkinSprites.TITLEBAR_ACTIVE_COMPACT,
            SkinSprites.TITLEBAR_INACTIVE,
            SkinSprites.OPTIONS_BUTTON, SkinSprites.OPTIONS_BUTTON_DEPRESSED,
            SkinSprites.MINIMIZE_BUTTON, SkinSprites.MINIMIZE_BUTTON_DEPRESSED,
            SkinSprites.SHADE_BUTTON, SkinSprites.SHADE_BUTTON_DEPRESSED,
            SkinSprites.CLOSE_BUTTON, SkinSprites.CLOSE_BUTTON_DEPRESSED,
            SkinSprites.SHADE_BUTTON_SELECTED, SkinSprites.SHADE_BUTTON_SELECTED_DEPRESSED,
            SkinSprites.SHADE_POSITION_BACKGROUND, SkinSprites.SHADE_POSITION_THUMB,
            SkinSprites.CLUTTER_BACKGROUND,
            SkinSprites.CLUTTER_O,
            SkinSprites.CLUTTER_A,
            SkinSprites.CLUTTER_I,
            SkinSprites.CLUTTER_D,
            SkinSprites.CLUTTER_V
        )
        assertFits("cbuttons 136x36", 136, 36,
            SkinSprites.PREV, SkinSprites.PLAY, SkinSprites.PAUSE,
            SkinSprites.STOP, SkinSprites.NEXT, SkinSprites.EJECT,
            SkinSprites.PREV_PRESSED, SkinSprites.PLAY_PRESSED, SkinSprites.PAUSE_PRESSED,
            SkinSprites.STOP_PRESSED, SkinSprites.NEXT_PRESSED, SkinSprites.EJECT_PRESSED
        )
        assertFits("shufrep 92x85", 92, 85,
            SkinSprites.REPEAT, SkinSprites.REPEAT_ON,
            SkinSprites.SHUFFLE, SkinSprites.SHUFFLE_ON,
            SkinSprites.EQ_BUTTON, SkinSprites.EQ_BUTTON_ON,
            SkinSprites.EQ_BUTTON_PRESSED, SkinSprites.EQ_BUTTON_ON_PRESSED,
            SkinSprites.PL_BUTTON, SkinSprites.PL_BUTTON_ON,
            SkinSprites.PL_BUTTON_PRESSED, SkinSprites.PL_BUTTON_ON_PRESSED,
            SkinSprites.SHUFFLE_PRESSED, SkinSprites.SHUFFLE_ON_PRESSED,
            SkinSprites.REPEAT_PRESSED, SkinSprites.REPEAT_ON_PRESSED
        )
        assertFits("posbar 307x10", 307, 10,
            SkinSprites.SEEK_BACKGROUND, SkinSprites.SEEK_THUMB
        )
        assertFits("playpaus 42x9", 42, 9,
            SkinSprites.INDICATOR_PLAYING,
            SkinSprites.INDICATOR_PAUSED,
            SkinSprites.INDICATOR_STOPPED
        )
        assertFits("monoster 58x24", 58, 24,
            SkinSprites.STEREO_ON, SkinSprites.STEREO_OFF,
            SkinSprites.MONO_ON, SkinSprites.MONO_OFF
        )
        assertFits("numbers 108x13", 108, 13, *Array(10) { SkinSprites.digit(it) })
        assertFits("text 155x18", 155, 18,
            SkinSprites.glyph('a')!!,
            SkinSprites.glyph('0')!!,
            SkinSprites.glyph('#')!!,
            SkinSprites.glyph('ä')!!
        )
    }

    @Test
    fun equalizerRegionsFitEqmainSheet() {
        assertFits("eqmain 275x315", 275, 315,
            SkinSprites.EQ_BACKGROUND, SkinSprites.EQ_TITLEBAR_ACTIVE,
            SkinSprites.EQ_TITLEBAR_INACTIVE, SkinSprites.EQ_CLOSE,
            SkinSprites.EQ_CLOSE_ACTIVE, SkinSprites.EQ_ON_OFF,
            SkinSprites.EQ_ON_SELECTED, SkinSprites.EQ_AUTO_OFF,
            SkinSprites.EQ_AUTO_SELECTED, SkinSprites.EQ_PRESETS,
            SkinSprites.EQ_PRESETS_SELECTED, SkinSprites.EQ_PRESETS_PRESSED, SkinSprites.EQ_GRAPH,
            SkinSprites.EQ_THUMB, SkinSprites.EQ_THUMB_SELECTED,
            SkinSprites.eqSliderFrame(0f),
            SkinSprites.eqSliderFrame(50f),
            SkinSprites.eqSliderFrame(100f)
        )
        assertEquals(SpriteRect(13, 164, 14, 63), SkinSprites.eqSliderFrame(0f))
        assertEquals(SpriteRect(208, 229, 14, 63), SkinSprites.eqSliderFrame(100f))
    }

    @Test
    fun playlistRegionsFitPleditSheet() {
        assertFits("pledit 280x186", 280, 186,
            SkinSprites.PLAYLIST_TOP_LEFT, SkinSprites.PLAYLIST_TITLE,
            SkinSprites.PLAYLIST_TOP_TILE, SkinSprites.PLAYLIST_TOP_RIGHT,
            SkinSprites.PLAYLIST_LEFT_TILE, SkinSprites.PLAYLIST_RIGHT_TILE,
            SkinSprites.PLAYLIST_BOTTOM_LEFT, SkinSprites.PLAYLIST_BOTTOM_RIGHT,
            SkinSprites.PLAYLIST_BOTTOM_TILE, SkinSprites.PLAYLIST_SCROLL_HANDLE,
            SkinSprites.PLAYLIST_CLOSE, SkinSprites.PLAYLIST_SHADE,
            SkinSprites.PLAYLIST_ADD_SELECTED, SkinSprites.PLAYLIST_REM_SELECTED,
            SkinSprites.PLAYLIST_SEL_SELECTED, SkinSprites.PLAYLIST_MISC_SELECTED,
            SkinSprites.PLAYLIST_LIST_SELECTED
        )
    }

    @Test
    fun volumeAndBalanceFramesStayInsideTallStrips() {
        val volume = SkinSprites.volumeFrame(1f)
        assertEquals(405, volume.y)
        assertTrue(volume.y + volume.height <= 419)
        val balance = SkinSprites.balanceFrame(-1f)
        assertTrue(balance.x + balance.width <= 47)
        assertTrue(balance.y + balance.height <= 419)
    }

    private fun assertFits(label: String, width: Int, height: Int, vararg rects: SpriteRect) {
        rects.forEach { rect ->
            assertTrue(
                "$label: $rect exceeds ${width}x$height",
                rect.x >= 0 && rect.y >= 0 &&
                    rect.x + rect.width <= width &&
                    rect.y + rect.height <= height
            )
        }
    }
}
