package com.music.spotui.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.music.spotui.data.api.Api
import com.music.spotui.data.api.SpotifyTokenProvider
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.KeepDownloadedPref
import com.music.spotui.data.preferences.KeepKind
import com.music.spotui.data.preferences.KeepSubscription
import com.music.spotui.data.preferences.OfflineCollectionsPref
import com.music.spotui.data.preferences.downloadedIds
import com.music.spotui.di.SongPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * "Keep downloaded" (IT-86). On opening the app (and on demand) it reads each subscription
 * from Spotify and queues the songs that are not downloaded yet in the usual download queue
 * ([SongPlayer.downloadSong], three at a time). It never waits on the UI, and only looks at
 * the network once the app has settled.
 */
object KeepDownloadedSync {
    private const val TAG = "KeepDownloadedSync"

    /** Pause after opening the app before the first look, so the start is not slowed. */
    private const val STARTUP_DELAY_MS = 30_000L

    /** Opening the app again before this has passed does not look again. */
    private const val MIN_INTERVAL_MS = 30 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    @Volatile private var lastAutoAt = 0L

    private val _running = MutableStateFlow(false)
    /** True while a sync is reading the subscriptions. */
    val running: StateFlow<Boolean> = _running

    private val _message = MutableStateFlow<String?>(null)
    /** Result of the last sync, for the list. */
    val message: StateFlow<String?> = _message

    /** Call whenever the app comes to the front. Cheap: it does nothing when there is no subscription or it is too soon. */
    fun syncOnOpen(context: Context) {
        val app = context.applicationContext
        if (KeepDownloadedPref.all(app).isEmpty()) return
        val now = System.currentTimeMillis()
        if (now - lastAutoAt < MIN_INTERVAL_MS) return
        lastAutoAt = now
        scope.launch {
            delay(STARTUP_DELAY_MS)
            sync(app, manual = false, only = null)
        }
    }

    /** "Sync now" button: every subscription, whatever the network, and failed songs get another try. */
    fun syncNow(context: Context) {
        if (_running.value) return
        val app = context.applicationContext
        scope.launch { sync(app, manual = true, only = null) }
    }

    /** Subscribe to [kind]/[id]; the first read starts right away. */
    fun subscribe(context: Context, kind: KeepKind, id: String, name: String, coverUri: String) {
        val app = context.applicationContext
        val clean = if (kind == KeepKind.PLAYLIST) Api.cleanId(id) else id
        if (clean.isBlank() || KeepDownloadedPref.isSubscribed(app, kind, clean)) return
        val sub = KeepSubscription(
            kind = kind,
            id = clean,
            name = name,
            coverUri = coverUri,
            // An artist's releases already out are only recorded, not downloaded.
            needsBaseline = kind == KeepKind.ARTIST,
            addedAt = System.currentTimeMillis(),
        )
        KeepDownloadedPref.add(app, sub)
        scope.launch { sync(app, manual = true, only = sub.key) }
    }

    fun unsubscribe(context: Context, kind: KeepKind, id: String) {
        val clean = if (kind == KeepKind.PLAYLIST) Api.cleanId(id) else id
        KeepDownloadedPref.remove(context.applicationContext, kind, clean)
    }

    private fun isUnmetered(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return !cm.isActiveNetworkMetered
    }

    private suspend fun sync(app: Context, manual: Boolean, only: String?) = mutex.withLock {
        _running.value = true
        try {
            // On its own it never spends mobile data; the user can still ask for it.
            if (!manual && !isUnmetered(app)) {
                Log.d(TAG, "skipped: metered network")
                return@withLock
            }
            val subs = KeepDownloadedPref.all(app).filter { only == null || it.key == only }
            if (subs.isEmpty()) return@withLock
            if (!SpotifyTokenProvider.ensureToken(app)) {
                if (manual) _message.value = "Couldn't reach Spotify"
                return@withLock
            }
            if (manual && only == null) KeepDownloadedPref.clearFailures(app)
            val api = Api(app)
            var queued = 0
            for (sub in subs) {
                queued += runCatching { syncOne(app, api, sub) }
                    .onFailure { Log.w(TAG, "${sub.key} failed: ${it.message}") }
                    .getOrDefault(0)
            }
            KeepDownloadedPref.setLastSyncAt(app, System.currentTimeMillis())
            _message.value = when (queued) {
                0 -> "Nothing new to download"
                1 -> "1 new song queued"
                else -> "$queued new songs queued"
            }
        } finally {
            _running.value = false
        }
    }

