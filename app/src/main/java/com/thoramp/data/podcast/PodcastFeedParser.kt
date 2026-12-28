package com.thoramp.data.podcast

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class PodcastParseException(message: String) : Exception(message)

data class ParsedEpisode(
    val title: String,
    val guid: String,
    val audioUrl: String,
    val mimeType: String,
    val durationMs: Long,
    val artworkUrl: String,
    val publishedAt: Long,
    val description: String
)

data class ParsedFeed(
    val title: String,
    val author: String,
    val artworkUrl: String,
    val description: String,
    val episodes: List<ParsedEpisode>
)

/**
 * RSS 2.0 + iTunes podcast parser.
 *
 * HTTPS-only: HTTP enclosures/artwork are ignored. HTML descriptions are stripped
 * to plain text. External entities and DTDs are disabled to avoid XXE.
 */
object PodcastFeedParser {

    private const val MAX_EPISODES = 2000
    private val dateFormats = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ENGLISH)
    )

    fun parse(xml: String, feedUrl: String): ParsedFeed {
        rejectDoctypeAndEntities(xml)
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { isXIncludeAware = false }
            runCatching { isExpandEntityReferences = false }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val document = try {
            factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (error: Exception) {
            throw PodcastParseException("Invalid RSS/XML feed: ${error.message ?: "parse error"}")
        }

        val root = document.documentElement
        val channel = when {
            root.localNameOrName() == "rss" -> root.childElements().firstOrNull {
                it.localNameOrName() == "channel"
            } ?: throw PodcastParseException("RSS feed has no channel")
            root.localNameOrName() == "feed" ->
                throw PodcastParseException("Atom feeds are not supported yet — use RSS 2.0")
            else -> throw PodcastParseException("Not an RSS 2.0 podcast feed")
        }

        val feedTitle = channel.textOf("title").ifBlank {
            runCatching { URI(feedUrl).host }.getOrNull().orEmpty().ifBlank { "Podcast" }
        }
        val feedAuthor = channel.textOf("author").ifBlank {
            channel.textOf("managingEditor").substringBefore('(').trim()
        }
        val feedArtwork = channel.childElements().firstOrNull {
            it.localNameOrName() == "image"
        }?.let { image ->
            image.attribute("href").ifBlank { image.childElements().firstOrNull {
                it.localNameOrName() == "url"
            }?.textContent.orEmpty() }
        }.orEmpty().let { resolveHttps(it, feedUrl) }.orEmpty()
        val feedDescription = stripHtml(channel.textOf("description")).take(600)

        val episodes = channel.childElements()
            .asSequence()
            .filter { it.localNameOrName() == "item" }
            .take(MAX_EPISODES)
            .mapNotNull { item -> parseEpisode(item, feedUrl, feedArtwork) }
            .toList()

        if (episodes.isEmpty()) {
            throw PodcastParseException("Feed contains no HTTPS audio episodes")
        }

        return ParsedFeed(
            title = feedTitle,
            author = feedAuthor,
            artworkUrl = feedArtwork,
            description = feedDescription,
            episodes = episodes
        )
    }

    private fun rejectDoctypeAndEntities(xml: String) {
        val upper = xml.uppercase()
        if (upper.contains("<!DOCTYPE") || upper.contains("<!ENTITY")) {
            throw PodcastParseException("DOCTYPE and entity declarations are not allowed")
        }
    }

    private fun parseEpisode(item: Element, feedUrl: String, feedArtwork: String): ParsedEpisode? {
        val enclosure = item.childElements().firstOrNull { it.localNameOrName() == "enclosure" }
            ?: return null
        val audioUrl = resolveHttps(enclosure.attribute("url"), feedUrl) ?: return null
        val mimeType = enclosure.attribute("type").takeIf { it.startsWith("audio/", true) }
            ?: mimeFor(audioUrl)
        val title = item.textOf("title").ifBlank { "Untitled episode" }
        val artwork = item.childElements().firstOrNull { it.localNameOrName() == "image" }
            ?.attribute("href").orEmpty().let { resolveHttps(it, feedUrl) }
            .orEmpty().ifBlank { feedArtwork }
        val description = stripHtml(
            item.textOf("encoded").ifBlank {
                item.textOf("description").ifBlank { item.textOf("summary") }
            }
        ).take(800)

        return ParsedEpisode(
            title = title,
            guid = item.textOf("guid").ifBlank { audioUrl },
            audioUrl = audioUrl,
            mimeType = mimeType,
            durationMs = parseDuration(item.textOf("duration")),
            artworkUrl = artwork,
            publishedAt = parseDate(item.textOf("pubDate").ifBlank { item.textOf("published") }),
            description = description
        )
    }

    private fun parseDuration(raw: String): Long {
        val value = raw.trim()
        if (value.isEmpty()) return 0L
        if (value.all { it.isDigit() }) {
            return value.toLongOrNull()?.times(1000L) ?: 0L
        }
        val parts = value.split(':').mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun parseDate(raw: String): Long {
        val value = raw.trim()
        if (value.isEmpty()) return 0L
        for (formatter in dateFormats) {
            runCatching { return ZonedDateTime.parse(value, formatter).toInstant().toEpochMilli() }
            runCatching { return java.time.LocalDateTime.parse(value, formatter)
                .atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }
        }
        // Real feeds often have an inconsistent weekday; parse leniently as a fallback.
        val legacyPatterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss zzz"
        )
        for (pattern in legacyPatterns) {
            val parsed = runCatching {
                java.text.SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = true }.parse(value)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return 0L
    }

    private fun resolveHttps(value: String, baseUrl: String): String? {
        if (value.isBlank()) return null
        val resolved = runCatching { URI(baseUrl).resolve(value.trim()).toString() }.getOrNull() ?: return null
        return resolved.takeIf { it.startsWith("https://", ignoreCase = true) }
    }

    private fun mimeFor(url: String): String = when (url.substringBefore('?').substringAfterLast('.', "").lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        else -> ""
    }

    private fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        val withoutTags = html.replace(Regex("<[^>]*>"), " ")
        val decoded = withoutTags
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
            }
        return decoded.replace(Regex("\\s+"), " ").trim()
    }

    private fun Element.localNameOrName(): String =
        (localName ?: nodeName).substringAfter(':').lowercase(Locale.ENGLISH)

    private fun Element.childElements(): List<Element> {
        val result = mutableListOf<Element>()
        var child = firstChild
        while (child != null) {
            if (child.nodeType == Node.ELEMENT_NODE) result.add(child as Element)
            child = child.nextSibling
        }
        return result
    }

    private fun Element.textOf(name: String): String =
        childElements().firstOrNull {
            it.localNameOrName() == name.lowercase(Locale.ENGLISH)
        }?.textContent?.trim().orEmpty()

    private fun Element.attribute(name: String): String =
        getAttribute(name).trim()
}
