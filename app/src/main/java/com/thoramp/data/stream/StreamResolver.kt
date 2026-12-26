package com.thoramp.data.stream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class StreamResolveException(message: String) : Exception(message)

data class ResolvedStream(
    val url: String,
    val title: String,
    val mimeType: String,
    val isHls: Boolean,
    val isLive: Boolean = true
)

data class FetchedText(
    val body: String,
    val contentType: String?,
    val finalUrl: String,
    val etag: String = "",
    val lastModified: String = "",
    val notModified: Boolean = false
)

fun interface TextFetcher {
    suspend fun fetch(url: String): FetchedText
}

/** HTTPS-only URL validation shared by the resolver and the UI. */
object UrlPolicy {
    private const val MAX_URL_LENGTH = 2048

    fun requireHttps(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw StreamResolveException("Enter a stream URL")
        if (trimmed.length > MAX_URL_LENGTH) throw StreamResolveException("URL is too long")
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            throw StreamResolveException("That doesn't look like a valid URL")
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            throw StreamResolveException("Only HTTPS streams are supported")
        }
        if (uri.host.isNullOrBlank()) throw StreamResolveException("URL has no host")
        if (uri.userInfo != null) throw StreamResolveException("URLs with credentials are not supported")
        return uri.toString()
    }
}

/**
 * Resolves a radio/stream URL into a playable entry.
 *
 * Supports PLS, M3U, HLS (m3u8) and direct audio URLs. Every resolved entry must
 * remain HTTPS; HTTP entries are rejected with a clear message.
 */
class StreamResolver(
    private val fetcher: TextFetcher = HttpTextFetcher()
) {
    suspend fun resolve(rawUrl: String): ResolvedStream {
        val url = UrlPolicy.requireHttps(rawUrl)
        val lowerPath = url.substringBefore('?').substringBefore('#').lowercase()

        // HLS playlists are handed to ExoPlayer as-is.
        if (lowerPath.endsWith(".m3u8")) {
            return ResolvedStream(url, titleFrom(url), HLS_MIME, isHls = true)
        }

        val fetched = fetcher.fetch(url)
        val body = fetched.body.trim()
        val contentType = fetched.contentType?.lowercase().orEmpty()
        val effectiveUrl = UrlPolicy.requireHttps(fetched.finalUrl.ifBlank { url })

        if (fetched.finalUrl.substringBefore('?').lowercase().endsWith(".m3u8")) {
            return ResolvedStream(effectiveUrl, titleFrom(effectiveUrl), HLS_MIME, isHls = true)
        }

        return when {
            isPls(lowerPath, contentType, body) -> parsePls(body, effectiveUrl)
            isM3u(lowerPath, contentType, body) -> parseM3u(body, effectiveUrl)
            isHlsBody(body) -> ResolvedStream(effectiveUrl, titleFrom(effectiveUrl), HLS_MIME, isHls = true)
            contentType.startsWith("audio/") -> direct(effectiveUrl, contentType)
            directMime(lowerPath) != null -> direct(effectiveUrl, directMime(lowerPath)!!)
            body.startsWith("http://", true) || body.startsWith("https://", true) -> {
                val first = body.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("http") }
                    ?: throw StreamResolveException("No stream URL found")
                direct(UrlPolicy.requireHttps(first), directMime(first.substringBefore('?')) ?: "")
            }
            else -> throw StreamResolveException("Unsupported stream format")
        }
    }

    private fun isPls(path: String, contentType: String, body: String): Boolean =
        path.endsWith(".pls") || contentType.contains("scpls") || body.startsWith("[playlist]", true)

    private fun isM3u(path: String, contentType: String, body: String): Boolean =
        path.endsWith(".m3u") ||
            contentType.contains("mpegurl") ||
            (body.startsWith("#EXTM3U", true) && !isHlsBody(body))

    private fun isHlsBody(body: String): Boolean =
        body.startsWith("#EXTM3U", true) && body.contains("#EXT-X-")

    private fun parsePls(body: String, baseUrl: String): ResolvedStream {
        val entries = mutableMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        body.lineSequence().forEach { raw ->
            val line = raw.trim()
            val eq = line.indexOf('=')
            if (eq <= 0) return@forEach
            val key = line.substring(0, eq).trim().lowercase()
            val value = line.substring(eq + 1).trim()
            val index = key.dropWhile { !it.isDigit() }.toIntOrNull() ?: return@forEach
            when {
                key.startsWith("file") -> entries[index] = value
                key.startsWith("title") -> titles[index] = value
            }
        }
        val candidates = entries.toSortedMap().mapValues { (_, value) ->
            resolveEntry(value, baseUrl)
        }
        val (index, streamUrl) = candidates.entries
            .firstOrNull { it.value != null }
            ?.let { it.key to it.value!! }
            ?: throw StreamResolveException("Stream playlist contains no HTTPS audio URL")
        val title = titles[index]?.takeIf { it.isNotBlank() } ?: titleFrom(streamUrl)
        return direct(streamUrl, directMime(streamUrl.substringBefore('?')) ?: "", title)
    }

    private fun parseM3u(body: String, baseUrl: String): ResolvedStream {
        if (isHlsBody(body)) {
            return ResolvedStream(baseUrl, titleFrom(baseUrl), HLS_MIME, isHls = true)
        }
        var pendingTitle: String? = null
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", true)) {
                pendingTitle = line.substringAfter(',', "").trim().ifBlank { null }
                continue
            }
            if (line.startsWith("#")) continue
            val resolved = resolveEntry(line, baseUrl)
                ?: throw StreamResolveException("Only HTTPS entries are supported")
            return direct(
                resolved,
                directMime(resolved.substringBefore('?')) ?: "",
                pendingTitle ?: titleFrom(resolved)
            )
        }
        throw StreamResolveException("Playlist contains no stream URL")
    }

    private fun resolveEntry(entry: String, baseUrl: String): String? {
        if (entry.isBlank()) return null
        val absolute = try {
            URI(baseUrl).resolve(entry).toString()
        } catch (_: Exception) {
            return null
        }
        return if (absolute.startsWith("https://", ignoreCase = true)) absolute else null
    }

    private fun direct(url: String, mimeType: String, title: String = titleFrom(url)): ResolvedStream =
        ResolvedStream(url, title, mimeType, isHls = false, isLive = true)

    private fun titleFrom(url: String): String {
        val host = runCatching { URI(url).host }.getOrNull()
        return host?.removePrefix("www.")?.ifBlank { null } ?: "Radio stream"
    }

    private fun directMime(path: String): String? = when (path.substringAfterLast('.', "").lowercase()) {
        "mp3" -> "audio/mpeg"
        "aac" -> "audio/aac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "m4a", "mp4" -> "audio/mp4"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "webm" -> "audio/webm"
        "mka" -> "audio/x-matroska"
        else -> null
    }

    companion object {
        const val HLS_MIME = "application/x-mpegURL"
    }
}

