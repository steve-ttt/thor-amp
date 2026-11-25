package com.thoramp.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Offline local audio scanner supporting:
 *  - Storage Access Framework (SAF) folder trees (Internal Storage, microSD, USB-OTG external HDD)
 *  - Individual file URIs (ACTION_OPEN_DOCUMENT / ACTION_VIEW)
 *  - Optional Android MediaStore local audio scan
 */
object LocalFileScanner {

    val SUPPORTED_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "ogg", "oga", "opus", "m4a", "aac", "alac", "mp4", "mka", "webm"
    )

    fun isSupportedAudioFile(name: String, mimeType: String? = null): Boolean {
        if (mimeType != null && mimeType.startsWith("audio/", ignoreCase = true)) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_EXTENSIONS
    }

    /**
     * Parses classic filename patterns like "01 - Artist - Song Title.flac" or "02. Song Title.mp3"
     * when embedded ID3/Vorbis tags are missing.
     */
    fun parseFileNameMetadata(fileName: String): Pair<String, String> {
        val base = fileName.substringBeforeLast('.').trim()
        // Strip leading track numbers like "01 - ", "01. ", "01 "
        val stripped = base.replace(Regex("^\\d{1,3}\\s*[-._]\\s*"), "").trim()
        val parts = stripped.split(" - ", limit = 2)
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            parts[0].trim() to parts[1].trim()
        } else {
            "" to stripped.ifBlank { base }
        }
    }

    /**
     * Resolves clean (artist, title) from raw MediaStore/tag fields + filename fallback,
     * avoiding duplicate prefixes when Android MediaStore fills TITLE with the raw filename stem.
     */
    fun resolveDisplayMetadata(rawArtist: String, rawTitle: String, fileName: String): Pair<String, String> {
        val cleanArtist = if (rawArtist.equals("<unknown>", ignoreCase = true)) "" else rawArtist.trim()
        val cleanTitle = rawTitle.trim()
        val stem = fileName.substringBeforeLast('.').trim()
        val (fallbackArtist, fallbackTitle) = parseFileNameMetadata(fileName)

        if (cleanArtist.isBlank() && (cleanTitle.isBlank() || cleanTitle.equals(stem, ignoreCase = true))) {
            return fallbackArtist to fallbackTitle
        }
        return cleanArtist.ifBlank { fallbackArtist } to cleanTitle.ifBlank { fallbackTitle }
    }

    suspend fun scanFolderTree(
        context: Context,
        treeUri: Uri,
        onProgress: ((Int) -> Unit)? = null
    ): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<Pair<String, String>>()
        val rootName = rootDocId.substringAfterLast('/').substringAfterLast(':')
        queue.add(rootDocId to rootName)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        while (queue.isNotEmpty()) {
            val (dirDocId, folderLabel) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
            val subDirs = mutableListOf<Pair<String, String>>()
            val audioFiles = mutableListOf<Triple<Uri, String, String>>()

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            subDirs.add(docId to name)
                        } else if (isSupportedAudioFile(name, mime)) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            audioFiles.add(Triple(fileUri, name, mime))
                        }
                    }
                }
            }

            subDirs.sortBy { it.second.lowercase() }
            audioFiles.sortBy { it.second.lowercase() }

            for (sub in subDirs) queue.add(sub)
            for ((fileUri, fileName, mime) in audioFiles) {
                tracks.add(extractTrackMetadata(context, fileUri, fileName, mime, folderLabel))
                onProgress?.invoke(tracks.size)
            }
        }
        tracks
    }

    suspend fun scanSingleFiles(context: Context, uris: List<Uri>): List<Track> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            val name = queryDisplayName(context, uri)
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            if (isSupportedAudioFile(name, mime) || mime.isEmpty()) {
                extractTrackMetadata(context, uri, name, mime, "")
            } else {
                null
            }
        }
    }

    suspend fun scanDeviceMediaStore(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.ALBUM} ASC, ${MediaStore.Audio.Media.TRACK} ASC, ${MediaStore.Audio.Media.DISPLAY_NAME} ASC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val fileName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val album = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val duration = if (durCol >= 0) cursor.getLong(durCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val folder = if (pathCol >= 0) cursor.getString(pathCol).orEmpty().trimEnd('/') else ""
                    val bitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0

                    val (resolvedArtist, resolvedTitle) = resolveDisplayMetadata(rawArtist, rawTitle, fileName)

                    tracks.add(
                        Track(
                            uri = contentUri.toString(),
                            title = resolvedTitle,
                            artist = resolvedArtist,
                            album = if (album == "<unknown>") "" else album,
                            fileName = fileName,
                            durationMs = duration,
                            bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else 0,
                            mimeType = mime,
                            folderName = folder
                        )
                    )
                }
            }
        }
        tracks
    }

    suspend fun isUriReadable(context: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = uriString.toUri()
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun extractTrackMetadata(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        folderName: String
    ): Track {
        val (fallbackArtist, fallbackTitle) = parseFileNameMetadata(fileName)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 44100
            } else 44100
            val detectedMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()

            Track(
                uri = uri.toString(),
                title = title.ifBlank { fallbackTitle },
                artist = artist.ifBlank { fallbackArtist },
                album = album,
                fileName = fileName,
                durationMs = durationMs,
                bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else 0,
                sampleRateHz = sampleRate,
                mimeType = mimeType.ifBlank { detectedMime },
                folderName = folderName
            )
        } catch (_: Exception) {
            Track(
                uri = uri.toString(),
                title = fallbackTitle,
                artist = fallbackArtist,
                fileName = fileName,
                mimeType = mimeType,
                folderName = folderName
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val value = c.getString(idx)
                        if (!value.isNullOrBlank()) return value
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Track"
    }
}
