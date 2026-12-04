package com.music.spotui.data.cache

import android.util.Log
import com.music.spotui.MyApplication
import com.music.spotui.data.api.SpotifySession
import com.music.spotui.data.entity.SongsModel
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Disk copy of Liked Songs and of the last opened playlists, so they show up at once
 * (also without a connection) while one request checks whether they changed. One file
 * per list inside a folder per account; everything is dropped on log out.
 */
object SongListCache {
    private const val TAG = "SongListCache"
    private const val DIR = "song_lists"
    private const val MAX_LISTS = 31 // Liked Songs + 30 playlists

    /** How long a list is trusted with only the one-page check before a full read. */
    const val LIKED_FULL_CHECK_MS = 60 * 60_000L
    const val PLAYLIST_FULL_CHECK_MS = 6 * 60 * 60_000L

    /** [total] is Spotify's count (it may exceed [songs] when some can't be read);
     *  [verifiedAt] is when the whole list was last read. */
    class Entry(val songs: List<SongsModel>, val total: Int, val verifiedAt: Long) {
        fun isStale(maxAgeMs: Long): Boolean {
            val age = System.currentTimeMillis() - verifiedAt
            return age < 0 || age > maxAgeMs
        }
    }

    private val changedAt = ConcurrentHashMap<String, Long>()

    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 16)
    /** Ids of the lists the user changed in this app, so open screens read them again. */
    val changes: SharedFlow<String> = _changes

    /** The user added a song to the list: screens showing it read it again. */
    fun notifyChanged(id: String) {
        changedAt[id] = System.currentTimeMillis()
        _changes.tryEmit(id)
    }

    private fun dir(): File {
        val account = MessageDigest.getInstance("SHA-256")
            .digest(SpotifySession.spDc(MyApplication.instance).toByteArray())
            .take(8).joinToString("") { "%02x".format(it) }
        return File(File(MyApplication.instance.filesDir, DIR), account)
    }

    private fun file(id: String) = File(dir(), id.filter { it.isLetterOrDigit() || it == '-' || it == '_' } + ".json")

    @Synchronized
    fun get(id: String): Entry? {
        val file = file(id)
        if (!file.exists()) return null
        return runCatching {
            val o = JSONObject(file.readText())
            val array = o.getJSONArray("songs")
            Entry(
                songs = List(array.length()) { parseSong(array.getJSONObject(it)) },
                total = o.getInt("total"),
                verifiedAt = o.getLong("verifiedAt"),
            )
        }.onSuccess {
            file.setLastModified(System.currentTimeMillis())
        }.onFailure {
            Log.w(TAG, "unreadable cache for $id", it)
            file.delete()
        }.getOrNull()
    }

    /** Saves a list read from [startedAt] on. If the user changed it meanwhile, the copy
     *  is kept but marked for a full read next time. */
    @Synchronized
    fun put(id: String, songs: List<SongsModel>, total: Int, verifiedAt: Long, startedAt: Long) {
        val touched = (changedAt[id] ?: 0L) >= startedAt
        write(id, Entry(songs, total, if (touched) 0L else verifiedAt))
        prune()
    }

    /** The user removed [trackId] from the list in this app. */
    @Synchronized
    fun removeTrack(id: String, trackId: String) {
        if (trackId.isBlank()) return
        changedAt[id] = System.currentTimeMillis()
        get(id)?.let { entry ->
            val left = entry.songs.filterNot { it.spotifyTrackId == trackId }
            val removed = entry.songs.size - left.size
            if (removed > 0) write(id, Entry(left, entry.total - removed, entry.verifiedAt))
        }
        _changes.tryEmit(id)
    }

    /** The list changed in a way that only a full read can tell. */
    @Synchronized
    fun markStale(id: String) {
        changedAt[id] = System.currentTimeMillis()
        get(id)?.let { write(id, Entry(it.songs, it.total, 0L)) }
        _changes.tryEmit(id)
    }

    @Synchronized
    fun clear() {
        changedAt.clear()
        File(MyApplication.instance.filesDir, DIR).deleteRecursively()
    }

    private fun write(id: String, entry: Entry) {
        runCatching {
            val file = file(id)
            file.parentFile?.mkdirs()
            val json = JSONObject().apply {
                put("total", entry.total)
                put("verifiedAt", entry.verifiedAt)
                put("songs", JSONArray().apply { entry.songs.forEach { put(it.toJson()) } })
            }.toString()
            // Write aside and rename: a killed process must not leave half a file.
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) tmp.delete()
        }.onFailure { Log.w(TAG, "could not save $id", it) }
    }

    private fun prune() {
        val files = dir().listFiles { f -> f.name.endsWith(".json") } ?: return
        if (files.size <= MAX_LISTS) return
        files.filterNot { it.name.startsWith("liked-songs") }
            .sortedByDescending { it.lastModified() }
            .drop(MAX_LISTS - 1)
            .forEach { it.delete() }
    }

    private fun SongsModel.toJson() = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("album", album)
        put("singer", singer)
        put("coverUri", coverUri)
        put("url", url)
        put("spotifyTrackId", spotifyTrackId)
        put("explicit", explicit)
        put("durationMs", durationMs)
        put("artistIds", artistIds)
    }

    private fun parseSong(o: JSONObject) = SongsModel(
        id = o.getInt("id"),
        title = o.getString("title"),
        album = o.optString("album"),
        singer = o.getString("singer"),
        coverUri = o.optString("coverUri"),
        url = o.getString("url"),
        spotifyTrackId = o.optString("spotifyTrackId"),
        explicit = o.optBoolean("explicit"),
        durationMs = o.optInt("durationMs"),
        artistIds = o.optString("artistIds"),
    )
}