/** Small HTTPS-only text fetcher used for PLS/M3U/RSS (1 MB cap, no cookies). */
class HttpTextFetcher : TextFetcher {
    override suspend fun fetch(url: String): FetchedText =
        fetchInternal(url, etag = null, lastModified = null, maxBytes = MAX_STREAM_BYTES)

    /** Larger body cap + conditional headers for podcast RSS feeds. */
    suspend fun fetchFeed(
        url: String,
        etag: String? = null,
        lastModified: String? = null
    ): FetchedText = fetchInternal(url, etag, lastModified, MAX_FEED_BYTES)

    private suspend fun fetchInternal(
        url: String,
        etag: String?,
        lastModified: String?,
        maxBytes: Int
    ): FetchedText = withContext(Dispatchers.IO) {
        val validated = UrlPolicy.requireHttps(url)
        val connection = (URL(validated).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Thor-Amp/1.2 (+local player)")
            setRequestProperty("Accept", "application/vnd.apple.mpegurl, audio/mpegurl, audio/x-scpls, application/rss+xml, application/xml, text/xml, text/plain, */*")
            if (!etag.isNullOrBlank()) setRequestProperty("If-None-Match", etag)
            if (!lastModified.isNullOrBlank()) setRequestProperty("If-Modified-Since", lastModified)
        }
        try {
            val code = connection.responseCode
            val finalUrl = connection.url.toString()
            UrlPolicy.requireHttps(finalUrl)
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return@withContext FetchedText(
                    body = "",
                    contentType = connection.contentType?.substringBefore(';')?.trim(),
                    finalUrl = finalUrl,
                    etag = etag.orEmpty(),
                    lastModified = lastModified.orEmpty(),
                    notModified = true
                )
            }
            if (code !in 200..299) throw StreamResolveException("Server returned HTTP $code")
            val contentType = connection.contentType?.substringBefore(';')?.trim()
            val responseEtag = connection.getHeaderField("ETag").orEmpty()
            val responseLastModified = connection.getHeaderField("Last-Modified").orEmpty()
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            connection.inputStream.use { input ->
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) throw StreamResolveException("Response is too large")
                    output.write(buffer, 0, count)
                }
            }
            FetchedText(
                body = output.toString(Charsets.UTF_8.name()),
                contentType = contentType,
                finalUrl = finalUrl,
                etag = responseEtag,
                lastModified = responseLastModified
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val MAX_STREAM_BYTES = 1024 * 1024
        const val MAX_FEED_BYTES = 10 * 1024 * 1024
    }
}
