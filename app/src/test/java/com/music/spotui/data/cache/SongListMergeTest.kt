package com.music.spotui.data.cache

import com.music.spotui.data.entity.SongsModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongListMergeTest {
    private fun songs(vararg ids: Int) = ids.map { SongsModel(it, "t$it", "", "", "", "") }
    private fun ids(list: List<SongsModel>?) = list?.map { it.id }

    @Test
    fun headUnchanged() =
        assertEquals(listOf(1, 2, 3, 4), ids(SongListMerge.mergeHead(songs(1, 2, 3, 4), 4, songs(1, 2), 4)))

    @Test
    fun headWithNewSongs() =
        assertEquals(listOf(8, 9, 1, 2, 3), ids(SongListMerge.mergeHead(songs(1, 2, 3), 3, songs(8, 9, 1), 5)))

    @Test
    fun headWithRemovalNeedsFullRead() {
        assertNull(SongListMerge.mergeHead(songs(1, 2, 3, 4), 4, songs(1, 3), 3))
        // One removed, one added: same total.
        assertNull(SongListMerge.mergeHead(songs(1, 2, 3, 4), 4, songs(9, 1), 4))
    }

    @Test
    fun headWithNoKnownSongNeedsFullRead() =
        assertNull(SongListMerge.mergeHead(songs(1, 2), 2, songs(7, 8), 4))

    @Test
    fun headOfEmptyList() =
        assertEquals(emptyList<Int>(), ids(SongListMerge.mergeHead(emptyList(), 0, emptyList(), 0)))

    @Test
    fun tailUnchangedAndWithNewSongs() {
        assertEquals(listOf(1, 2, 3, 4), ids(SongListMerge.mergeTail(songs(1, 2, 3, 4), 4, songs(3, 4), 2, 4)))
        assertEquals(listOf(1, 2, 3, 4, 5), ids(SongListMerge.mergeTail(songs(1, 2, 3, 4), 4, songs(3, 4, 5), 2, 5)))
    }

    @Test
    fun tailWithUnreadableSong() =
        assertEquals(listOf(1, 2, 4), ids(SongListMerge.mergeTail(songs(1, 2, 4), 4, listOf(songs(2)[0], null, songs(4)[0]), 1, 4)))

    @Test
    fun tailWithRemovalNeedsFullRead() {
        assertNull(SongListMerge.mergeTail(songs(1, 2, 3, 4), 4, songs(4), 2, 3))
        // Removed from the middle and added at the end: same total.
        assertNull(SongListMerge.mergeTail(songs(1, 2, 3, 4), 4, songs(4, 5), 2, 4))
    }

    @Test
    fun tailThatDoesNotReachTheEndNeedsFullRead() =
        assertNull(SongListMerge.mergeTail(songs(1, 2, 3, 4), 4, songs(3, 4, 5), 2, 9))
}
