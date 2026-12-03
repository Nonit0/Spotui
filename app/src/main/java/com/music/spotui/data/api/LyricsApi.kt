package com.music.spotui.data.api

import android.util.Log
import com.metrolist.spotify.Spotify
import com.music.spotui.MyApplication
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.Lyrics
import com.music.spotui.data.preferences.CustomLyricsPref
import com.music.spotui.data.preferences.LyricsCachePref
import com.music.spotui.di.TrackMatcher
import com.music.spotui.lyrics.KuGouLyricsProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Synced lyrics. Primary source is Spotify's own color-lyrics endpoint (the
 * exact synced lyrics the official client shows, fetched by track id) — with
 * LRCLIB (lrclib.net, free + key-less) as the fallback for tracks Spotify has
 * no lyrics for or when the track id isn't known.
 *
 * LRCLIB asks clients to send a descriptive User-Agent; we oblige.
 */
object LyricsApi {
    private const val BASE = "https://lrclib.net/api"
    private const val UA = "SpotuiSpotifyClone (https://github.com/)"

    // In-memory cache keyed by song (see cacheKey) so re-opening the lyrics view (or the
    // inline card + full-screen view, which both request the same track) is instant
    // and we never re-hit the network for a track we already resolved this session.
    // A miss is cached too, but only for MISS_RETRY_MS — a "not found" is often just
    // a timeout / flaky network, not a fact, so it becomes retryable.
    private class Miss(val at: Long = System.currentTimeMillis())
    private const val MISS_RETRY_MS = 120_000L

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Any>() // Lyrics | Miss
    private val prefetchScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /** What the play queue knows about a song: its Spotify id and real length. */
    private class Track(val id: String, val durationSec: Int)

    // Full title and artists: "Song" and "Song - Remix" are different songs.
    private fun songKey(title: String, artist: String) =
        "${title.trim().lowercase()}|${artist.trim().lowercase()}"

    // By Spotify id whenever it is known, so no two songs share lyrics.
    private fun cacheKey(title: String, artist: String): String {
        val key = songKey(title, artist)
        return tracks[key]?.let { "spotify:${it.id}" } ?: key
    }

    // Play-queue registry, seeded by CurrentSongState.updateQueue, so we can hit
    // Spotify's own lyrics endpoint (the exact lyrics the official client shows)
    // before falling back to LRCLIB, and match LRCLIB by the real length.
    private val tracks = java.util.concurrent.ConcurrentHashMap<String, Track>()

    fun registerTracks(songs: List<com.music.spotui.data.entity.SongsModel>) {
        for (s in songs) {
            if (s.spotifyTrackId.isNotBlank() && s.title.isNotBlank()) {
                tracks[songKey(s.title, s.singer)] = Track(s.spotifyTrackId, s.durationMs / 1000)
            }
        }
    }

