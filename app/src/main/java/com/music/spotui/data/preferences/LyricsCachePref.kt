package com.music.spotui.data.preferences

import android.content.Context
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.Lyrics
import org.json.JSONArray
import org.json.JSONObject

private const val PREF_NAME = "LyricsCacheV2"

// Before IT-72: no source, no expiry, and shared by different versions of a song.
private const val PREF_NAME_LEGACY = "LyricsCache"

/**
 * Persistent disk cache for resolved lyrics, with the key used by [LyricsApi].
 *
 * Only successful results are persisted — misses are never written, so a transient
 * network failure doesn't poison the cache and retries happen naturally.
 */
object LyricsCachePref {

    class Entry(val lyrics: Lyrics, private val expiresAt: Long) {
        val expired: Boolean get() = System.currentTimeMillis() >= expiresAt
    }

    @Volatile private var legacyDropped = false

    private fun dropLegacy(context: Context) {
        if (legacyDropped) return
        legacyDropped = true
        context.deleteSharedPreferences(PREF_NAME_LEGACY)
    }

    fun get(context: Context, key: String): Entry? {
        dropLegacy(context)
        val json = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(key, null) ?: return null
        return runCatching {
            val o = JSONObject(json)
            val synced = o.getBoolean("synced")
            val arr = o.getJSONArray("lines")
            val lines = ArrayList<LyricLine>(arr.length())
            for (i in 0 until arr.length()) {
                val lo = arr.getJSONObject(i)
                lines.add(LyricLine(timeMs = lo.getLong("t"), text = lo.getString("x")))
            }
            Entry(Lyrics(lines = lines, synced = synced), expiresAt = o.getLong("expiresAt"))
        }.getOrNull()
    }

    fun put(context: Context, key: String, lyrics: Lyrics, expiresAt: Long) {
        if (lyrics.isEmpty) return
        val o = JSONObject().apply {
            put("synced", lyrics.synced)
            put("expiresAt", expiresAt)
            put("lines", JSONArray().apply {
                for (l in lyrics.lines) {
                    put(JSONObject().apply {
                        put("t", l.timeMs)
                        put("x", l.text)
                    })
                }
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(key, o.toString())
            .apply()
    }

    fun remove(context: Context, key: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .remove(key)
            .apply()
    }

    /** Number of entries in the disk cache (for debugging / settings). */
    fun size(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).all.size
}
