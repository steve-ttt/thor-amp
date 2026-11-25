package com.thoramp.data.skin

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** Pixel rectangle inside a skin sprite sheet. */
data class SpriteRect(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * Decoded sprite sheets for one imported `.wsz` skin.
 *
 * Loading is lazy per active skin (see [com.thoramp.ui.skin.rememberWszAtlases]) so
 * installed skins do not all hold bitmaps in memory.
 */
data class WszAtlases(
    val main: ImageBitmap?,
    val titlebar: ImageBitmap?,
    val cbuttons: ImageBitmap?,
    val shufrep: ImageBitmap?,
    val posbar: ImageBitmap?,
    val volume: ImageBitmap?,
    val balance: ImageBitmap?,
    val numbers: ImageBitmap?,
    val numsEx: ImageBitmap?,
    val playpaus: ImageBitmap?,
    val monoster: ImageBitmap?,
    val text: ImageBitmap?,
    val eqmain: ImageBitmap?,
    val eqEx: ImageBitmap?,
    val pledit: ImageBitmap?
) {
    val hasMainWindow: Boolean get() = main != null && cbuttons != null && titlebar != null

    companion object {
        fun load(dir: File): WszAtlases = WszAtlases(
            main = decode(dir, "main"),
            titlebar = decode(dir, "titlebar"),
            cbuttons = decode(dir, "cbuttons"),
            shufrep = decode(dir, "shufrep"),
            posbar = decode(dir, "posbar"),
            volume = decode(dir, "volume"),
            balance = decode(dir, "balance"),
            numbers = decode(dir, "numbers"),
            numsEx = decode(dir, "nums_ex"),
            playpaus = decode(dir, "playpaus"),
            monoster = decode(dir, "monoster"),
            text = decode(dir, "text"),
            eqmain = decode(dir, "eqmain"),
            eqEx = decode(dir, "eq_ex"),
            pledit = decode(dir, "pledit")
        )

        private fun decode(dir: File, base: String): ImageBitmap? {
            val file = listOf("$base.bmp", "$base.png")
                .map { File(dir, it) }
                .firstOrNull { it.isFile }
                ?: return null
            return runCatching {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }
}

/**
 * Named sprite regions from the classic Winamp 2.x skin spec
 * (verified against the Webamp sprite table and the test corpus).
 */
object SkinSprites {

    // titlebar.bmp (344x87): the 275-wide bar starts at x=27; buttons pack 0..27.
    val TITLEBAR_ACTIVE = SpriteRect(27, 0, 275, 14)
    val TITLEBAR_ACTIVE_COMPACT = SpriteRect(0, 0, 275, 14)
    val TITLEBAR_INACTIVE = SpriteRect(27, 15, 275, 14)
    val TITLEBAR_SHADE_ACTIVE = SpriteRect(27, 29, 275, 14)
    val TITLEBAR_SHADE_INACTIVE = SpriteRect(27, 42, 275, 14)

    val SHADE_BUTTON_SELECTED = SpriteRect(0, 27, 9, 9)
    val SHADE_BUTTON_SELECTED_DEPRESSED = SpriteRect(9, 27, 9, 9)
    val SHADE_POSITION_BACKGROUND = SpriteRect(0, 36, 17, 7)
    val SHADE_POSITION_THUMB = SpriteRect(20, 36, 3, 7)

    val OPTIONS_BUTTON = SpriteRect(0, 0, 9, 9)
    val OPTIONS_BUTTON_DEPRESSED = SpriteRect(0, 9, 9, 9)
    val MINIMIZE_BUTTON = SpriteRect(9, 0, 9, 9)
    val MINIMIZE_BUTTON_DEPRESSED = SpriteRect(9, 9, 9, 9)
    val SHADE_BUTTON = SpriteRect(0, 18, 9, 9)
    val SHADE_BUTTON_DEPRESSED = SpriteRect(9, 18, 9, 9)
    val CLOSE_BUTTON = SpriteRect(18, 0, 9, 9)
    val CLOSE_BUTTON_DEPRESSED = SpriteRect(18, 9, 9, 9)

    val CLUTTER_BACKGROUND = SpriteRect(304, 0, 8, 43)
    val CLUTTER_O = SpriteRect(304, 47, 8, 8)
    val CLUTTER_A = SpriteRect(312, 55, 8, 7)
    val CLUTTER_I = SpriteRect(320, 62, 8, 7)
    val CLUTTER_D = SpriteRect(328, 69, 8, 8)
    val CLUTTER_V = SpriteRect(336, 77, 8, 7)

    // cbuttons.bmp
    val PREV = SpriteRect(0, 0, 23, 18)
    val PLAY = SpriteRect(23, 0, 23, 18)
    val PAUSE = SpriteRect(46, 0, 23, 18)
    val STOP = SpriteRect(69, 0, 23, 18)
    val NEXT = SpriteRect(92, 0, 22, 18)
    val EJECT = SpriteRect(114, 0, 22, 16)

    val PREV_PRESSED = SpriteRect(0, 18, 23, 18)
    val PLAY_PRESSED = SpriteRect(23, 18, 23, 18)
    val PAUSE_PRESSED = SpriteRect(46, 18, 23, 18)
    val STOP_PRESSED = SpriteRect(69, 18, 23, 18)
    val NEXT_PRESSED = SpriteRect(92, 18, 22, 18)
    val EJECT_PRESSED = SpriteRect(114, 16, 22, 16)

    // shufrep.bmp
    val REPEAT = SpriteRect(0, 0, 28, 15)
    val REPEAT_ON = SpriteRect(0, 30, 28, 15)
    val SHUFFLE = SpriteRect(28, 0, 47, 15)
    val SHUFFLE_ON = SpriteRect(28, 30, 47, 15)
    val SHUFFLE_PRESSED = SpriteRect(28, 15, 47, 15)
    val SHUFFLE_ON_PRESSED = SpriteRect(28, 45, 47, 15)
    val REPEAT_PRESSED = SpriteRect(0, 15, 28, 15)
    val REPEAT_ON_PRESSED = SpriteRect(0, 45, 28, 15)
    val EQ_BUTTON = SpriteRect(0, 61, 23, 12)
    val EQ_BUTTON_ON = SpriteRect(0, 73, 23, 12)
    val EQ_BUTTON_PRESSED = SpriteRect(46, 61, 23, 12)
    val EQ_BUTTON_ON_PRESSED = SpriteRect(46, 73, 23, 12)
    val PL_BUTTON = SpriteRect(23, 61, 23, 12)
    val PL_BUTTON_ON = SpriteRect(23, 73, 23, 12)
    val PL_BUTTON_PRESSED = SpriteRect(69, 61, 23, 12)
    val PL_BUTTON_ON_PRESSED = SpriteRect(69, 73, 23, 12)

    // posbar.bmp
    val SEEK_BACKGROUND = SpriteRect(0, 0, 248, 10)
    val SEEK_THUMB = SpriteRect(248, 0, 29, 10)

    // playpaus.bmp
    val INDICATOR_PLAYING = SpriteRect(0, 0, 9, 9)
    val INDICATOR_PAUSED = SpriteRect(9, 0, 9, 9)
    val INDICATOR_STOPPED = SpriteRect(18, 0, 9, 9)

    // monoster.bmp
    val STEREO_ON = SpriteRect(0, 0, 29, 12)
    val STEREO_OFF = SpriteRect(0, 12, 29, 12)
    val MONO_ON = SpriteRect(29, 0, 27, 12)
    val MONO_OFF = SpriteRect(29, 12, 27, 12)

    // volume.bmp / balance.bmp strips (28 frames of 15 px)
    fun volumeFrame(value: Float): SpriteRect {
        val frame = kotlin.math.round(value.coerceIn(0f, 1f) * 28f).toInt().coerceIn(1, 28)
        return SpriteRect(0, (frame - 1) * 15, 68, 13)
    }

    /** Thumb sprites live at the bottom of the sheet; sheet heights vary (419–433). */
    fun volumeThumb(sheetHeight: Int, selected: Boolean = false) =
        SpriteRect(
            x = if (selected) 0 else 15,
            y = (sheetHeight - 11).coerceAtLeast(0),
            width = 14,
            height = 11
        )

    fun balanceFrame(value: Float): SpriteRect {
        val frame = kotlin.math.round(kotlin.math.abs(value).coerceIn(0f, 1f) * 27f).toInt().coerceIn(0, 27)
        return SpriteRect(9, frame * 15, 38, 13)
    }

    fun balanceThumb(sheetHeight: Int, selected: Boolean = false) =
        SpriteRect(
            x = if (selected) 0 else 15,
            y = (sheetHeight - 11).coerceAtLeast(0),
            width = 14,
            height = 11
        )

    // eqmain.bmp (275x315)
    val EQ_BACKGROUND = SpriteRect(0, 0, 275, 116)
    val EQ_TITLEBAR_ACTIVE = SpriteRect(0, 134, 275, 14)
    val EQ_TITLEBAR_INACTIVE = SpriteRect(0, 149, 275, 14)
    val EQ_CLOSE = SpriteRect(0, 116, 9, 9)
    val EQ_CLOSE_ACTIVE = SpriteRect(0, 125, 9, 9)

    val EQ_ON_OFF = SpriteRect(10, 119, 26, 12)
    val EQ_ON_DEPRESSED = SpriteRect(128, 119, 26, 12)
    val EQ_ON_SELECTED = SpriteRect(69, 119, 26, 12)
    val EQ_ON_SELECTED_DEPRESSED = SpriteRect(187, 119, 26, 12)
    val EQ_AUTO_OFF = SpriteRect(36, 119, 32, 12)
    val EQ_AUTO_DEPRESSED = SpriteRect(154, 119, 32, 12)
    val EQ_AUTO_SELECTED = SpriteRect(95, 119, 32, 12)
    val EQ_AUTO_SELECTED_DEPRESSED = SpriteRect(213, 119, 32, 12)
    val EQ_PRESETS = SpriteRect(224, 164, 44, 12)
    val EQ_PRESETS_PRESSED = SpriteRect(224, 176, 44, 12)
    val EQ_PRESETS_SELECTED = SpriteRect(224, 176, 44, 12)

    val EQ_GRAPH = SpriteRect(0, 294, 113, 19)
    val EQ_THUMB = SpriteRect(0, 164, 11, 11)
    val EQ_THUMB_SELECTED = SpriteRect(0, 176, 11, 11)

    /** 28 pre-rendered fader backgrounds, 14 columns × 2 rows inside eqmain.bmp. */
    fun eqSliderFrame(valuePercent: Float): SpriteRect {
        val sprite = kotlin.math.round(valuePercent.coerceIn(0f, 100f) / 100f * 27f).toInt()
        return SpriteRect(
            x = 13 + (sprite % 14) * 15,
            y = 164 + (sprite / 14) * 65,
            width = 14,
            height = 63
        )
    }

    /** Vertical fader travel in design units (thumb 11 px inside a 63 px slot). */
    const val EQ_FADER_TOP = 38f
    const val EQ_FADER_HEIGHT = 63f
    const val EQ_THUMB_TRAVEL = 51f

    // pledit.bmp (280x186) — resizable playlist chrome
    val PLAYLIST_TOP_LEFT = SpriteRect(0, 0, 25, 20)
    val PLAYLIST_TITLE = SpriteRect(26, 0, 100, 20)
    val PLAYLIST_TOP_TILE = SpriteRect(127, 0, 25, 20)
    val PLAYLIST_TOP_RIGHT = SpriteRect(153, 0, 25, 20)
    val PLAYLIST_LEFT_TILE = SpriteRect(0, 42, 12, 29)
    val PLAYLIST_RIGHT_TILE = SpriteRect(31, 42, 20, 29)
    val PLAYLIST_BOTTOM_LEFT = SpriteRect(0, 72, 125, 38)
    val PLAYLIST_BOTTOM_RIGHT = SpriteRect(126, 72, 150, 38)
    val PLAYLIST_BOTTOM_TILE = SpriteRect(179, 0, 25, 38)
    val PLAYLIST_SCROLL_HANDLE = SpriteRect(52, 53, 8, 18)
    val PLAYLIST_CLOSE = SpriteRect(52, 42, 9, 9)
    val PLAYLIST_ADD_SELECTED = SpriteRect(23, 111, 22, 18)
    val PLAYLIST_REM_SELECTED = SpriteRect(77, 111, 22, 18)
    val PLAYLIST_SEL_SELECTED = SpriteRect(127, 111, 22, 18)
    val PLAYLIST_MISC_SELECTED = SpriteRect(177, 111, 22, 18)
    val PLAYLIST_LIST_SELECTED = SpriteRect(227, 111, 22, 18)
    val PLAYLIST_SHADE = SpriteRect(62, 42, 9, 9)

    // text.bmp 5x6 bitmap font
    const val GLYPH_WIDTH = 5
    const val GLYPH_HEIGHT = 6

    fun digit(digit: Int): SpriteRect =
        SpriteRect(digit.coerceIn(0, 9) * 9, 0, 9, 13)

    /**
     * Winamp 2 text.bmp glyph map. Uppercase input is folded to lowercase; the sheet
     * only contains lowercase forms (as every classic skin does).
     */
    private val fontLookup: Map<Char, Pair<Int, Int>> = buildMap {
        "abcdefghijklmnopqrstuvwxyz".forEachIndexed { i, c -> put(c, 0 to i) }
        put('"', 0 to 26)
        put('@', 0 to 27)
        put(' ', 0 to 30)
        "0123456789".forEachIndexed { i, c -> put(c, 1 to i) }
        put('\u2026', 1 to 10)
        put('.', 1 to 11)
        put(':', 1 to 12)
        put('(', 1 to 13)
        put(')', 1 to 14)
        put('-', 1 to 15)
        put('\'', 1 to 16)
        put('!', 1 to 17)
        put('_', 1 to 18)
        put('+', 1 to 19)
        put('\\', 1 to 20)
        put('/', 1 to 21)
        put('[', 1 to 22)
        put(']', 1 to 23)
        put('^', 1 to 24)
        put('&', 1 to 25)
        put('%', 1 to 26)
        put(',', 1 to 27)
        put('=', 1 to 28)
        put('$', 1 to 29)
        put('#', 1 to 30)
        put('å', 2 to 0)
        put('ö', 2 to 1)
        put('ä', 2 to 2)
        put('?', 2 to 3)
        put('*', 2 to 4)
    }

    fun glyph(char: Char): SpriteRect? {
        val key = char.lowercaseChar()
        val position = fontLookup[key] ?: return null
        return SpriteRect(
            x = position.second * GLYPH_WIDTH,
            y = position.first * GLYPH_HEIGHT,
            width = GLYPH_WIDTH,
            height = GLYPH_HEIGHT
        )
    }

    fun canRenderWithBitmapFont(text: String): Boolean =
        text.all { glyph(it) != null }
}