    private val _invalidated = kotlinx.coroutines.flow.MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 8)
    /** title to artist of each song whose lyrics were thrown away by the user. */
    val invalidated: kotlinx.coroutines.flow.SharedFlow<Pair<String, String>> = _invalidated

    /** "Invalidate cache": forget the lyrics of a song, on disk too, and look again. */
    fun invalidate(song: com.music.spotui.data.entity.SongsModel) {
        registerTracks(listOf(song))
        val key = cacheKey(song.title, song.singer)
        cache.remove(key)
        LyricsCachePref.remove(MyApplication.instance, key)
        _invalidated.tryEmit(song.title to song.singer)
    }

    /** The lyrics the user wrote for [song], as typed, or null. */
    fun customLyrics(song: com.music.spotui.data.entity.SongsModel): String? {
        registerTracks(listOf(song))
        return CustomLyricsPref.get(MyApplication.instance, cacheKey(song.title, song.singer))
    }

    /** Use the user's own lyrics (plain text or LRC) for [song] from now on. */
    fun setCustomLyrics(song: com.music.spotui.data.entity.SongsModel, text: String) {
        registerTracks(listOf(song))
        CustomLyricsPref.set(MyApplication.instance, cacheKey(song.title, song.singer), text.trim())
        _invalidated.tryEmit(song.title to song.singer)
    }

    /** Back to the lyrics of the online sources. */
    fun removeCustomLyrics(song: com.music.spotui.data.entity.SongsModel) {
        registerTracks(listOf(song))
        CustomLyricsPref.remove(MyApplication.instance, cacheKey(song.title, song.singer))
        _invalidated.tryEmit(song.title to song.singer)
    }

    private fun parseCustom(text: String): Lyrics {
        val synced = parseLrc(text)
        return if (synced.isNotEmpty()) Lyrics(synced, synced = true)
        else Lyrics(text.lines().map { LyricLine(0L, it.trim()) }, synced = false)
    }

    /** Remove any cached entry (hit or miss) so the next fetch starts fresh. */
    fun removeFromCache(title: String, artist: String) {
        cache.remove(cacheKey(title, artist))
    }

    /** Warm the cache for a track in the background (call when playback starts). */
    fun prefetch(title: String, artist: String, album: String, durationSec: Int = 0) {
        if (title.isBlank()) return
        val key = cacheKey(title, artist)
        val cached = cache[key]
        if (cached is Lyrics) return
        if (cached is Miss && System.currentTimeMillis() - cached.at < MISS_RETRY_MS) return
        // Disk cache is already warm — populate in-memory cache without network.
        LyricsCachePref.get(MyApplication.instance, key)?.takeUnless { it.expired }?.let { disk ->
            cache[key] = disk.lyrics
            return
        }
        prefetchScope.launch { runCatching { fetch(title, artist, album, durationSec) } }
    }

    suspend fun fetch(title: String, artist: String, album: String, durationSec: Int): Lyrics? {
        val key = cacheKey(title, artist)
        CustomLyricsPref.get(MyApplication.instance, key)?.let { return parseCustom(it) }
        when (val cached = cache[key]) {
            is Lyrics -> return cached
            is Miss -> if (System.currentTimeMillis() - cached.at < MISS_RETRY_MS) return null
        }

        // 2nd-level cache: disk (survives process death). Spotify's lyrics never expire;
        // LRCLIB's do, but an expired copy still serves when there is nothing newer.
        val ctx = MyApplication.instance
        val disk = LyricsCachePref.get(ctx, key)
        if (disk != null && !disk.expired) {
            cache[key] = disk.lyrics
            return disk.lyrics
        }

        val track = tracks[songKey(title, artist)]
        val seconds = track?.durationSec?.takeIf { it > 0 } ?: durationSec

        // 1) Spotify's own color-lyrics — the exact synced lyrics the official app
        //    shows, keyed by track id, so no title/artist matching can go wrong.
        val fromSpotify = track?.let { spotifyLyrics(it.id) }
        fromSpotify?.getOrNull()?.let { lyrics ->
            cache[key] = lyrics
            LyricsCachePref.put(ctx, key, lyrics, expiresAt = Long.MAX_VALUE)
            return lyrics
        }

        // 2) LRCLIB, only when it is clearly the same song.
        // 3) KuGou, with the same requirement.
        val found = fromLrcLib(title, artist, album, seconds) ?: fromKuGou(title, artist, seconds)
        if (found == null) {
            if (disk != null) {
                cache[key] = disk.lyrics
                return disk.lyrics
            }
            // A concurrent request may have found them meanwhile.
            (cache[key] as? Lyrics)?.let { return it }
            cache[key] = Miss()
            return null
        }
        cache[key] = found
        // If Spotify just failed (no "has no lyrics" answer), ask it again soon.
        val spotifyHasNone = (fromSpotify?.exceptionOrNull() as? Spotify.SpotifyException)?.statusCode == 404
        val ttl = if (spotifyHasNone) LRCLIB_TTL_MS else RETRY_SPOTIFY_TTL_MS
        LyricsCachePref.put(ctx, key, found, expiresAt = System.currentTimeMillis() + ttl)
        return found
    }

    private const val LRCLIB_TTL_MS = 30L * 24 * 60 * 60_000
    private const val RETRY_SPOTIFY_TTL_MS = 24L * 60 * 60_000

    private suspend fun spotifyLyrics(trackId: String): Result<Lyrics> {
        // The web token expires hourly — refresh before hitting color-lyrics.
        runCatching { SpotifyTokenProvider.ensureToken(MyApplication.instance) }
        return Spotify.lyrics(trackId)
            .map { sp -> Lyrics(lines = sp.lines.map { LyricLine(it.startMs, it.words) }, synced = sp.synced) }
            .onFailure { Log.d("LyricsApi", "spotify lyrics miss for $trackId: ${it.message}") }
    }

    private suspend fun fromKuGou(title: String, artist: String, seconds: Int): Lyrics? {
        val lrc = KuGouLyricsProvider.getLyrics(title, artist, TrackMatcher.coreTitle(title), seconds) ?: return null
        return parseLrc(lrc).takeIf { it.isNotEmpty() }?.let { Lyrics(it, synced = true) }
    }

    /**
     * Downloaded songs must have their lyrics without a connection: look for the ones
     * missing, a few at a time. A song with no lyrics anywhere is retried weekly.
     */
    suspend fun fillDownloads(context: android.content.Context) {
        val tried = context.getSharedPreferences("LyricsDownloadsTried", android.content.Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        com.music.spotui.data.preferences.getDownloadedEntries(context)
            .map { it.first }
            .filter { it.title.isNotBlank() && now - tried.getLong(it.id.toString(), 0L) > DOWNLOAD_RETRY_MS }
            .filter { song ->
                val key = song.spotifyTrackId.takeIf { it.isNotBlank() }?.let { "spotify:$it" }
                    ?: cacheKey(song.title, song.singer)
                LyricsCachePref.get(context, key) == null
            }
            .take(MAX_DOWNLOADS_PER_LAUNCH)
            .forEach { song ->
                if (cm.activeNetwork == null) return
                registerTracks(listOf(song))
                val lyrics = fetch(song.title, song.singer, song.album, song.durationMs / 1000)
                if (lyrics == null && cm.activeNetwork != null) {
                    tried.edit().putLong(song.id.toString(), now).apply()
                }
                kotlinx.coroutines.delay(1_500)
            }
    }

    private const val DOWNLOAD_RETRY_MS = 7L * 24 * 60 * 60_000
    private const val MAX_DOWNLOADS_PER_LAUNCH = 60

    private suspend fun fromLrcLib(title: String, artist: String, album: String, seconds: Int): Lyrics? =
        kotlinx.coroutines.coroutineScope {
            val primaryArtist = artist.substringBefore(",").trim()
            // Without decorations ("Remastered"), but still the remix if it is a remix.
            val core = TrackMatcher.coreTitle(title)
            // Exact get + search fired CONCURRENTLY: serial fallbacks stacked timeouts.
            val exact = async(kotlinx.coroutines.Dispatchers.IO) { getExact(core, primaryArtist, album, seconds) }
            val fuzzy = async(kotlinx.coroutines.Dispatchers.IO) { search(core, title, artist, seconds) }
            (exact.await() ?: fuzzy.await())?.let { return@coroutineScope it }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                // The artist may be spelled differently on LRCLIB (transliterations…).
                searchTitleOnly(core, title, artist, seconds)
            }
        }

    private fun getExact(title: String, artist: String, album: String, durationSec: Int): Lyrics? {
        val url = buildString {
            append("$BASE/get?")
            append("track_name=").append(enc(title))
            append("&artist_name=").append(enc(artist))
            if (album.isNotBlank()) append("&album_name=").append(enc(album))
            if (durationSec > 0) append("&duration=").append(durationSec)
        }
        val body = httpGet(url) ?: return null
        return runCatching {
            JSONObject(body).takeIf {
                LyricsMatcher.isSameSong(
                    title = title,
                    artist = artist,
                    durationSec = durationSec,
                    candidateTitle = it.textOrNull("trackName").orEmpty(),
                    candidateArtist = it.textOrNull("artistName").orEmpty(),
                    candidateDurationSec = it.optDouble("duration", 0.0),
                )
            }?.let(::parse)
        }.getOrNull()
    }

    private fun search(query: String, title: String, artist: String, durationSec: Int): Lyrics? =
        searchUrl(
            "$BASE/search?track_name=${enc(query)}&artist_name=${enc(artist.substringBefore(",").trim())}",
            title, artist, durationSec,
        )

    private fun searchTitleOnly(query: String, title: String, artist: String, durationSec: Int): Lyrics? =
        searchUrl("$BASE/search?track_name=${enc(query)}", title, artist, durationSec)

    private fun searchUrl(url: String, title: String, artist: String, durationSec: Int): Lyrics? {
        val body = httpGet(url) ?: return null
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return null
        // Among the candidates that are this song: synced first, then closest length.
        return (0 until arr.length())
            .mapNotNull { arr.optJSONObject(it) }
            .filter {
                LyricsMatcher.isSameSong(
                    title = title,
                    artist = artist,
                    durationSec = durationSec,
                    candidateTitle = it.textOrNull("trackName").orEmpty(),
                    candidateArtist = it.textOrNull("artistName").orEmpty(),
                    candidateDurationSec = it.optDouble("duration", 0.0),
                )
            }
            .sortedWith(
                compareBy<JSONObject> { if (it.textOrNull("syncedLyrics") != null) 0 else 1 }
                    .thenBy { if (durationSec > 0) kotlin.math.abs(it.optDouble("duration", 0.0) - durationSec) else 0.0 },
            )
            .firstNotNullOfOrNull { runCatching { parse(it) }.getOrNull() }
    }

    // LRCLIB sends JSON null (e.g. instrumentals) and Android's optString turns it
    // into the text "null", which used to be shown as the lyrics.
    private fun JSONObject.textOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun parse(o: JSONObject): Lyrics? {
        val synced = o.textOrNull("syncedLyrics")
        if (synced != null) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) return Lyrics(lines, synced = true)
        }
        val plain = o.textOrNull("plainLyrics") ?: return null
        val lines = plain.split("\n").map { LyricLine(0L, it) }
        return Lyrics(lines, synced = false)
    }

    // LRC: each line is "[mm:ss.xx] text" (a line may carry multiple timestamps).
    private val lrcTag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private fun parseLrc(lrc: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (raw in lrc.split("\n")) {
            val tags = lrcTag.findAll(raw).toList()
            if (tags.isEmpty()) continue
            val text = raw.substring(tags.last().range.last + 1).trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out.add(LyricLine(min * 60_000 + sec * 1_000 + ms, text))
            }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun httpGet(spec: String): String? = runCatching {
        val conn = (URL(spec).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode != 200) {
                Log.d("LyricsApi", "HTTP ${conn.responseCode} for $spec")
                return null
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrElse { Log.e("LyricsApi", "request failed", it); null }
}
