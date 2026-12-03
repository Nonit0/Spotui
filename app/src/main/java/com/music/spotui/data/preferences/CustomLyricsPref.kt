package com.music.spotui.data.preferences

import android.content.Context

private const val PREF = "CustomLyrics"

/**
 * Lyrics typed or pasted by the user, as plain text or LRC. Unlike [LyricsCachePref]
 * they never expire and always win over the online sources.
 */
object CustomLyricsPref {

    fun get(context: Context, key: String): String? =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(key, null)

    fun set(context: Context, key: String, text: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(key, text).apply()
    }

    fun remove(context: Context, key: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(key).apply()
    }
}
