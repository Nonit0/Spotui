package com.music.spotui.data.api

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatcherTest {
    private fun same(
        title: String = "Blinding Lights",
        artist: String = "The Weeknd",
        duration: Int = 200,
        candidateTitle: String = "Blinding Lights",
        candidateArtist: String = "The Weeknd",
        candidateDuration: Double = 201.0,
    ) = LyricsMatcher.isSameSong(title, artist, duration, candidateTitle, candidateArtist, candidateDuration)

    @Test
    fun acceptsTheSameSong() {
        assertTrue(same())
        assertTrue(same(title = "Blinding Lights - 2020 Remaster"))
        assertTrue(same(duration = 0))
    }

    @Test
    fun rejectsOtherArtist() = assertFalse(same(candidateArtist = "Taylor Swift"))

    @Test
    fun rejectsOtherTitle() = assertFalse(same(candidateTitle = "Save Your Tears"))

    @Test
    fun lengthMayDifferALittle() {
        assertTrue(same(candidateDuration = 218.0))
        assertFalse(same(candidateDuration = 225.0))
    }

    @Test
    fun remixAndOriginalAreDifferent() {
        assertFalse(same(title = "Blinding Lights - Remix"))
        assertFalse(same(candidateTitle = "Blinding Lights (Remix)"))
        assertTrue(same(title = "Blinding Lights - Remix", candidateTitle = "Blinding Lights (Remix)"))
    }

    @Test
    fun oneOfTheArtistsIsEnough() {
        assertTrue(same(artist = "The Weeknd, ROSALÍA"))
        assertTrue(same(candidateArtist = "The Weeknd feat. Rosalía"))
        assertTrue(same(candidateArtist = "The Weeknd、ROSALÍA"))
    }
}
