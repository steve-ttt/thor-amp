package com.thoramp.data.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PodcastFeedParserTest {

    private val feed = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0"
             xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"
             xmlns:content="http://purl.org/rss/1.0/modules/content/">
          <channel>
            <title>The Midnight Podcast</title>
            <itunes:author>The Midnight</itunes:author>
            <itunes:image href="https://example.com/art.jpg" />
            <description><![CDATA[Synthwave stories &amp; mixes]]></description>
            <item>
              <title>Ep. 24 — Neon Drive</title>
              <guid>ep24</guid>
              <pubDate>Wed, 25 Dec 2026 10:00:00 GMT</pubDate>
              <itunes:duration>1:02:03</itunes:duration>
              <description><![CDATA[<p>Hello <b>world</b> &amp; welcome</p>]]></description>
              <enclosure url="https://cdn.example.com/ep24.mp3" type="audio/mpeg" length="123" />
            </item>
            <item>
              <title>Ep. 23 — Chrome Horizon</title>
              <guid>ep23</guid>
              <itunes:duration>3723</itunes:duration>
              <enclosure url="/audio/ep23.m4a" type="audio/mp4" />
            </item>
            <item>
              <title>Ep. 22 — no enclosure</title>
              <guid>ep22</guid>
            </item>
            <item>
              <title>Ep. 21 — insecure</title>
              <guid>ep21</guid>
              <enclosure url="http://cdn.example.com/ep21.mp3" type="audio/mpeg" />
            </item>
          </channel>
        </rss>
    """.trimIndent()

    @Test
    fun parsesRss2FeedAndSkipsInsecureOrMissingEnclosures() {
        val parsed = PodcastFeedParser.parse(feed, "https://example.com/feed.xml")

        assertEquals("The Midnight Podcast", parsed.title)
        assertEquals("The Midnight", parsed.author)
        assertEquals("https://example.com/art.jpg", parsed.artworkUrl)
        assertEquals("Synthwave stories & mixes", parsed.description)
        assertEquals(2, parsed.episodes.size)

        val first = parsed.episodes[0]
        assertEquals("Ep. 24 — Neon Drive", first.title)
        assertEquals("https://cdn.example.com/ep24.mp3", first.audioUrl)
        assertEquals("audio/mpeg", first.mimeType)
        assertEquals(3_723_000L, first.durationMs)
        assertEquals("Hello world & welcome", first.description)
        assertTrue(first.publishedAt > 0L)

        val second = parsed.episodes[1]
        assertEquals("https://example.com/audio/ep23.m4a", second.audioUrl)
        assertEquals("audio/mp4", second.mimeType)
        assertEquals(3_723_000L, second.durationMs)
        assertEquals("https://example.com/art.jpg", second.artworkUrl)
    }

    @Test
    fun parsesMoreThanFiveHundredEpisodes() {
        val items = buildString {
            for (i in 1..501) {
                append("<item><title>Episode $i</title><guid>ep$i</guid>")
                append("<enclosure url=\"https://cdn.example.com/$i.mp3\" type=\"audio/mpeg\" /></item>")
            }
        }
        val xml = """<rss version="2.0"><channel><title>Many Episodes</title>$items</channel></rss>"""
        val parsed = PodcastFeedParser.parse(xml, "https://example.com/feed.xml")
        assertEquals(501, parsed.episodes.size)
        assertEquals("Episode 501", parsed.episodes.last().title)
    }

    @Test
    fun rejectsDoctypeAndExternalEntities() {
        val xml = """
            <?xml version="1.0"?>
            <!DOCTYPE rss [
              <!ENTITY xxe SYSTEM "file:///etc/passwd">
            ]>
            <rss version="2.0"><channel>
            <title>&xxe;</title>
            <item>
              <title>Ep</title>
              <enclosure url="https://cdn.example.com/ep.mp3" type="audio/mpeg" />
            </item>
            </channel></rss>
        """.trimIndent()
        try {
            val parsed = PodcastFeedParser.parse(xml, "https://example.com/feed.xml")
            fail("DOCTYPE/XXE feed should have been rejected, parsed title=${parsed.title}")
        } catch (e: PodcastParseException) {
            assertTrue(e.message.orEmpty().isNotBlank())
        }
    }

    @Test
    fun rejectsAtomOrEmptyFeeds() {
        try {
            PodcastFeedParser.parse(
                """<feed xmlns="http://www.w3.org/2005/Atom"><title>x</title></feed>""",
                "https://example.com/atom.xml"
            )
            fail("Expected PodcastParseException")
        } catch (_: PodcastParseException) {
            // expected
        }

        try {
            PodcastFeedParser.parse(
                """<rss version="2.0"><channel><title>Empty</title></channel></rss>""",
                "https://example.com/empty.xml"
            )
            fail("Expected PodcastParseException")
        } catch (_: PodcastParseException) {
            // expected
        }
    }
}
