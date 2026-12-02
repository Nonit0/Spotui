package com.music.spotui.data.cache

import com.music.spotui.data.entity.SongsModel

/**
 * Decides, from a single freshly fetched page, whether a cached song list is still
 * good. Pure functions: they return the up-to-date list, or null when the page is not
 * enough to know and the whole list has to be fetched again.
 */
internal object SongListMerge {

    /** Newest-first list (Liked Songs): [page] is its beginning. */
    fun mergeHead(
        cached: List<SongsModel>,
        cachedTotal: Int,
        page: List<SongsModel>,
        pageTotal: Int,
    ): List<SongsModel>? {
        val added = pageTotal - cachedTotal
        // At least one known song must show up, or there is nothing to anchor to.
        if (added < 0 || (added >= page.size && pageTotal > 0)) return null
        val overlap = page.drop(added)
        if (overlap.size > cached.size) return null
        if (!sameSongs(overlap, cached.take(overlap.size))) return null
        return page.take(added) + cached
    }

    /**
     * Oldest-first list (playlists): [page] holds, position by position (null = not
     * readable), everything from [pageStart] to the end of the list.
     */
    fun mergeTail(
        cached: List<SongsModel>,
        cachedTotal: Int,
        page: List<SongsModel?>,
        pageStart: Int,
        pageTotal: Int,
    ): List<SongsModel>? {
        val known = cachedTotal - pageStart
        if (known < 0 || pageStart + page.size != pageTotal || pageTotal < cachedTotal) return null
        val overlap = page.take(known).filterNotNull()
        if (overlap.isEmpty() && cached.isNotEmpty()) return null
        if (overlap.size > cached.size || !sameSongs(overlap, cached.takeLast(overlap.size))) return null
        return cached + page.drop(known).filterNotNull()
    }

    private fun sameSongs(a: List<SongsModel>, b: List<SongsModel>): Boolean =
        a.size == b.size && a.indices.all { a[it].id == b[it].id }
}
