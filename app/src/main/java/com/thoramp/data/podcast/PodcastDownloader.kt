package com.thoramp.data.podcast

import android.content.Context
import com.thoramp.data.SourceType
import com.thoramp.data.Track
import com.thoramp.data.stream.UrlPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Downloads podcast episodes into app-private storage for offline playback. */
class PodcastDownloader(private val context: Context) {

    suspend fun download(url: String, onProgress: (Float) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val validated = UrlPolicy.requireHttps(url)
                val directory = File(context.filesDir, "podcasts").apply { mkdirs() }
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(validated.toByteArray())
                    .joinToString("") { "%02x".format(it) }
                    .take(20)
                val connection = (URL(validated).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Thor-Amp/1.2 (+local player)")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) throw IllegalStateException("Server returned HTTP $code")
                    UrlPolicy.requireHttps(connection.url.toString())
                    val contentType = connection.contentType?.substringBefore(';')?.trim().orEmpty()
                    val extension = extensionFor(validated, contentType)
                    val part = File(directory, "$hash.$extension.part")
                    val target = File(directory, "$hash.$extension")
                    val total = connection.contentLengthLong.takeIf { it > 0L }
                    if (total != null && total > MAX_BYTES) {
                        throw IllegalStateException("Episode is too large to download")
                    }
                    var written = 0L
                    var lastProgress = -1
                    connection.inputStream.use { input ->
                        part.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                written += count
                                if (written > MAX_BYTES) {
                                    throw IllegalStateException("Episode is too large to download")
                                }
                                output.write(buffer, 0, count)
                                if (total != null && total > 0) {
                                    val percent = ((written * 100) / total).toInt()
                                    if (percent != lastProgress) {
                                        lastProgress = percent
                                        onProgress(percent / 100f)
                                    }
                                }
                            }
                        }
                    }
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) {
                        throw IllegalStateException("Could not save the downloaded episode")
                    }
                    onProgress(1f)
                    target
                } finally {
                    connection.disconnect()
                }
            }
        }

    fun delete(path: String): Boolean {
        if (path.isBlank()) return false
        return runCatching { File(path).delete() }.getOrDefault(false)
    }

    private fun extensionFor(url: String, contentType: String): String {
        val fromPath = url.substringBefore('?').substringAfterLast('.', "").lowercase()
        if (fromPath in AUDIO_EXTENSIONS) return fromPath
        return when {
            contentType.contains("mpeg", true) -> "mp3"
            contentType.contains("mp4", true) || contentType.contains("m4a", true) -> "m4a"
            contentType.contains("aac", true) -> "aac"
            contentType.contains("ogg", true) -> "ogg"
            contentType.contains("opus", true) -> "opus"
            contentType.contains("flac", true) -> "flac"
            contentType.contains("wav", true) -> "wav"
            else -> "mp3"
        }
    }

    private companion object {
        const val MAX_BYTES = 300L * 1024L * 1024L
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "mp4", "aac", "ogg", "oga", "opus", "flac", "wav")
    }
}

/** Shared mapping from a parsed RSS episode to a playable queue track. */
fun ParsedEpisode.toPodcastTrack(
    feedUrl: String,
    feedTitle: String,
    feedArtwork: String
): Track = Track(
    uri = audioUrl,
    title = title,
    artist = feedTitle,
    album = feedTitle,
    durationMs = durationMs,
    mimeType = mimeType,
    folderName = "Podcast",
    isStream = false,
    artworkUrl = artworkUrl.ifBlank { feedArtwork },
    sourceType = SourceType.PODCAST,
    parentId = feedUrl,
    publishedAt = publishedAt
)
