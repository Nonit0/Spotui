package com.music.spotui.data.preferences

import android.content.Context
import com.metrolist.innertube.YouTube

// v2: the choices made before IT-67 (looser matching) must not be reused.
private const val PREF_RESOLVED_VIDEOS = "ResolvedVideosCacheV2"
private const val PREF_RESOLVED_VIDEOS_LEGACY = "ResolvedVideosCache"

/** What the pre-IT-67 search had picked for this key, if anything. */
fun getLegacyCachedVideoIds(context: Context, cacheKey: String): List<String>? =
    context.getSharedPreferences(PREF_RESOLVED_VIDEOS_LEGACY, Context.MODE_PRIVATE)
        .getString(cacheKey, null)
        ?.split(",")
        ?.filter { it.isNotBlank() }

fun clearLegacyCachedVideoIds(context: Context, cacheKey: String) {
    context.getSharedPreferences(PREF_RESOLVED_VIDEOS_LEGACY, Context.MODE_PRIVATE)
        .edit()
        .remove(cacheKey)
        .apply()
}

fun getCachedVideoIds(context: Context, cacheKey: String): List<String>? {
    val raw = context.getSharedPreferences(PREF_RESOLVED_VIDEOS, Context.MODE_PRIVATE)
        .getString(cacheKey, null) ?: return null
    return raw.split(",").filter { it.isNotBlank() }
}

fun setCachedVideoIds(context: Context, cacheKey: String, videoIds: List<String>) {
    if (videoIds.isEmpty()) return
    val raw = videoIds.joinToString(",")
    context.getSharedPreferences(PREF_RESOLVED_VIDEOS, Context.MODE_PRIVATE)
        .edit()
        .putString(cacheKey, raw)
        .apply()
}

fun clearCachedVideoId(context: Context, songQuery: String) {
    val prefs = context.getSharedPreferences(PREF_RESOLVED_VIDEOS, Context.MODE_PRIVATE)
    // Clear both song and video search cache keys for this query
    prefs.edit()
        .remove("$songQuery|${YouTube.SearchFilter.FILTER_SONG.value}")
        .remove("$songQuery|${YouTube.SearchFilter.FILTER_VIDEO.value}")
        .apply()
}

fun clearAllResolvedVideos(context: Context) {
    context.getSharedPreferences(PREF_RESOLVED_VIDEOS, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
}
