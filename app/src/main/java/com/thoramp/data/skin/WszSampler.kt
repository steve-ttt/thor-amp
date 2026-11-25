package com.thoramp.data.skin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Samples a Winamp 2.x sprite atlas to derive a usable color palette.
 *
 * This is intentionally heuristic: skins are pixel art with no color metadata, so we
 * take robust statistics (dominant/quantized colors, luminance percentiles) instead of
 * hardcoded coordinates. It runs on the IO dispatcher during import/startup.
 */
object WszSampler {

    /** First existing main-window sprite, BMP or PNG. */
    fun mainSprite(dir: File): File? =
        listOf("main.bmp", "main.png").map { File(dir, it) }.firstOrNull { it.isFile }

    fun sample(dir: File): SampledColors? {
        val main = mainSprite(dir)?.let { decode(it) } ?: return null
        return try {
            val mainPixels = main.pixels()
            val chassis = chassisBase(mainPixels)
            val accent = titleAccent(main)
            val lcd = lcdColor(mainPixels, chassis)

            val buttons = decodeSprite(dir, "cbuttons")
            val buttonFace: Color
            val glyph: Color
            if (buttons != null) {
                try {
                    val pixels = buttons.pixels()
                    val face = dominant(pixels, minLuminance = 0.06f)
                        ?: WszPalette.lighten(chassis, 0.35f)
                    buttonFace = face
                    glyph = farthestFrom(pixels, face, minFraction = 0.01f)
                        ?: WszPalette.darken(face, 0.8f)
                } finally {
                    buttons.recycle()
                }
            } else {
                buttonFace = WszPalette.lighten(chassis, 0.35f)
                glyph = WszPalette.darken(chassis, 0.75f)
            }

            val text = textColor(dir) ?: WszPalette.lighten(chassis, 0.55f)

            SampledColors(
                chassisBase = chassis,
                titleAccent = accent,
                buttonFace = buttonFace,
                glyph = glyph,
                text = WszPalette.ensureContrast(text, lcd, 4.5f),
                lcd = lcd
            )
        } finally {
            main.recycle()
        }
    }

    private fun decodeSprite(dir: File, base: String): Bitmap? {
        val file = listOf("$base.bmp", "$base.png")
            .map { File(dir, it) }
            .firstOrNull { it.isFile }
            ?: return null
        return decode(file)
    }

    private fun decode(file: File): Bitmap? {
        if (!file.isFile) return null
        return try {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun Bitmap.pixels(): List<Int> {
        val w = width
        val h = height
        val all = IntArray(w * h)
        getPixels(all, 0, w, 0, 0, w, h)
        // Subsample large sheets; every skin asset is small, but eq/pledit can grow.
        val step = max(1, min(w, h) / 140)
        if (step == 1) return all.toList()
        val out = ArrayList<Int>(all.size / (step * step) + 1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                out.add(all[y * w + x])
                x += step
            }
            y += step
        }
        return out
    }

    private fun argb(pixel: Int): Color = Color(pixel)

    private fun isOpaque(pixel: Int): Boolean = (pixel ushr 24) >= 0x80

    private fun chassisBase(pixels: List<Int>): Color {
        val opaque = pixels.filter { isOpaque(it) }
        val chrome = opaque.filter { WszPalette.luminance(argb(it)) > 0.05f }
        val set = chrome.ifEmpty { opaque }.ifEmpty { pixels }
        if (set.isEmpty()) return Color(0xFF202436)
        val sorted = set.sortedBy { WszPalette.luminance(argb(it)) }
        return argb(sorted[(sorted.size - 1) * 55 / 100])
    }

    private fun titleAccent(bitmap: Bitmap): Color? {
        val stripTop = (bitmap.height * 0.14f).toInt().coerceAtLeast(1)
        // Only look at the titlebar band; read it back from the bitmap for accuracy.
        val w = bitmap.width
        val h = min(stripTop, bitmap.height)
        val band = IntArray(w * h)
        bitmap.getPixels(band, 0, w, 0, 0, w, h)
        val vivid = band.filter { pixel ->
            if (!isOpaque(pixel)) return@filter false
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(pixel, hsv)
            hsv[1] >= 0.22f && hsv[2] >= 0.30f
        }
        if (vivid.isEmpty()) return null
        return dominant(vivid, minLuminance = 0.10f)
    }

    private fun lcdColor(pixels: List<Int>, chassis: Color): Color {
        // Most common bucket overall; Winamp display wells dominate the main sheet.
        val common = dominant(pixels.filter { isOpaque(it) }, minLuminance = 0f)
        return common?.takeIf { WszPalette.luminance(it) < 0.12f }
            ?: WszPalette.darken(chassis, 0.90f)
    }

    private fun textColor(dir: File): Color? {
        val candidates = listOf("text", "text2", "numbers", "nums_ex")
        for (base in candidates) {
            val bmp = decodeSprite(dir, base) ?: continue
            try {
                val pixels = bmp.pixels().filter {
                    isOpaque(it) && WszPalette.luminance(argb(it)) > 0.06f
                }
                val dominantColor = dominant(pixels, minLuminance = 0.06f)
                if (dominantColor != null) return dominantColor
            } finally {
                bmp.recycle()
            }
        }
        return null
    }

    private fun dominant(pixels: List<Int>, minLuminance: Float): Color? {
        val histogram = HashMap<Int, LongArray>()
        var count = 0L
        pixels.forEach { pixel ->
            if (!isOpaque(pixel)) return@forEach
            if (minLuminance > 0f && WszPalette.luminance(argb(pixel)) < minLuminance) return@forEach
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val bucket = histogram.getOrPut(key) { LongArray(4) }
            bucket[0]++
            bucket[1] += r.toLong()
            bucket[2] += g.toLong()
            bucket[3] += b.toLong()
            count++
        }
        if (count == 0L) return null
        val best = histogram.values.maxByOrNull { it[0] } ?: return null
        return Color(
            (best[1] / best[0]).toInt(),
            (best[2] / best[0]).toInt(),
            (best[3] / best[0]).toInt()
        )
    }

    private fun farthestFrom(pixels: List<Int>, reference: Color, minFraction: Float): Color? {
        val histogram = HashMap<Int, LongArray>()
        var count = 0L
        pixels.forEach { pixel ->
            if (!isOpaque(pixel)) return@forEach
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val bucket = histogram.getOrPut(key) { LongArray(4) }
            bucket[0]++
            bucket[1] += r.toLong()
            bucket[2] += g.toLong()
            bucket[3] += b.toLong()
            count++
        }
        if (count == 0L) return null
        val minCount = max(1L, (count * minFraction).toLong())
        val referenceLuminance = WszPalette.luminance(reference)
        return histogram.values
            .filter { it[0] >= minCount }
            .map {
                Color(
                    (it[1] / it[0]).toInt(),
                    (it[2] / it[0]).toInt(),
                    (it[3] / it[0]).toInt()
                )
            }
            .maxByOrNull { abs(WszPalette.luminance(it) - referenceLuminance) }
    }
}
