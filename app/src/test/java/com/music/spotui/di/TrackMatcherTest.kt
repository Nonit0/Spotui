package com.music.spotui.di

import com.metrolist.innertube.models.Album
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.SongItem
import com.music.spotui.di.SongPlayer.TrackMatchMetadata
import com.music.spotui.di.TrackMatcher.isAcceptableMatch
import org.junit.Assert.*
import org.junit.Test

/**
 * Pins the current behaviour of [TrackMatcher]. android.icu's Transliterator is not
 * available in JVM tests (it resolves to null), so transliteration cases are not covered.
 */
class TrackMatcherTest {

    private val expected = TrackMatchMetadata(
        title = "Blinding Lights",
        artist = "The Weeknd",
        album = "After Hours",
    )
    private val expectedDurationMs = 200_000

    private fun song(
        title: String = "Blinding Lights",
        artist: String = "The Weeknd",
        album: String? = "After Hours",
        duration: Int? = 200,
        explicit: Boolean = false,
    ) = SongItem(
        id = "id",
        title = title,
        artists = listOf(Artist(name = artist, id = null)),
        album = album?.let { Album(name = it, id = "album") },
        duration = duration,
        thumbnail = "",
        explicit = explicit,
    )

    private fun score(candidate: SongItem) =
        TrackMatcher.ytmusicTransferScore(candidate, expected, expectedDurationMs)

    @Test
    fun normalizedForMatchDropsFeatAndPunctuation() {
        assertEquals("song", TrackMatcher.normalizedForMatch("Song (feat. X)!"))
        assertEquals("hello world", TrackMatcher.normalizedForMatch("  Hello,   World "))
    }

    @Test
    fun foldLatinDiacriticsRemovesAccents() {
        assertEquals("Beyonce", TrackMatcher.foldLatinDiacritics("Beyoncé"))
    }

    @Test
    fun bigramSimilarityIgnoresAccents() {
        assertEquals(1.0, TrackMatcher.bigramSimilarity("Beyoncé", "Beyonce"), 1e-9)
    }

    @Test
    fun bigramSimilarityIsLowForDifferentTitles() {
        assertEquals(1.0, TrackMatcher.bigramSimilarity("Blinding Lights", "blinding lights"), 1e-9)
        assertTrue(TrackMatcher.bigramSimilarity("Blinding Lights", "Save Your Tears") < 0.3)
    }

    @Test
    fun versionMarkersDetectsAlternateVersions() {
        assertTrue("live" in TrackMatcher.versionMarkers("Song (Live at Wembley)"))
        assertTrue("remix" in TrackMatcher.versionMarkers("Song - Remix"))
        assertTrue("acoustic" in TrackMatcher.versionMarkers("Song (Acoustic)"))
        assertTrue("remaster" in TrackMatcher.versionMarkers("Song (Remastered 2011)"))
        assertTrue(TrackMatcher.versionMarkers("Song").isEmpty())
    }

    @Test
    fun versionMarkersTellCensoredFromUncensored() {
        assertTrue("clean" in TrackMatcher.versionMarkers("Song (Censored)"))
        val uncensored = TrackMatcher.versionMarkers("Song (Uncensored)")
        assertTrue("explicit" in uncensored)
        assertFalse("clean" in uncensored)
    }

    @Test
    fun acceptsExactMatch() {
        val result = score(song())
        assertEquals(4.0, result.score, 1e-9)
        assertTrue(result.isAcceptableMatch())
    }

    @Test
    fun rejectsUnexpectedLiveVersion() {
        val result = score(song(title = "Blinding Lights (Live)"))
        assertEquals(listOf("live"), result.unexpectedAlternates)
        assertFalse(result.isAcceptableMatch())
    }

    @Test
    fun rejectsSameTitleByDifferentArtist() {
        val result = score(song(artist = "Taylor Swift"))
        assertFalse(result.isAcceptableMatch())
    }

    @Test
    fun softMarkerIsPenalisedButAccepted() {
        val result = score(song(title = "Blinding Lights (Remastered)"))
        assertEquals(listOf("remaster"), result.unexpectedAlternates)
        assertEquals(0.65, result.alternatePenalty, 1e-9)
        assertTrue(result.isAcceptableMatch())
    }

