package com.thoramp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistCodecTest {

    @Test
    fun m3u8RoundTripPreservesUrisAndMetadata() {
        val tracks = listOf(
            Track(
                uri = "content://com.android.externalstorage.documents/document/primary%3AMusic%2F01.mp3",
                title = "Llama Whipping Intro",
                artist = "DJ Mike Llama",
                durationMs = 5_000L
            ),
            Track(
                uri = "content://com.android.externalstorage.documents/document/primary%3AMusic%2F02.flac",
                title = "Spybreak! (Short One)",
                artist = "Propellerheads",
                durationMs = 240_000L
            )
        )

        val serialized = PlaylistCodec.writeM3u8(tracks)
        val parsed = PlaylistCodec.parseAuto(serialized, "favorites.m3u8")

        assertEquals(2, parsed.size)
        assertEquals(tracks[0].uri, parsed[0].uriOrPath)
        assertEquals("DJ Mike Llama - Llama Whipping Intro", parsed[0].displayTitle)
        assertEquals(5L, parsed[0].durationSeconds)

        assertEquals(tracks[1].uri, parsed[1].uriOrPath)
        assertEquals("Propellerheads - Spybreak! (Short One)", parsed[1].displayTitle)
        assertEquals(240L, parsed[1].durationSeconds)
    }

    @Test
    fun m3u8RoundTripPreservesInternetRadioStations() {
        val station = Track(
            uri = "https://radio.cliamp.stream/synthwave/stream",
            title = "Synthwave",
            durationMs = 0L,
            isStream = true
        )
        assertEquals("LIVE", station.formattedDuration)

        val serialized = PlaylistCodec.writeM3u8(listOf(station))
        assertTrue(serialized.contains("#EXTINF:0,Synthwave"))
        assertTrue(serialized.contains("https://radio.cliamp.stream/synthwave/stream"))

        val parsed = PlaylistCodec.parseAuto(serialized, "radio.m3u8")
        assertEquals(1, parsed.size)
        assertEquals("https://radio.cliamp.stream/synthwave/stream", parsed[0].uriOrPath)
        assertEquals("Synthwave", parsed[0].displayTitle)
        assertEquals(0L, parsed[0].durationSeconds)
    }

    @Test
    fun parseClassicWinampPlsFormat() {
        val pls = """
            [playlist]
            File1=/storage/usb/Rock/01_track.mp3
            Title1=Ministry - Bad Blood
            Length1=300
            File2=/storage/usb/Rock/02_track.flac
            Title2=Marilyn Manson - Rock Is Dead
            Length2=191
            NumberOfEntries=2
            Version=2
        """.trimIndent()

        val parsed = PlaylistCodec.parseAuto(pls, "mix.pls")
        assertEquals(2, parsed.size)
        assertEquals("/storage/usb/Rock/01_track.mp3", parsed[0].uriOrPath)
        assertEquals("Ministry - Bad Blood", parsed[0].displayTitle)
        assertEquals(300L, parsed[0].durationSeconds)
        assertEquals("Marilyn Manson - Rock Is Dead", parsed[1].displayTitle)
        assertEquals(191L, parsed[1].durationSeconds)
    }

    @Test
    fun parseFileNameFallbackExtractsArtistAndTitle() {
        val (artist, title) = LocalFileScanner.parseFileNameMetadata("03 - Propellerheads - Spybreak.flac")
        assertEquals("Propellerheads", artist)
        assertEquals("Spybreak", title)

        val (noArtist, soloTitle) = LocalFileScanner.parseFileNameMetadata("07. Intro_Mix.mp3")
        assertEquals("", noArtist)
        assertEquals("Intro_Mix", soloTitle)

        // Untagged WAV where MediaStore sets TITLE = filename stem and ARTIST = "<unknown>"
        val (msArtist, msTitle) = LocalFileScanner.resolveDisplayMetadata(
            rawArtist = "<unknown>",
            rawTitle = "01 - DJ Thor - Mjolnir Intro",
            fileName = "01 - DJ Thor - Mjolnir Intro.wav"
        )
        assertEquals("DJ Thor", msArtist)
        assertEquals("Mjolnir Intro", msTitle)
    }

    @Test
    fun formatDurationAndLedTimer() {
        assertEquals("4:00", Track.formatDuration(240_000L))
        assertEquals("1:02:05", Track.formatDuration(3_725_000L))
        assertEquals("00:03", Track.formatLedTimer(3_000L))
        assertEquals("-03:57", Track.formatLedTimer(3_000L, remaining = true, totalMs = 240_000L))
    }
}