    /** Reads one subscription and queues what is missing. Returns how many songs were queued. */
    private suspend fun syncOne(app: Context, api: Api, sub: KeepSubscription): Int = when (sub.kind) {
        KeepKind.PLAYLIST -> {
            val songs = lastSongs(api.getPlaylistSongs(sub.id))
            if (songs != null) saveOfflineCollection(app, sub, songs)
            songs?.let { enqueue(app, it) } ?: 0
        }
        KeepKind.LIKED -> lastSongs(api.getLikedSongs())?.let { enqueue(app, it) } ?: 0
        KeepKind.ARTIST -> syncArtist(app, api, sub)
    }

    private suspend fun lastSongs(flow: kotlinx.coroutines.flow.Flow<Response<List<SongsModel>>>): List<SongsModel>? {
        var last: List<SongsModel>? = null
        flow.collect { if (it is Response.Success) last = it.data }
        return last
    }

    private suspend fun syncArtist(app: Context, api: Api, sub: KeepSubscription): Int {
        val current = api.getArtistReleaseIds(sub.id) ?: return 0
        if (sub.needsBaseline) {
            KeepDownloadedPref.update(app, sub.key) {
                it.copy(knownReleases = current.toSet(), needsBaseline = false)
            }
            return 0
        }
        val fresh = KeepDownloadedPlanner.newReleases(current, sub.knownReleases)
        if (fresh.isEmpty()) return 0
        val (songs, read) = api.getArtistReleaseSongs(sub.id, fresh)
        // A release that could not be read is looked at again next time.
        KeepDownloadedPref.update(app, sub.key) { it.copy(knownReleases = it.knownReleases + read) }
        val titles = com.music.spotui.data.preferences.getDownloadedEntries(app)
            .mapTo(HashSet()) { KeepDownloadedPlanner.titleKey(it.first) }
        return enqueue(app, songs, titles)
    }

    /** Keeps the offline copy of a playlist (shown in the library) up to date with what was read. */
    private fun saveOfflineCollection(app: Context, sub: KeepSubscription, songs: List<SongsModel>) {
        if (songs.isEmpty()) return
        val old = OfflineCollectionsPref.getCollection(app, sub.id)
        OfflineCollectionsPref.saveCollection(
            context = app,
            id = sub.id,
            name = old?.name ?: sub.name,
            coverUri = old?.coverUri ?: sub.coverUri.ifBlank { songs.first().coverUri },
            artists = old?.artists.orEmpty(),
            isPlaylist = true,
            songs = songs,
        )
    }

    private fun enqueue(app: Context, songs: List<SongsModel>, downloadedTitles: Set<String>? = null): Int {
        val have = downloadedIds(app).value.orEmpty()
        val todo = KeepDownloadedPlanner.songsToDownload(
            songs = songs,
            // Already queued by hand or by an earlier sync: not a duplicate.
            isDownloaded = { it.id.toString() in have || SongPlayer.isDownloading(it.url) },
            failures = KeepDownloadedPref.failures(app),
            downloadedTitles = downloadedTitles,
        )
        todo.forEach { song ->
            SongPlayer.downloadSong(song, app, silent = true) { ok ->
                if (ok) KeepDownloadedPref.clearFailure(app, song.id.toString())
                else KeepDownloadedPref.recordFailure(app, song.id.toString())
            }
        }
        return todo.size
    }
}
