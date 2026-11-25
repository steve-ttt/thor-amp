package com.thoramp.data.skin

import androidx.compose.ui.graphics.Color
import com.thoramp.ui.skin.SkinPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Colors sampled from a `.wsz` sprite sheet by [WszSampler] (Android-side decode).
 * Kept as plain Compose [Color]s so palette derivation stays JVM-testable.
 */
data class SampledColors(
    val chassisBase: Color,
    val titleAccent: Color?,
    val buttonFace: Color,
    val glyph: Color,
    val text: Color,
    val lcd: Color
)

/**
 * Builds a complete [SkinPalette] from a Winamp 2.x skin.
 *
 * Priority per token:
 *  1. explicit `pledit.txt` colors,
 *  2. `viscolor.txt` spectrum ramp,
 *  3. sampled sprite-sheet colors,
 *  4. Classic Slate defaults,
 *  5. contrast correction so LEDs/text/glyphs stay readable.
 */
object WszPalette {

    private const val LED_MIN_CONTRAST = 4.5f
    private const val TEXT_MIN_CONTRAST = 3.0f

    fun build(
        viscolorText: String?,
        pleditText: String?,
        sample: SampledColors?
    ): SkinPalette {
        val base = SkinPalette()
        val chassis = sample?.chassisBase ?: base.ChassisMid
        val accent = sample?.titleAccent ?: lighten(chassis, 0.35f)
        val buttonFace = sample?.buttonFace ?: base.ButtonFaceTop
        val glyph = sample?.glyph ?: base.ButtonGlyph
        val text = sample?.text ?: base.LedGreen
        val lcd = (sample?.lcd ?: base.LcdBlack).let {
            if (luminance(it) > 0.10f) darken(it, 0.85f) else it
        }

        val chassisTop = lighten(chassis, 0.18f)
        val chassisBottom = darken(chassis, 0.28f)
        val borderLight = lighten(chassis, 0.55f)
        val borderMid = lighten(chassis, 0.28f)
        val borderDark = darken(chassis, 0.62f)

        val led = ensureContrast(text, lcd, LED_MIN_CONTRAST)
        // The titlebar itself is always a dark chrome strip; the accent drives the
        // gold grip bars, not the text background.
        val titleBarBg = darken(chassis, 0.75f)
        val titleText = ensureContrast(
            if (luminance(titleBarBg) > 0.40f) Color(0xFF10141E) else Color(0xFFE9EDF7),
            titleBarBg,
            TEXT_MIN_CONTRAST
        )
        val labelLight = ensureContrast(mix(chassis, Color.White, 0.75f), chassis, TEXT_MIN_CONTRAST)
        val buttonGlyph = ensureContrast(glyph, buttonFace, TEXT_MIN_CONTRAST)

        val pledit = parsePledit(pleditText.orEmpty())
        val playlistBg = pledit.normalBg ?: lcd
        val playlistTrack = ensureContrast(
            pledit.normal ?: led,
            playlistBg,
            TEXT_MIN_CONTRAST
        )
        val playlistCurrent = ensureContrast(
            pledit.current ?: lighten(playlistTrack, 0.45f),
            playlistBg,
            TEXT_MIN_CONTRAST
        )

        val ramp = parseViscolor(viscolorText.orEmpty())
            ?.let { viscolorRamp(it) }
            ?: fallbackRamp(led)

        return base.copy(
            AppBackdrop = darken(chassis, 0.78f),

            ChassisTop = chassisTop,
            ChassisMid = chassis,
            ChassisBottom = chassisBottom,
            ChassisBorderLight = borderLight,
            ChassisBorderMid = borderMid,
            ChassisBorderDark = borderDark,

            GoldHighlight = lighten(accent, 0.42f),
            GoldMid = accent,
            GoldShadow = darken(accent, 0.45f),
            TitleText = titleText,
            TitleTextInactive = mix(titleText, titleBarBg, 0.5f),

            ButtonFaceTop = lighten(buttonFace, 0.10f),
            ButtonFaceBottom = darken(buttonFace, 0.12f),
            ButtonFacePressedTop = darken(buttonFace, 0.24f),
            ButtonFacePressedBottom = lighten(buttonFace, 0.04f),
            ButtonHighlight = lighten(buttonFace, 0.55f),
            ButtonShadow = darken(buttonFace, 0.55f),
            ButtonGlyph = buttonGlyph,
            ButtonGlyphHighlight = ensureContrast(lighten(buttonFace, 0.55f), buttonGlyph, TEXT_MIN_CONTRAST),

            LcdBlack = lcd,
            LcdBevelTopLeft = darken(chassis, 0.55f),
            LcdBevelBottomRight = lighten(chassis, 0.38f),

            LedGreen = led,
            LedGreenBright = lighten(led, 0.28f),
            LedGreenDim = darken(led, 0.72f),
            LedOff = mix(darken(led, 0.8f), lcd, 0.55f),
            LedRed = ensureContrast(ramp[4], lcd, LED_MIN_CONTRAST),
            LedAmber = ensureContrast(
                if (hueIsWarm(led)) lighten(led, 0.2f) else Color(0xFFFFB000),
                lcd,
                LED_MIN_CONTRAST
            ),
            LabelMuted = mix(labelLight, chassis, 0.45f),
            LabelLight = labelLight,

            HeatLow = ramp[0],
            HeatMidLow = ramp[1],
            HeatMid = ramp[2],
            HeatMidHigh = ramp[3],
            HeatHigh = ramp[4],
            PeakCap = lighten(mix(led, Color.White, 0.6f), 0.2f),
            ScopeGrid = mix(darken(led, 0.75f), lcd, 0.35f),

            PlaylistBg = playlistBg,
            PlaylistTrackGreen = playlistTrack,
            PlaylistCurrentWhite = playlistCurrent,
            PlaylistSelectedBg = pledit.selectedBg ?: darken(accent, 0.62f),
            PlaylistDivider = mix(playlistBg, borderDark, 0.65f),

            ThorGoldBright = lighten(accent, 0.55f),
            ThorGold = accent,
            ThorGoldDark = darken(accent, 0.5f),
            ThorSteelLight = lighten(chassis, 0.45f),
            ThorSteel = chassis
        )
    }

