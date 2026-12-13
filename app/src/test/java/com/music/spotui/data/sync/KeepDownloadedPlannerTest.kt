package com.music.spotui.data.sync

import com.music.spotui.data.entity.SongsModel
import org.junit.Assert.assertEquals
import org.junit.Test

class KeepDownloadedPlannerTest {

    private fun song(id: Int, title: String = "t$id", singer: String = "a", url: String = "u$id") =
        SongsModel(id = id, title = title, album = "", singer = singer, coverUri = "", url = url)

    private fun ids(list: List<SongsModel>) = list.map { it.id }

    @Test
    fun onlyWhatIsNotDownloaded() {
        val songs = listOf(song(1), song(2), song(3))
        val todo = KeepDownloadedPlanner.songsToDownload(songs, isDownloaded = { it.id == 2 })
        assertEquals(listOf(1, 3), ids(todo))
    }

    @Test
    fun everythingDownloadedMeansNothingToQueue() {
        val songs = listOf(song(1), song(2))
        assertEquals(emptyList<Int>(), ids(KeepDownloadedPlanner.songsToDownload(songs, { true })))
    }

    @Test
    fun repeatedSongIsQueuedOnce() {
        val songs = listOf(song(1), song(1), song(2))
        assertEquals(listOf(1, 2), ids(KeepDownloadedPlanner.songsToDownload(songs, { false })))
    }

    @Test
    fun blankKeyIsSkipped() {
        val songs = listOf(song(1, url = ""), song(2))
        assertEquals(listOf(2), ids(KeepDownloadedPlanner.songsToDownload(songs, { false })))
    }

    @Test
    fun givesUpAfterMaxAttempts() {
        val songs = listOf(song(1), song(2), song(3))
        val failures = mapOf("1" to KeepDownloadedPlanner.MAX_ATTEMPTS, "2" to KeepDownloadedPlanner.MAX_ATTEMPTS - 1)
        assertEquals(listOf(2, 3), ids(KeepDownloadedPlanner.songsToDownload(songs, { false }, failures)))
    }

    @Test
    fun artistSongAlreadyDownloadedUnderAnotherReleaseIsSkipped() {
        val single = song(1, title = "Hit", singer = "Band")
        val onAlbum = song(2, title = " hit ", singer = "BAND", url = "u-album")
        val other = song(3, title = "Other", singer = "Band")
        val have = setOf(KeepDownloadedPlanner.titleKey(single))
        val todo = KeepDownloadedPlanner.songsToDownload(listOf(onAlbum, other), { false }, downloadedTitles = have)
        assertEquals(listOf(3), ids(todo))
    }

    @Test
    fun sameTitleTwiceInOneBatchIsQueuedOnceForAnArtist() {
        val a = song(1, title = "Hit", singer = "Band")
        val b = song(2, title = "Hit", singer = "Band", url = "u-b")
        assertEquals(listOf(1), ids(KeepDownloadedPlanner.songsToDownload(listOf(a, b), { false }, downloadedTitles = emptySet())))
    }

    @Test
    fun aPlaylistKeepsBothVersionsOfATitle() {
        val a = song(1, title = "Hit", singer = "Band")
        val b = song(2, title = "Hit", singer = "Band", url = "u-b")
        assertEquals(listOf(1, 2), ids(KeepDownloadedPlanner.songsToDownload(listOf(a, b), { false })))
    }

    @Test
    fun newReleasesAreTheOnesNotKnown() {
        assertEquals(listOf("c", "d"), KeepDownloadedPlanner.newReleases(listOf("d", "c", "a", "b"), setOf("a", "b")).sorted())
        assertEquals(emptyList<String>(), KeepDownloadedPlanner.newReleases(listOf("a", "b"), setOf("a", "b", "z")))
    }

    @Test
    fun newReleasesIgnoreBlankAndRepeated() {
        assertEquals(listOf("c"), KeepDownloadedPlanner.newReleases(listOf("", "c", "c"), emptySet()))
    }
}
