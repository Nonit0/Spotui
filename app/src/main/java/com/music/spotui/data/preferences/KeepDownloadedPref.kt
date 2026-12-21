package com.music.spotui.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** What a "keep downloaded" subscription follows. */
enum class KeepKind { PLAYLIST, LIKED, ARTIST }

/**
 * A subscription: while it exists, every sync queues the songs of [id] that are not
 * downloaded yet. For an artist, [knownReleases] are the releases already seen; only the
 * ones that appear afterwards are downloaded. [needsBaseline] is true until they are read
 * (the first sync records them without downloading the whole discography).
 */
data class KeepSubscription(
    val kind: KeepKind,
    val id: String,
    val name: String,
    val coverUri: String,
    val knownReleases: Set<String> = emptySet(),
    val needsBaseline: Boolean = false,
    val addedAt: Long = 0L,
) {
    val key: String get() = keyOf(kind, id)

    companion object {
        fun keyOf(kind: KeepKind, id: String) = "${kind.name}:$id"
    }
}

/**
 * Persists the "keep downloaded" subscriptions (and the songs that keep failing so they are
 * not retried forever) in SharedPreferences, like the rest of the app.
 */
object KeepDownloadedPref {
    private const val PREF = "KeepDownloaded"
    private const val KEY_SUBS = "subscriptions"
    private const val KEY_FAILURES = "failures"
    private const val KEY_LAST_SYNC = "last_sync"

    private val subs = MutableStateFlow<List<KeepSubscription>?>(null)
    private val lock = Any()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun KeepSubscription.toJson() = JSONObject().apply {
        put("kind", kind.name)
        put("id", id)
        put("name", name)
        put("coverUri", coverUri)
        put("known", JSONArray(knownReleases.toList()))
        put("needsBaseline", needsBaseline)
        put("addedAt", addedAt)
    }

    private fun parse(o: JSONObject): KeepSubscription? = runCatching {
        val known = o.optJSONArray("known")
        KeepSubscription(
            kind = KeepKind.valueOf(o.getString("kind")),
            id = o.getString("id"),
            name = o.optString("name"),
            coverUri = o.optString("coverUri"),
            knownReleases = buildSet { for (i in 0 until (known?.length() ?: 0)) add(known!!.getString(i)) },
            needsBaseline = o.optBoolean("needsBaseline", false),
            addedAt = o.optLong("addedAt", 0L),
        )
    }.getOrNull()

    private fun load(context: Context): List<KeepSubscription> {
        val raw = prefs(context).getString(KEY_SUBS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { parse(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    private fun save(context: Context, list: List<KeepSubscription>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString(KEY_SUBS, arr.toString()).apply()
        subs.value = list
    }

    /** The subscriptions, kept up to date, for the toggles and the list. */
    fun subscriptions(context: Context): StateFlow<List<KeepSubscription>> {
        synchronized(lock) { if (subs.value == null) subs.value = load(context) }
        @Suppress("UNCHECKED_CAST")
        return subs as StateFlow<List<KeepSubscription>>
    }

    fun all(context: Context): List<KeepSubscription> = subscriptions(context).value

    fun isSubscribed(context: Context, kind: KeepKind, id: String): Boolean =
        all(context).any { it.key == KeepSubscription.keyOf(kind, id) }

    /** Adds (or replaces) a subscription. */
    fun add(context: Context, sub: KeepSubscription) = synchronized(lock) {
        subscriptions(context)
        save(context, all(context).filterNot { it.key == sub.key } + sub)
    }

    fun remove(context: Context, kind: KeepKind, id: String) = synchronized(lock) {
        subscriptions(context)
        val key = KeepSubscription.keyOf(kind, id)
        save(context, all(context).filterNot { it.key == key })
    }

    /** Replaces the stored copy of [key]'s subscription, if it still exists. */
    fun update(context: Context, key: String, change: (KeepSubscription) -> KeepSubscription) =
        synchronized(lock) {
            subscriptions(context)
            val list = all(context)
            if (list.none { it.key == key }) return@synchronized
            save(context, list.map { if (it.key == key) change(it) else it })
        }

    // ── Failed songs ──

    fun failures(context: Context): Map<String, Int> = runCatching {
        val o = JSONObject(prefs(context).getString(KEY_FAILURES, null) ?: return emptyMap())
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    fun recordFailure(context: Context, songId: String) = synchronized(lock) {
        val map = failures(context).toMutableMap()
        map[songId] = (map[songId] ?: 0) + 1
        prefs(context).edit().putString(KEY_FAILURES, JSONObject(map as Map<*, *>).toString()).apply()
    }

    fun clearFailure(context: Context, songId: String) = synchronized(lock) {
        val map = failures(context).toMutableMap()
        if (map.remove(songId) != null) {
            prefs(context).edit().putString(KEY_FAILURES, JSONObject(map as Map<*, *>).toString()).apply()
        }
    }

    fun clearFailures(context: Context) {
        prefs(context).edit().remove(KEY_FAILURES).apply()
    }

    // ── Last sync ──

    fun lastSyncAt(context: Context): Long = prefs(context).getLong(KEY_LAST_SYNC, 0L)

    fun setLastSyncAt(context: Context, at: Long) {
        prefs(context).edit().putLong(KEY_LAST_SYNC, at).apply()
    }
}