    // --- viscolor.txt -------------------------------------------------------

    /** Returns every parsable `r,g,b` line (Winamp's 24-entry spectrum palette). */
    fun parseViscolor(text: String): List<Color> {
        if (text.isBlank()) return emptyList()
        return text.lineSequence()
            .map { it.substringBefore(';').trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { parseRgbTriplet(it) }
            .toList()
    }

    fun viscolorRamp(colors: List<Color>): List<Color>? {
        val usable = colors.filter { luminance(it) > 0.02f }
        if (usable.size < 5) return null
        val last = usable.lastIndex
        return listOf(
            usable[0],
            usable[last / 4],
            usable[last / 2],
            usable[(last * 3) / 4],
            usable[last]
        )
    }

    // --- pledit.txt ---------------------------------------------------------

    data class PleditColors(
        val normal: Color? = null,
        val current: Color? = null,
        val normalBg: Color? = null,
        val selectedBg: Color? = null
    )

    fun parsePledit(text: String): PleditColors {
        if (text.isBlank()) return PleditColors()
        val values = mutableMapOf<String, Color>()
        text.lineSequence().forEach { raw ->
            val line = raw.substringBefore(';').trim()
            val eq = line.indexOf('=')
            if (eq <= 0) return@forEach
            val key = line.substring(0, eq).trim().lowercase()
            val color = parseColorValue(line.substring(eq + 1).trim())
            if (color != null) values[key] = color
        }
        return PleditColors(
            normal = values["normal"],
            current = values["current"],
            normalBg = values["normalbg"],
            selectedBg = values["selectedbg"]
        )
    }

    private fun parseColorValue(raw: String): Color? {
        val value = raw.trim().trim('"')
        if (value.isEmpty()) return null
        if (value.startsWith("#") && value.length >= 7) {
            return value.substring(1, 7).toLongOrNull(16)?.let { Color(0xFF000000 or it) }
        }
        if (value.startsWith("0x", ignoreCase = true) && value.length >= 8) {
            return value.substring(2, 8).toLongOrNull(16)?.let { Color(0xFF000000 or it) }
        }
        return parseRgbTriplet(value)
    }

    private fun parseRgbTriplet(value: String): Color? {
        val parts = value.split(',')
        if (parts.size < 3) return null
        val r = parts[0].trim().toIntOrNull()?.coerceIn(0, 255) ?: return null
        val g = parts[1].trim().toIntOrNull()?.coerceIn(0, 255) ?: return null
        val b = parts[2].trim().toIntOrNull()?.coerceIn(0, 255) ?: return null
        return Color(r, g, b)
    }

    // --- color math ---------------------------------------------------------

    fun luminance(c: Color): Float {
        fun channel(v: Float): Float =
            if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * channel(c.red) + 0.7152f * channel(c.green) + 0.0722f * channel(c.blue)
    }

    fun contrastRatio(a: Color, b: Color): Float {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    fun mix(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * k,
            green = a.green + (b.green - a.green) * k,
            blue = a.blue + (b.blue - a.blue) * k,
            alpha = 1f
        )
    }

    fun lighten(c: Color, amount: Float): Color = mix(c, Color.White, amount)

    fun darken(c: Color, amount: Float): Color = mix(c, Color.Black, amount)

    /** Moves [fg] toward white or black until it meets [minimum] against [bg]. */
    fun ensureContrast(fg: Color, bg: Color, minimum: Float): Color {
        if (contrastRatio(fg, bg) >= minimum) return fg
        val target = if (
            contrastRatio(Color.White, bg) >= contrastRatio(Color.Black, bg)
        ) Color.White else Color.Black
        if (contrastRatio(target, bg) < minimum) return target
        for (i in 1..20) {
            val candidate = mix(fg, target, i / 20f)
            if (contrastRatio(candidate, bg) >= minimum) return candidate
        }
        return target
    }

    private fun fallbackRamp(led: Color): List<Color> {
        val hot = Color(0xFFFF2020)
        return listOf(
            led,
            mix(led, Color(0xFFFFC400), 0.45f),
            mix(led, Color(0xFFFFA000), 0.6f),
            mix(led, hot, 0.55f),
            hot
        )
    }

    private fun hueIsWarm(c: Color): Boolean {
        val maxC = max(c.red, max(c.green, c.blue))
        val minC = min(c.red, min(c.green, c.blue))
        if (maxC - minC < 0.15f) return false
        return c.red >= c.green && c.green >= c.blue
    }
}
