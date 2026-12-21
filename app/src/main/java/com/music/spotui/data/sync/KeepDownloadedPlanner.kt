package com.music.spotui.data.sync

import com.music.spotui.data.entity.SongsModel

/**
 * Pure rules for "keep downloaded" (IT-86): which songs of a list are worth queueing and
 * which releases of an artist are new. No Android types, so it is unit-tested on the JVM.
 */
object KeepDownloadedPlanner {

    /** A song that failed this many times is left alone until the user syncs by hand. */
    const val MAX_ATTEMPTS = 3

    /** Title + artist, lowercase: the same song as a single and later on an album. */
    fun titleKey(song: SongsModel): String =
        "${song.title.trim().lowercase()}|${song.singer.trim().lowercase()}"

    /**
     * The songs of [songs] to queue now: not downloaded yet, with a playable key, not
     * repeated, and not given up on after [MAX_ATTEMPTS] failures. [downloadedTitles], when
     * given, also skips a song whose title and artist are already downloaded (new release of
     * an artist that repeats a single) — only meant for artists, a playlist may hold both.
     */
    fun songsToDownload(
        songs: List<SongsModel>,
        isDownloaded: (SongsModel) -> Boolean,
        failures: Map<String, Int> = emptyMap(),
        downloadedTitles: Set<String>? = null,
    ): List<SongsModel> {
        val seen = HashSet<Int>()
        val seenTitles = HashSet<String>()
        return songs.filter { song ->
            song.url.isNotBlank() &&
                seen.add(song.id) &&
                !isDownloaded(song) &&
                (failures[song.id.toString()] ?: 0) < MAX_ATTEMPTS &&
                (downloadedTitles == null ||
                    (titleKey(song) !in downloadedTitles && seenTitles.add(titleKey(song))))
        }
    }

    /** Release ids in [current] that were not there when [known] was recorded. */
    fun newReleases(current: List<String>, known: Set<String>): List<String> =
        current.filter { it.isNotBlank() && it !in known }.distinct()
}
