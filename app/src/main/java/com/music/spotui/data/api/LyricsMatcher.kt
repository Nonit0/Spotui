package com.music.spotui.data.api

import com.music.spotui.di.TrackMatcher
import kotlin.math.abs

/** Whether an LRCLIB entry is really the song being played. Pure functions. */
internal object LyricsMatcher {
    /** Room for a different intro or ending; title, artist and version must match anyway. */
    private const val MAX_DURATION_DIFF_SEC = 20.0

    fun isSameSong(
        title: String,
        artist: String,
        durationSec: Int,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Double,
    ): Boolean {
        if (durationSec > 0 && candidateDurationSec > 0 &&
            abs(candidateDurationSec - durationSec) > MAX_DURATION_DIFF_SEC
        ) return false
        if (!sameArtist(artist, candidateArtist)) return false
        // A remix or a live take does not share timing (nor always words) with the original.
        if (TrackMatcher.hardMarkers(title) != TrackMatcher.hardMarkers(candidateTitle)) return false
        return TrackMatcher.bigramSimilarity(
            TrackMatcher.coreTitle(title),
            TrackMatcher.coreTitle(candidateTitle),
        ) >= 0.6
    }

    private fun sameArtist(artist: String, candidate: String): Boolean {
        if (artist.isBlank() || candidate.isBlank()) return false
        // LRCLIB may list only one of the artists, or join them ("A feat. B", "A & B").
        val ours = artist.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val theirs = candidate.split(Regex("""\s*(?:,|&|;|、|/|\bfeat\b\.?|\bft\b\.?|\bx\b)\s*""", RegexOption.IGNORE_CASE))
            .filter { it.isNotBlank() } + candidate
        return ours.any { a -> theirs.any { TrackMatcher.bigramSimilarity(a, it) >= 0.7 } } ||
            TrackMatcher.bigramSimilarity(artist, candidate) >= 0.7
    }
}
