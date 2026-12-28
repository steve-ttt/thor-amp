package com.thoramp.data.podcast

import com.thoramp.data.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PodcastTrackMapperTest {

    @Test
    fun mapsParsedEpisodeOntoPodcastQueueTrack() {
        val episode = ParsedEpisode(
            title = "Neon Drive",
            guid = "ep24",
            audioUrl = "https://cdn.example.com/ep24.mp3",
            mimeType = "audio/mpeg",
            durationMs = 3_723_000L,
            artworkUrl = "",
            publishedAt = 1_767_000_000_000L,
            description = "Hello"
        )
        val track = episode.toPodcastTrack(
            feedUrl = "https://example.com/feed.xml",
            feedTitle = "The Midnight Podcast",
            feedArtwork = "https://example.com/art.jpg"
        )
        assertEquals("https://cdn.example.com/ep24.mp3", track.uri)
        assertEquals("Neon Drive", track.title)
        assertEquals("The Midnight Podcast", track.artist)
        assertEquals(SourceType.PODCAST, track.sourceType)
        assertEquals("https://example.com/feed.xml", track.parentId)
        assertEquals("https://example.com/art.jpg", track.artworkUrl)
        assertFalse(track.isStream)
        assertEquals("Podcast", track.folderName)
    }

    @Test
    fun viewModelDoesNotKeepAPrivatePodcastTrackMapper() {
        val viewModel = locate("src/main/java/com/thoramp/state/ThorViewModel.kt").readText()
        assertFalse(
            "ThorViewModel still defines a private ParsedEpisode.toPodcastTrack copy; use the shared mapper in PodcastDownloader.kt",
            viewModel.contains("private fun ParsedEpisode.toPodcastTrack")
        )
        assertTrue(
            "ThorViewModel must import the shared podcast track mapper",
            viewModel.contains("import com.thoramp.data.podcast.toPodcastTrack")
        )
    }

    private fun locate(relativeToApp: String): File {
        val direct = File(relativeToApp)
        if (direct.exists()) return direct
        return File("app", relativeToApp)
    }
}
