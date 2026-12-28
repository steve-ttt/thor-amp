package com.thoramp.data.stream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads the first ICY/Shoutcast metadata block on a separate connection.
 *
 * ICY metadata is interleaved into the audio stream every `icy-metaint` bytes. We
 * only consume the first block (usually a fraction of a second of audio), parse
 * `StreamTitle='...'`, then close the connection. This keeps playback untouched and
 * costs very little bandwidth.
 */
object IcyMetadataReader {

    suspend fun fetchTitle(url: String): String? = withContext(Dispatchers.IO) {
        val validated = try {
            UrlPolicy.requireHttps(url)
        } catch (_: StreamResolveException) {
            return@withContext null
        }
        val connection = try {
            (URL(validated).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Icy-MetaData", "1")
                setRequestProperty("User-Agent", "Thor-Amp/1.2 (+local player)")
            }
        } catch (_: Exception) {
            return@withContext null
        }

        try {
            if (connection.responseCode !in 200..299) return@withContext null
            UrlPolicy.requireHttps(connection.url.toString())
            val metaInterval = connection.getHeaderField("icy-metaint")?.toIntOrNull()
                ?: return@withContext null
            if (metaInterval !in 1..1_048_576) return@withContext null

            connection.inputStream.use { input ->
                if (!skipFully(input, metaInterval.toLong())) return@withContext null
                val lengthByte = input.read()
                if (lengthByte < 0) return@withContext null
                val metadataLength = lengthByte * 16
                if (metadataLength == 0) return@withContext null
                val buffer = ByteArray(metadataLength)
                if (!readFully(input, buffer)) return@withContext null
                parseStreamTitle(String(buffer, Charsets.ISO_8859_1))
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun parseStreamTitle(metadata: String): String? {
        val key = "StreamTitle='"
        val start = metadata.indexOf(key)
        if (start < 0) return null
        val valueStart = start + key.length
        val end = metadata.indexOf("';", valueStart)
        if (end <= valueStart) return null
        return metadata.substring(valueStart, end).trim().ifBlank { null }
    }

    private fun skipFully(input: InputStream, count: Long): Boolean {
        var remaining = count
        val buffer = ByteArray(8 * 1024)
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) return false
            remaining -= read
        }
        return true
    }

    private fun readFully(input: InputStream, target: ByteArray): Boolean {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read < 0) return false
            offset += read
        }
        return true
    }
}
