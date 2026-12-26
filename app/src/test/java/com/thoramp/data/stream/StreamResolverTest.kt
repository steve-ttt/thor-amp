package com.thoramp.data.stream

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StreamResolverTest {

    private fun fetcher(body: String, contentType: String = "text/plain", finalUrl: String = "") =
        TextFetcher { url -> FetchedText(body, contentType, finalUrl.ifBlank { url }) }

    @Test
    fun resolvesPlsWithTitle() = runBlocking {
        val resolver = StreamResolver(
            fetcher(
                """
                [playlist]
                File1=https://radio.example.com/synthwave.mp3
                Title1=Synthwave Radio
                Length1=-1
                NumberOfEntries=1
                """.trimIndent()
            )
        )
        val stream = resolver.resolve("https://radio.example.com/synthwave.pls")
        assertEquals("https://radio.example.com/synthwave.mp3", stream.url)
        assertEquals("Synthwave Radio", stream.title)
        assertEquals("audio/mpeg", stream.mimeType)
        assertTrue(stream.isLive)
        assertFalse(stream.isHls)
    }

    @Test
    fun skipsHttpEntriesAndUsesFirstHttpsEntry() = runBlocking {
        val resolver = StreamResolver(
            fetcher(
                """
                [playlist]
                File1=http://insecure.example.com/stream
                File2=https://secure.example.com/stream
                Title2=Secure Radio
                """.trimIndent()
            )
        )
        val stream = resolver.resolve("https://radio.example.com/list.pls")
        assertEquals("https://secure.example.com/stream", stream.url)
        assertEquals("Secure Radio", stream.title)
    }

    @Test
    fun resolvesRelativeM3uEntryAgainstBaseUrl() = runBlocking {
        val resolver = StreamResolver(
            fetcher(
                """
                #EXTM3U
                #EXTINF:-1,Deep Focus
                /live/deep-focus
                """.trimIndent(),
                contentType = "audio/x-mpegurl"
            )
        )
        val stream = resolver.resolve("https://radio.example.com/lists/focus.m3u")
        assertEquals("https://radio.example.com/live/deep-focus", stream.url)
        assertEquals("Deep Focus", stream.title)
    }

    @Test
    fun hlsUrlIsPassedThroughWithMimeType() = runBlocking {
        val resolver = StreamResolver(fetcher("unused"))
        val stream = resolver.resolve("https://radio.example.com/live/stream.m3u8?token=abc")
        assertTrue(stream.isHls)
        assertEquals(StreamResolver.HLS_MIME, stream.mimeType)
        assertTrue(stream.url.contains(".m3u8"))
    }

    @Test
    fun hlsBodyDiscoveredByContentIsNotExpanded() = runBlocking {
        val resolver = StreamResolver(
            fetcher(
                """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=128000
                low/index.m3u8
                """.trimIndent(),
                contentType = "application/vnd.apple.mpegurl"
            )
        )
        val stream = resolver.resolve("https://radio.example.com/master")
        assertTrue(stream.isHls)
        assertEquals("https://radio.example.com/master", stream.url)
    }

    @Test
    fun rejectsHttpUrlsBeforeFetching() = runBlocking {
        val resolver = StreamResolver(fetcher("should not be used"))
        try {
            resolver.resolve("http://radio.example.com/stream.mp3")
            fail("Expected StreamResolveException")
        } catch (e: StreamResolveException) {
            assertTrue(e.message.orEmpty().contains("HTTPS"))
        }
    }

    @Test
    fun directAudioUrlUsesContentType() = runBlocking {
        val resolver = StreamResolver(fetcher("", contentType = "audio/aac"))
        val stream = resolver.resolve("https://radio.example.com/live")
        assertEquals("audio/aac", stream.mimeType)
    }

    @Test
    fun rejectsUnsupportedHtml() = runBlocking {
        val resolver = StreamResolver(fetcher("<html>not a stream</html>", contentType = "text/html"))
        try {
            resolver.resolve("https://radio.example.com/page")
            fail("Expected StreamResolveException")
        } catch (_: StreamResolveException) {
            // expected
        }
    }
}
