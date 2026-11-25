package com.thoramp.data.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import com.thoramp.ui.skin.SkinOrigin
import com.thoramp.ui.skin.SkinPalette
import com.thoramp.ui.skin.ThorSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Installs, loads and removes imported Winamp 2.x `.wsz` skins.
 *
 * On-disk layout (all inside the app's private files dir, no permissions needed):
 *
 * ```
 * filesDir/skins/wsz-<hash12>/
 *   main.bmp, cbuttons.bmp, ...   # whitelisted sprites, ready for the P3 renderer
 *   preview.png                   # scaled main.bmp for the picker
 *   thor-skin.json                # id, name, author, schema version, import date
 * ```
 *
 * The palette is re-derived from the stored sprites on load, so algorithm improvements
 * apply to already-imported skins without a separate color cache to keep in sync.
 */
class SkinRepository(private val context: Context) {

    private val rootDir: File
        get() = File(context.filesDir, "skins")

    suspend fun loadInstalled(): List<ThorSkin> = withContext(Dispatchers.IO) {
        rootDir.mkdirs()
        rootDir.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isDirectory && !it.name.endsWith(".tmp") }
            .mapNotNull { dir -> loadSkin(dir) }
            .sortedBy { it.name.lowercase() }
            .toList()
    }

    suspend fun install(uri: Uri): Result<ThorSkin> = withContext(Dispatchers.IO) {
        runCatching { installBlocking(uri) }
    }

    suspend fun delete(skinId: String): Boolean = withContext(Dispatchers.IO) {
        if (!SKIN_ID_REGEX.matches(skinId)) return@withContext false
        val dir = File(rootDir, skinId)
        dir.exists() && dir.deleteRecursively()
    }

    // --- install ------------------------------------------------------------

    private fun installBlocking(uri: Uri): ThorSkin {
        rootDir.mkdirs()
        val archiveName = queryDisplayName(uri)
        val tempZip = File(context.cacheDir, "skin-${UUID.randomUUID()}.zip")
        var tempDir: File? = null
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = copyArchive(uri, tempZip, digest)
            if (bytes == 0L) throw WszImportException("Skin file is empty")

            val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(12)
            val id = "wsz-$hash"
            val temp = File(rootDir, "$id.tmp")
            tempDir = temp
            temp.deleteRecursively()
            if (!temp.mkdirs()) throw WszImportException("Could not create skin folder")

            WszArchive.extract(tempZip, temp)
            val mainSprite = WszSampler.mainSprite(temp)
                ?: throw WszImportException("Not a Winamp 2.x skin (main sprite missing)")

            val sample = WszSampler.sample(temp)
                ?: throw WszImportException("Could not decode the main window sprite")

            val palette = WszPalette.build(
                viscolorText = readSidecar(temp, "viscolor.txt"),
                pleditText = readSidecar(temp, "pledit.txt"),
                sample = sample
            )

            val preview = buildPreview(
                source = mainSprite,
                target = File(temp, "preview.png")
            )

            val displayName = archiveName
                .substringBeforeLast('.')
                .ifBlank { "Imported Skin" }

            val metadata = JSONObject().apply {
                put("schema", 1)
                put("id", id)
                put("name", displayName)
                put("author", "")
                put("archiveName", archiveName)
                put("importedAt", System.currentTimeMillis())
            }
            File(temp, "thor-skin.json").writeText(metadata.toString(2))

            val finalDir = File(rootDir, id)
            if (finalDir.exists()) finalDir.deleteRecursively()
            if (!temp.renameTo(finalDir)) {
                throw WszImportException("Could not save skin")
            }
            tempDir = null

            return ThorSkin(
                id = id,
                name = displayName,
                author = "Imported",
                description = "Winamp 2.x skin",
                origin = SkinOrigin.IMPORTED_WSZ,
                palette = palette,
                preview = preview,
                assetDir = finalDir.absolutePath
            )
        } finally {
            tempZip.delete()
            tempDir?.deleteRecursively()
        }
    }

    private fun copyArchive(uri: Uri, target: File, digest: MessageDigest): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw WszImportException("Could not open the selected file")
        var total = 0L
        input.use { source ->
            target.outputStream().buffered().use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > WszArchive.MAX_ARCHIVE_BYTES) {
                        throw WszImportException("Skin archive exceeds 10 MB")
                    }
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
        }
        return total
    }

    private fun readSidecar(dir: File, name: String): String? =
        File(dir, name).takeIf { it.isFile }?.readText()

    // --- load ---------------------------------------------------------------

    private fun loadSkin(dir: File): ThorSkin? {
        val metadataFile = File(dir, "thor-skin.json")
        if (!metadataFile.isFile || WszSampler.mainSprite(dir) == null) return null
        val metadata = runCatching { JSONObject(metadataFile.readText()) }.getOrNull() ?: return null
        val id = metadata.optString("id", dir.name)
        val name = metadata.optString("name", "Imported Skin")
        val author = metadata.optString("author", "").ifBlank { "Imported" }

        val sample = WszSampler.sample(dir)
        val palette = if (sample != null) {
            WszPalette.build(
                viscolorText = readSidecar(dir, "viscolor.txt"),
                pleditText = readSidecar(dir, "pledit.txt"),
                sample = sample
            )
        } else {
            SkinPalette()
        }

        return ThorSkin(
            id = id,
            name = name,
            author = author,
            description = "Winamp 2.x skin",
            origin = SkinOrigin.IMPORTED_WSZ,
            palette = palette,
            preview = decodePreview(File(dir, "preview.png")),
            assetDir = dir.absolutePath
        )
    }

    private fun decodePreview(file: File): ImageBitmap? {
        if (!file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
    }

    private fun buildPreview(source: File, target: File): ImageBitmap? {
        val original = runCatching { BitmapFactory.decodeFile(source.absolutePath) }.getOrNull()
            ?: return null
        val maxWidth = 520
        val scaled = if (original.width > maxWidth) {
            val height = (original.height * (maxWidth.toFloat() / original.width)).toInt()
                .coerceAtLeast(1)
            original.scale(maxWidth, height)
        } else {
            original
        }
        runCatching {
            target.outputStream().buffered().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        if (scaled !== original) original.recycle()
        return scaled.asImageBitmap()
    }

    // --- helpers ------------------------------------------------------------

    private fun queryDisplayName(uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
        }.getOrNull()
        val raw = fromProvider?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Imported Skin"
        return raw.trim()
    }

    private companion object {
        val SKIN_ID_REGEX = Regex("^wsz-[0-9a-f]{12}$")
    }
}