    @Test
    fun explicitMismatchRaisesTheBar() {
        val result = score(song()).copy(score = 2.5)
        assertTrue(result.isAcceptableMatch())
        assertTrue(result.isAcceptableMatch(wantExplicit = false))
        assertFalse(result.isAcceptableMatch(wantExplicit = true))
    }

    @Test
    fun rejectsSameSongWithVeryDifferentLength() {
        assertFalse(score(song(duration = 265)).isAcceptableMatch())
    }

    @Test
    fun coreTitleDropsNoiseButKeepsVersions() {
        assertEquals("Song", TrackMatcher.coreTitle("Song - Remastered 2011"))
        assertEquals("Song", TrackMatcher.coreTitle("Song (Official Video)"))
        assertEquals("Song - Live From Wembley", TrackMatcher.coreTitle("Song - Live From Wembley"))
        assertEquals("From Now On", TrackMatcher.coreTitle("From Now On"))
    }

    @Test
    fun missingRemixIsPenalised() {
        val wanted = expected.copy(title = "Blinding Lights - Remix")
        val original = TrackMatcher.ytmusicTransferScore(song(), wanted, expectedDurationMs)
        val remix = TrackMatcher.ytmusicTransferScore(song(title = "Blinding Lights (Remix)"), wanted, expectedDurationMs)
        assertTrue(remix.score > original.score + 1.5)
    }

    @Test
    fun markerOfTheExpectedAlbumIsNotUnexpected() {
        val wanted = expected.copy(album = "MTV Unplugged")
        val result = TrackMatcher.ytmusicTransferScore(song(album = "MTV Unplugged"), wanted, expectedDurationMs)
        assertTrue(result.isAcceptableMatch())
    }

    @Test
    fun mainArtistIsEnoughForCollaborations() {
        val wanted = expected.copy(artist = "The Weeknd, Some Very Long Guest Name, Another Guest")
        val result = TrackMatcher.ytmusicTransferScore(song(), wanted, expectedDurationMs)
        assertEquals(1.0, result.artistEvidenceScore, 1e-9)
    }

    @Test
    fun explicitFlagDoesNotBeatTheRightSong() {
        val right = score(song(duration = 197))
        val other = score(song(title = "Blinding Nights Again", explicit = true))
        assertEquals(right, TrackMatcher.rankAccepted(listOf(other, right), wantExplicit = true).first())
    }

    @Test
    fun explicitEditionOfTheSameSongGoesFirst() {
        val clean = score(song())
        val explicit = score(song(duration = 203, explicit = true))
        assertEquals(explicit, TrackMatcher.rankAccepted(listOf(clean, explicit), wantExplicit = true).first())
    }

    @Test
    fun bestEffortDropsUnrelatedSongs() {
        val unrelated = score(song(title = "Save Your Tears", artist = "Taylor Swift"))
        assertTrue(TrackMatcher.rankBestEffort(listOf(unrelated)).isEmpty())
    }

    // Report #2: YouTube reads "-Los" as "without Los" and hid the right song.
    @Test
    fun `search text has no exclusion operators`() {
        assertEquals(
            "Qué grande ser de Ti Agrupación Musical Nuestro Padre Jesús de la Salud Los Gitanos",
            TrackMatcher.searchText(
                "Qué grande ser de Ti",
                "Agrupación Musical Nuestro Padre Jesús de la Salud -Los Gitanos-",
            ),
        )
        assertEquals("Song Live Band", TrackMatcher.cleanSearchText("Song - \"Live\" (Band)"))
    }

    @Test
    fun `search text keeps what belongs to the name`() {
        assertEquals("99 Problems JAY-Z", TrackMatcher.searchText("99 Problems", "JAY-Z"))
        assertEquals("Don't Stop P!nk A\$AP Rocky", TrackMatcher.searchText("Don't Stop", "P!nk, A\$AP Rocky"))
        assertEquals("***", TrackMatcher.cleanSearchText("***"))
    }

    @Test
    fun `search text drops decorations but keeps the version`() {
        assertEquals("Come Together The Beatles", TrackMatcher.searchText("Come Together - Remastered 2009", "The Beatles"))
        assertEquals("Blue Monday Remix New Order", TrackMatcher.searchText("Blue Monday (Remix)", "New Order"))
    }
}
