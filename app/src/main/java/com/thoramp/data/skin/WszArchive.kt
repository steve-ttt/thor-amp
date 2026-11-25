package com.thoramp.data.skin

import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** User-facing import failure; the message is shown in the status bar. */
class WszImportException(message: String) : IOException(message)

/**
 * Validates and extracts a Winamp 2.x `.wsz` archive.
 *
 * Only a whitelist of flat sprite/text filenames is ever written, so archive paths
 * cannot escape the destination directory. Entry count, per-entry size and total
 * uncompressed size are capped to defuse zip bombs. Android-independent so the
 * validation rules are covered by JVM unit tests.
 */
object WszArchive {

    const val MAX_ARCHIVE_BYTES = 10L * 1024 * 1024
    const val MAX_ENTRY_BYTES = 5L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 40L * 1024 * 1024
    const val MAX_ENTRIES = 64

    private val spriteBases = listOf(
        "main", "titlebar", "cbuttons", "shufrep", "posbar", "volume", "balance",
        "numbers", "nums_ex", "playpaus", "monoster", "eqmain", "eq_ex", "pledit",
        "text", "text2", "text3", "text4", "text5", "avs", "video", "gen", "genex",
        "mb", "mikro"
    )
    private val sidecars = listOf("viscolor.txt", "pledit.txt", "region.txt", "readme.txt")

    internal val allowedNames: Set<String> = buildSet {
        spriteBases.forEach { base ->
            add("$base.bmp")
            add("$base.png")
        }
        addAll(sidecars)
    }

    /**
     * Returns the safe destination filename for an archive entry, or null when the
     * entry is not a supported skin file. Directory components are dropped.
     */
    fun destinationName(entryName: String): String? {
        val base = entryName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
            .lowercase()
        if (base.isEmpty() || base == "." || base == "..") return null
        return base.takeIf { it in allowedNames }
    }

    /** Validates the archive and returns the entries that will be extracted. */
    fun inspect(zip: File): List<Pair<String, ZipEntry>> {
        val result = mutableListOf<Pair<String, ZipEntry>>()
        val seen = mutableSetOf<String>()
        var total = 0L
        ZipFile(zip).use { zf ->
            val entries = zf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = destinationName(entry.name) ?: continue
                if (!seen.add(name)) continue
                if (result.size >= MAX_ENTRIES) {
                    throw WszImportException("Archive has too many skin files (max $MAX_ENTRIES)")
                }
                if (entry.size > MAX_ENTRY_BYTES) {
                    throw WszImportException("Skin file too large: ${entry.name}")
                }
                if (entry.size > 0) {
                    total += entry.size
                    if (total > MAX_TOTAL_BYTES) {
                        throw WszImportException("Skin archive is too large")
                    }
                }
                result += name to entry
            }
        }
        return result
    }

    /**
     * Extracts supported entries into [dest]. Returns the set of written filenames.
     * Throws [WszImportException] on unsafe or oversized content.
     */
    fun extract(zip: File, dest: File): Set<String> {
        if (!dest.exists() && !dest.mkdirs()) {
            throw WszImportException("Could not create skin folder")
        }
        val entries = inspect(zip)
        if (entries.isEmpty()) {
            throw WszImportException("Not a Winamp skin (no supported files)")
        }
        val written = mutableSetOf<String>()
        var total = 0L
        ZipFile(zip).use { zf ->
            for ((name, entry) in entries) {
                if (name in written) continue
                val target = File(dest, name)
                var read = 0L
                zf.getInputStream(entry).use { input ->
                    target.outputStream().buffered().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            read += count
                            total += count
                            if (read > MAX_ENTRY_BYTES) {
                                throw WszImportException("Skin file too large: $name")
                            }
                            if (total > MAX_TOTAL_BYTES) {
                                throw WszImportException("Skin archive is too large")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                written += name
            }
        }
        return written
    }
}
