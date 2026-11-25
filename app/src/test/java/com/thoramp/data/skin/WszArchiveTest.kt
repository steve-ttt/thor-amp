package com.thoramp.data.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WszArchiveTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun destinationNamesAreFlatCaseInsensitiveAndWhitelisted() {
        assertEquals("main.bmp", WszArchive.destinationName("MAIN.BMP"))
        assertEquals("cbuttons.bmp", WszArchive.destinationName("nested/dir/CButtons.bmp"))
        assertEquals("pledit.txt", WszArchive.destinationName("PLEDIT.TXT"))
        assertEquals("main.png", WszArchive.destinationName("MAIN.PNG"))
        assertEquals("eqmain.png", WszArchive.destinationName("nested/EQMAIN.png"))
        assertNull(WszArchive.destinationName("evil.exe"))
        assertNull(WszArchive.destinationName("../escape.bmp"))
        assertNull(WszArchive.destinationName("../../x.bmp"))
    }

    @Test
    fun mainSpritePrefersBmpThenFallsBackToPng() {
        val dir = tmp.newFolder("skin")
        assertNull(WszSampler.mainSprite(dir))
        File(dir, "main.png").writeBytes(byteArrayOf(1, 2, 3))
        assertEquals("main.png", WszSampler.mainSprite(dir)?.name)
        File(dir, "main.bmp").writeBytes(byteArrayOf(4, 5, 6))
        assertEquals("main.bmp", WszSampler.mainSprite(dir)?.name)
    }

    @Test
    fun extractionIgnoresTraversalAndUnsupportedEntries() {
        val zip = tmp.newFile("skin.wsz")
        writeZip(zip) {
            put("MAIN.BMP", byteArrayOf(1, 2, 3))
            put("VISCOLOR.txt", byteArrayOf(4, 5))
            put("../../main.bmp", byteArrayOf(9)) // duplicate basename: first wins
            put("nested/../../escape.bmp", byteArrayOf(6))
            put("setup.exe", byteArrayOf(7))
            put("readme.doc", byteArrayOf(8))
        }
        val dest = tmp.newFolder("out")

        val written = WszArchive.extract(zip, dest)

        assertEquals(setOf("main.bmp", "viscolor.txt"), written)
        assertTrue(File(dest, "main.bmp").isFile)
        assertFalse(File(tmp.root, "escape.bmp").exists())
        assertFalse(File(dest, "setup.exe").exists())
        assertEquals(3, File(dest, "main.bmp").readBytes().size)
    }

    @Test
    fun archiveWithoutSupportedFilesIsRejected() {
        val zip = tmp.newFile("photo.wsz")
        writeZip(zip) {
            put("readme.doc", byteArrayOf(1))
            put("images/preview.png", byteArrayOf(2))
        }
        val dest = tmp.newFolder("out")
        assertThrows(WszImportException::class.java) {
            WszArchive.extract(zip, dest)
        }
    }

    @Test
    fun oversizedEntryIsRejected() {
        val zip = tmp.newFile("bomb.wsz")
        val oversized = ByteArray((WszArchive.MAX_ENTRY_BYTES + 1).toInt())
        writeZip(zip) {
            put("main.bmp", oversized)
        }
        assertThrows(WszImportException::class.java) {
            WszArchive.inspect(zip)
        }
    }

    @Test
    fun duplicateEntriesOnlyExtractOnce() {
        val zip = tmp.newFile("dupes.wsz")
        writeZip(zip) {
            put("main.bmp", byteArrayOf(1))
            put("MAIN.BMP", byteArrayOf(2))
            put("Main.bmp", byteArrayOf(3))
            put("titlebar.bmp", byteArrayOf(4))
        }
        val dest = tmp.newFolder("out")
        val written = WszArchive.extract(zip, dest)
        assertEquals(setOf("main.bmp", "titlebar.bmp"), written)
    }

    private fun writeZip(file: File, block: ZipBuilder.() -> Unit) {
        ZipOutputStream(FileOutputStream(file)).use { stream ->
            ZipBuilder(stream).block()
        }
    }

    private class ZipBuilder(private val stream: ZipOutputStream) {
        fun put(name: String, bytes: ByteArray) {
            stream.putNextEntry(ZipEntry(name))
            stream.write(bytes)
            stream.closeEntry()
        }
    }
}
