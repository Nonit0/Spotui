package com.music.spotui.data.api

import android.content.Context
import android.util.Log
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.models.SpotifyAlbum
import com.metrolist.spotify.models.SpotifyArtist
import com.metrolist.spotify.models.SpotifyTrack
import com.music.spotui.data.cache.SongListCache
import com.music.spotui.data.cache.SongListMerge
import com.music.spotui.data.entity.AlbumsModel
import com.music.spotui.data.entity.PodcastModel
import com.music.spotui.data.entity.ArtistOverviewModel
import com.music.spotui.data.entity.ArtistTrackUi
import com.metrolist.spotify.models.SpotifyHomeFeedItem
import com.music.spotui.data.entity.ArtistsModel
import com.music.spotui.data.entity.HomeFeedModel
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.HomeSection
import com.music.spotui.data.entity.SearchResults
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.PlaylistSortOption
import com.music.spotui.data.preferences.getPlaylistSortOption
import com.music.spotui.data.preferences.isPlaylistSortDescending
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/**
 * Spotify-backed replacement for the original Firebase Firestore data source.
 * Preserves the original `Flow<Response<List<...>>>` contract so the existing
 * ViewModels / UI keep working unchanged.
 *
 * Metadata (albums, artists, songs) comes from Spotify's web API; actual audio
 * is resolved from YouTube at playback time (see SongPlayer), so [SongsModel.url]
 * carries a stable playback key with the Spotify id plus the title/artist search
 * text, rather than a direct stream URL.
 */
class Api @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private fun stableId(key: String): Int = key.hashCode() and 0x7fffffff

    /**
     * Process-level cache for the Home feeds. The Home ViewModel is recreated on
     * every navigation back to Home and would otherwise re-hit the network each
     * time (slow). Once loaded we emit the cached result instantly, then refresh
     * in the background so the list stays fresh without blocking the UI.
     */
    companion object HomeCache {
        /** Sentinel id for the special pinned "Liked Songs" library entry. */
        const val LIKED_SONGS_ID = "liked-songs"
        /** Sentinel id for the special pinned "Downloaded" library entry. */
        const val DOWNLOADS_ID = "downloaded-offline"
        /** Songs requested per page when loading a playlist or Liked Songs. */
        private const val SONGS_PAGE_SIZE = 200
        // Album of each track seen this session, so "Go to album" does not guess by name.
        private val albumIds = java.util.concurrent.ConcurrentHashMap<String, String>()

        fun albumIdOf(trackId: String): String? = albumIds[trackId]

        private const val ARTIST_SONGS_PARALLEL = 4

        // Last artist played in full, so pressing play again does not ask for everything again.
        @Volatile private var artistSongsCache: Pair<String, List<SongsModel>>? = null
        /** Pause between pages when re-reading in full a playlist already on screen. */
        private const val BACKGROUND_PAGE_DELAY_MS = 400L

        @Volatile var albums: List<AlbumsModel>? = null
        @Volatile var artists: List<ArtistsModel>? = null
        @Volatile var home: HomeFeedModel? = null
        @Volatile var library: List<com.music.spotui.data.entity.LibraryEntry>? = null

        private val playlistSongsCache = java.util.concurrent.ConcurrentHashMap<String, List<SongsModel>>()
        private val playlistDetailCache = java.util.concurrent.ConcurrentHashMap<String, AlbumsModel>()

        fun getPlaylistSongs(id: String): List<SongsModel>? = playlistSongsCache[cleanId(id)]
        fun setPlaylistSongs(id: String, songs: List<SongsModel>) {
            playlistSongsCache[cleanId(id)] = songs
        }
        fun getPlaylistDetail(id: String): AlbumsModel? = playlistDetailCache[cleanId(id)]
        fun setPlaylistDetail(id: String, album: AlbumsModel) {
            playlistDetailCache[cleanId(id)] = album
        }
        fun invalidatePlaylist(id: String) {
            val key = cleanId(id)
            playlistSongsCache.remove(key)
            playlistDetailCache.remove(key)
        }

        fun cleanId(id: String): String =
            id.removePrefix("spotify:playlist:")
              .removePrefix("spotify:album:")
              .removePrefix("playlist:")
              .removePrefix("album:")
              .trim()

        /** Drop all cached feeds (e.g. on logout / account switch). */
        fun clear() {
            albums = null; artists = null; home = null; library = null
            playlistSongsCache.clear()
            playlistDetailCache.clear()
            SongListCache.clear()
        }
    }

    private fun SpotifyTrack.toSongModel(): SongsModel {
        val singer = artists.joinToString(", ") { it.name }
        val cover = album?.images?.firstOrNull()?.url ?: ""
        isrc?.takeIf { it.isNotBlank() }?.let {
            com.music.spotui.di.SongPlayer.registerIsrc(id, it)
        }
        album?.id?.takeIf { it.isNotBlank() }?.let { albumIds[id] = it }
        return SongsModel(
            id = stableId("track:$id"),
            title = name.take(128),
            album = album?.name ?: "",
            singer = singer,
            coverUri = cover,
            // Playback resolves the search text in this key against YouTube, but
            // keeps the Spotify id in the cache key so same-named tracks do not
            // reuse each other's stream.
            url = com.music.spotui.di.SongPlayer.buildSpotifyPlayQuery(id, name, singer),
            spotifyTrackId = id,
            explicit = explicit,
            durationMs = durationMs,
            artistIds = artists.joinToString(",") { it.id.orEmpty() },
        )
    }

    private fun SpotifyAlbum.toAlbumModel(): AlbumsModel = AlbumsModel(
        id = stableId("album:$id"),
        artists = artists.joinToString(", ") { it.name },
        coverUri = images.firstOrNull()?.url ?: "",
        name = name,
        time = releaseDate ?: "",
        type = albumType.orEmpty(),
        spotifyId = id,
    )

    private fun SpotifyArtist.toArtistModel(): ArtistsModel = ArtistsModel(
        name = name,
        coverUri = images.firstOrNull()?.url ?: "",
        id = id,
    )

    suspend fun getAlbums(): Flow<Response<List<AlbumsModel>>> = flow {
        HomeCache.albums?.let { emit(Response.Success(it)) } ?: emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            if (HomeCache.albums == null) emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            return@flow
        }
        Spotify.newReleases(limit = 20).fold(
            onSuccess = { resp ->
                val list = resp.albums?.items.orEmpty().map { it.toAlbumModel() }
                HomeCache.albums = list
                emit(Response.Success(list))
            },
            onFailure = {
                Log.e("Api", "getAlbums failed", it)
                if (HomeCache.albums == null) emit(Response.Error(it.message ?: "error"))
            },
        )
    }

    /** Artists the user follows on Spotify (library "Artists" filter). */
    suspend fun getFollowedArtists(): List<ArtistsModel> {
        if (!SpotifyTokenProvider.ensureToken(context)) return emptyList()
        return fetchAllPages { offset -> Spotify.myArtists(limit = 50, offset = offset) }
            .map { it.toArtistModel() }
            .also { if (it.isEmpty()) Log.d("Api", "getFollowedArtists: none") }
    }

    suspend fun getArtists(): Flow<Response<List<ArtistsModel>>> = flow {
        HomeCache.artists?.let { emit(Response.Success(it)) } ?: emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            if (HomeCache.artists == null) emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            return@flow
        }
        Spotify.topArtists(limit = 20).fold(
            onSuccess = { paging ->
                val list = paging.items.map { it.toArtistModel() }
                HomeCache.artists = list
                emit(Response.Success(list))
            },
            onFailure = {
                Log.e("Api", "getArtists failed", it)
                if (HomeCache.artists == null) emit(Response.Error(it.message ?: "error"))
            },
        )
    }

    suspend fun getSongs(): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        Spotify.topTracks(limit = 50).fold(
            onSuccess = { paging -> emit(Response.Success(paging.items.map { it.toSongModel() })) },
            onFailure = { Log.e("Api", "getSongs failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /**
     * Personalized Spotify home feed (the `home` GQL operation) — the real
     * landing page: "Your top mixes", "Jump back in", "Your favorite artists",
     * etc. Process-cached like the other home feeds for instant re-entry.
     */
    suspend fun getHomeFeed(): Flow<Response<HomeFeedModel>> = flow {
        HomeCache.home?.let { emit(Response.Success(it)) } ?: emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            if (HomeCache.home == null) emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            return@flow
        }
        Spotify.home(sectionItemsLimit = 20).fold(
            onSuccess = { feed ->
                val sections = feed.sections.mapNotNull { section ->
                    // The GQL feed can repeat an item inside one section (and
                    // repeat whole sections, e.g. two "New releases" rows) —
                    // that showed up as duplicated album cards on Home.
                    val items = section.items
                        .distinctBy { it.uri }
                        .mapNotNull { it.toHomeItem() }
                        .distinctBy { item ->
                            when (item) {
                                is HomeItem.Playlist -> "playlist:" + (cleanId(item.id).ifBlank { item.name.trim().lowercase() })
                                is HomeItem.Album -> "album:" + item.name.trim().lowercase() + "|" + item.artists.trim().lowercase()
                                is HomeItem.Artist -> "artist:" + (cleanId(item.id).ifBlank { item.name.trim().lowercase() })
                            }
                        }
                    if (items.isEmpty()) null
                    else HomeSection(title = section.title ?: "", items = items)
                }.distinctBy { it.title.lowercase().ifBlank { it.hashCode().toString() } }
                val model = HomeFeedModel(greeting = feed.greeting ?: "", sections = sections)
                HomeCache.home = model
                emit(Response.Success(model))
            },
            onFailure = {
                Log.e("Api", "getHomeFeed failed", it)
                if (HomeCache.home == null) emit(Response.Error(it.message ?: "error"))
            },
        )
    }

    private fun SpotifyHomeFeedItem.toHomeItem(): HomeItem? = when (this) {
        is SpotifyHomeFeedItem.Album -> HomeItem.Album(
            name = name,
            imageUrl = imageUrl ?: "",
            subtitle = artists.joinToString(", ") { it.name }.ifBlank { "Album" },
            artists = artists.joinToString(", ") { it.name },
            id = id,
        )
        is SpotifyHomeFeedItem.Artist -> HomeItem.Artist(
            name = name,
            imageUrl = imageUrl ?: "",
            id = id,
        )
        is SpotifyHomeFeedItem.Playlist -> HomeItem.Playlist(
            name = name,
            imageUrl = imageUrl ?: "",
            subtitle = (madeForUsername ?: ownerName)?.let { "Playlist • $it" } ?: "Playlist",
            id = id,
        )
    }

    /**
     * Live track search via Spotify's GraphQL search (not the rate-limited
     * personalized endpoints). Blank query yields an empty list.
     */
    suspend fun searchTracks(query: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (query.isBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        Spotify.search(query, types = listOf("track"), limit = 30).fold(
            onSuccess = { res -> emit(Response.Success(res.tracks?.items.orEmpty().map { it.toSongModel() })) },
            onFailure = { Log.e("Api", "searchTracks failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /**
     * Combined search: tracks + albums + artists in a single GraphQL call
     * (searchDesktop, not rate-limited). Powers the Search screen so users can
     * find albums and artists, not just songs.
     */
    suspend fun searchEverything(query: String): Flow<Response<SearchResults>> = flow {
        emit(Response.Loading())
        if (query.isBlank()) {
            emit(Response.Success(SearchResults())); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        Spotify.search(query, types = listOf("track", "album", "artist"), limit = 20).fold(
            onSuccess = { res ->
                // Podcasts come in the same searchDesktop response. The REST catalog
                // search is only a fallback (it is rate-limited, 429) and best-effort —
                // a failure there must not blank out the music results.
                var shows = res.shows?.items.orEmpty()
                var episodes = res.episodes?.items.orEmpty()
                if (shows.isEmpty() && episodes.isEmpty()) {
                    Spotify.searchPodcasts(query, limit = 12)
                        .onFailure { Log.e("Api", "searchPodcasts FAILED: ${it.message}", it) }
                        .getOrNull()
                        ?.let { shows = it.shows?.items.orEmpty(); episodes = it.episodes?.items.orEmpty() }
                }
                Log.d("Api", "podcasts: shows=${shows.size} episodes=${episodes.size}")
                emit(Response.Success(SearchResults(
                    songs = res.tracks?.items.orEmpty().map { it.toSongModel() },
                    albums = res.albums?.items.orEmpty().map { it.toAlbumModel() },
                    artists = res.artists?.items.orEmpty().map { it.toArtistModel() },
                    shows = shows.map { it.toPodcastModel() },
                    episodes = episodes.map { it.toEpisodeSongModel(null) },
                )))
            },
            onFailure = { Log.e("Api", "searchEverything failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /** A podcast show's episodes, as playable [SongsModel] (url = "episode:<id>"). */
    suspend fun getShowEpisodes(showId: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        val show = Spotify.show(showId).getOrNull()
        Spotify.showEpisodes(showId, limit = 50).fold(
            onSuccess = { paging ->
                emit(Response.Success(paging.items.map { it.toEpisodeSongModel(show?.name) }))
            },
            onFailure = { Log.e("Api", "getShowEpisodes failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /** Show header (name/publisher/cover) for the detail screen. */
    suspend fun getShow(showId: String): PodcastModel? {
        if (!SpotifyTokenProvider.ensureToken(context)) return null
        return Spotify.show(showId).getOrNull()?.toPodcastModel()
    }

    private fun com.metrolist.spotify.models.SpotifyShow.toPodcastModel() = PodcastModel(
        id = id,
        name = name,
        publisher = publisher,
        coverUri = images.firstOrNull()?.url ?: "",
    )

    private fun com.metrolist.spotify.models.SpotifyEpisode.toEpisodeSongModel(showName: String?): SongsModel {
        val subtitle = show?.name ?: showName ?: "Podcast"
        return SongsModel(
            id = stableId("episode:$id"),
            title = name,
            album = subtitle,
            singer = subtitle,
            coverUri = images.firstOrNull()?.url ?: (show?.images?.firstOrNull()?.url ?: ""),
            url = "episode:$id",
        )
    }

    /**
     * Spotify's recommendation engine: given a few seed track ids (the tracks the
     * user is currently/recently playing), returns a list of recommended tracks to
     * extend the queue with — i.e. the "autoplay radio" that keeps music going once
     * a playlist/album ends. Up to 5 seeds are allowed by Spotify; we cap there.
     * Returns an empty list on failure so callers can simply fall back to looping.
     */
    suspend fun getRecommendations(seedTrackIds: List<String>): List<SongsModel> {
        val seeds = seedTrackIds.filter { it.isNotBlank() }.distinct()
        if (seeds.isEmpty()) return emptyList()
        if (!SpotifyTokenProvider.ensureToken(context)) return emptyList()
        val seedId = seeds.last()
        // Primary: the exact radio the Spotify web player queues after this track —
        // the inspiredby-mix station playlist. This IS Spotify's real queue, so the
        // continuation matches what open.spotify.com would play next.
        Spotify.trackRadio(seedId).getOrNull()
            ?.filter { it.id != seedId }
            ?.takeIf { it.isNotEmpty() }
            ?.let { radio -> return radio.map { it.toSongModel() } }
        Log.w("Api", "track radio empty — trying native recommender")
        // Fallback 1: Spotify's own recommender (the SEO "recommended tracks" GQL op).
        // Still Spotify's real backend, so it beats any local heuristic when available.
        Spotify.recommendedTracks(seedId).getOrNull()?.takeIf { it.isNotEmpty() }?.let { native ->
            return native.map { it.toSongModel() }
        }
        Log.w("Api", "native recommender empty — trying artist radio")
        val seedTrack = Spotify.track(seedId).getOrNull()
            ?: return emptyList<SongsModel>().also { Log.w("Api", "getRecommendations: seed track unresolved") }

        // Fallback 2: artist radio built purely from GQL endpoints (seed artist top
        // tracks + related artists' top tracks). Unlike the heuristic engine this does
        // NOT depend on me/top/tracks|artists, which are frequently HTTP 429 rate-limited
        // with the web token — so it keeps working when the profile-based engine can't.
        artistRadio(seedTrack).takeIf { it.isNotEmpty() }?.let { radio ->
            return radio.map { it.toSongModel() }
        }

        Log.w("Api", "artist radio empty — falling back to heuristic engine")
        // Fallback 3: profile-based heuristic engine (best-personalized but needs top data).
        return com.music.spotui.data.recommendation.SpotifyRecommendationEngine
            .getRecommendations(seedTrack, limit = 25)
            .map { it.toSongModel() }
            .ifEmpty { emptyList<SongsModel>().also { Log.w("Api", "getRecommendations returned no tracks") } }
    }

    /**
     * A reliable "song radio" from a seed track using only GQL endpoints (not the
     * rate-limited REST top-data ones): the seed artist's top tracks plus the top
     * tracks of related artists, deduped and shuffled. Mirrors how tapping a single
     * song on Spotify continues into similar music.
     */
    private suspend fun artistRadio(seedTrack: SpotifyTrack): List<SpotifyTrack> {
        val seedArtistId = seedTrack.artists.firstOrNull()?.id ?: return emptyList()
        val out = mutableListOf<SpotifyTrack>()
        val seen = mutableSetOf(seedTrack.id)
        fun add(tracks: List<SpotifyTrack>?, cap: Int) {
            tracks.orEmpty().asSequence()
                .filter { it.id.isNotEmpty() && seen.add(it.id) }
                .take(cap)
                .forEach { out.add(it) }
        }
        add(Spotify.artistTopTracks(seedArtistId).getOrNull()?.tracks, cap = 10)
        Spotify.artistRelatedArtists(seedArtistId).getOrNull().orEmpty().take(6).forEach { related ->
            related.id.takeIf { it.isNotEmpty() }?.let { rid ->
                add(Spotify.artistTopTracks(rid).getOrNull()?.tracks, cap = 5)
            }
        }
        return out.shuffled().take(30)
    }

    /**
     * Loads the curated playlists for a Browse category/genre. Real Spotify opens
     * a genre catalogue (a page of playlists) rather than running a keyword song
     * search — we approximate that by searching playlists for the genre name and
     * presenting them as a grid the user can open. Returns LibraryEntry rows so
     * the Category screen can reuse the existing playlist row/tile rendering.
     */
    suspend fun getCategoryPlaylists(genre: String): Flow<Response<List<com.music.spotui.data.entity.LibraryEntry>>> = flow {
        emit(Response.Loading())
        if (genre.isBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        Spotify.search(genre, types = listOf("playlist"), limit = 24).fold(
            onSuccess = { res ->
                val mapped = res.playlists?.items.orEmpty().map { p ->
                    com.music.spotui.data.entity.LibraryEntry(
                        spotifyId = p.id,
                        name = p.name,
                        subtitle = "Playlist" + (p.owner?.displayName?.let { " • $it" } ?: ""),
                        coverUri = p.images.firstOrNull()?.url ?: "",
                        isPlaylist = true,
                    )
                }.distinctBy { cleanId(it.spotifyId).ifBlank { it.name.trim().lowercase() } }
                emit(Response.Success(mapped))
            },
            onFailure = { Log.e("Api", "getCategoryPlaylists failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /**
     * Loads an artist's top tracks. The UI navigates by artist *name*, so we
     * resolve the artist via GraphQL search, then fetch its top tracks via the
     * GraphQL queryArtistOverview endpoint (neither is rate-limited).
     */
    suspend fun getArtistSongs(artistName: String): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (artistName.isBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        val artist = Spotify.search(artistName, types = listOf("artist"), limit = 1).getOrNull()
            ?.artists?.items?.firstOrNull()
        val artistId = artist?.id
        if (artistId.isNullOrBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        val artistCover = artist.images.firstOrNull()?.url ?: ""
        Spotify.artistTopTracks(artistId).fold(
            onSuccess = { resp ->
                emit(Response.Success(resp.tracks.map { track ->
                    val song = track.toSongModel()
                    // GQL top-tracks often omit album art — fall back to the artist image.
                    if (song.coverUri.isBlank()) song.copy(coverUri = artistCover) else song
                }))
            },
            onFailure = { Log.e("Api", "getArtistSongs failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /**
     * Loads the full Spotify-style artist page (header, monthly listeners, bio,
     * popular tracks with play counts, discography, related artists) in one GQL
     * round-trip. When the caller knows the exact Spotify artist id it is used
     * directly; otherwise the name is resolved via search (fuzzy — a query like
     * "RAM" may resolve to "Rammstein", so ids are strongly preferred).
     */
    suspend fun getArtistOverview(artistName: String, knownArtistId: String = ""): Flow<Response<ArtistOverviewModel>> = flow {
        emit(Response.Loading())
        if (artistName.isBlank() && knownArtistId.isBlank()) {
            emit(Response.Success(ArtistOverviewModel(name = artistName))); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated — set sp_dc cookie")); return@flow
        }
        val knownId = if (knownArtistId.isNotBlank()) knownArtistId
                      else if (artistName.matches(Regex("^[a-zA-Z0-9]{22}$"))) artistName
                      else ""
        val artist = if (knownId.isBlank()) {
            // Prefer an EXACT name match among the top hits — the first fuzzy
            // hit for a short name like "RAM" can be a different artist entirely.
            val hits = Spotify.search(artistName, types = listOf("artist"), limit = 5).getOrNull()
                ?.artists?.items.orEmpty()
            hits.firstOrNull { it.name.equals(artistName, ignoreCase = true) } ?: hits.firstOrNull()
        } else null
        val artistId = knownId.ifBlank { artist?.id.orEmpty() }
        if (artistId.isBlank()) {
            emit(Response.Error("Artist not found")); return@flow
        }
        val searchCover = artist?.images?.firstOrNull()?.url ?: ""

        val playlistName = artistName.ifBlank { artist?.name.orEmpty() }
        val featuringPlaylist = try {
            var searchRes = Spotify.search("Featuring $playlistName", types = listOf("playlist"), limit = 10).getOrNull()
            var list = searchRes?.playlists?.items.orEmpty()
            var match = list.firstOrNull {
                it.name.equals("Featuring $playlistName", ignoreCase = true) ||
                it.name.equals("This Is $playlistName", ignoreCase = true)
            } ?: list.firstOrNull {
                it.name.contains("Featuring $playlistName", ignoreCase = true) ||
                it.name.contains("This Is $playlistName", ignoreCase = true)
            }
            if (match == null) {
                searchRes = Spotify.search("This Is $playlistName", types = listOf("playlist"), limit = 10).getOrNull()
                list = searchRes?.playlists?.items.orEmpty()
                match = list.firstOrNull {
                    it.name.equals("Featuring $playlistName", ignoreCase = true) ||
                    it.name.equals("This Is $playlistName", ignoreCase = true)
                } ?: list.firstOrNull {
                    it.name.contains("Featuring $playlistName", ignoreCase = true) ||
                    it.name.contains("This Is $playlistName", ignoreCase = true)
                } ?: list.firstOrNull()
            }
            match?.let {
                com.music.spotui.data.entity.LibraryEntry(
                    spotifyId = it.id,
                    name = it.name,
                    subtitle = "Playlist" + (it.owner?.displayName?.let { owner -> " • $owner" } ?: ""),
                    coverUri = it.images.firstOrNull()?.url ?: "",
                    isPlaylist = true,
                )
            }
        } catch (e: Exception) {
            null
        }

        Spotify.artistOverview(artistId).fold(
            onSuccess = { o ->
                val avatar = o.avatarImages.firstOrNull()?.url?.ifBlank { null } ?: searchCover
                val header = o.headerImages.firstOrNull()?.url?.ifBlank { null } ?: avatar
                emit(Response.Success(ArtistOverviewModel(
                    id = o.id,
                    name = o.name.ifBlank { artistName },
                    verified = o.verified,
                    monthlyListeners = o.monthlyListeners,
                    biography = o.biography,
                    headerImage = header,
                    avatarImage = avatar,
                    topTracks = o.topTracks.map { t ->
                        val song = t.track.toSongModel()
                        ArtistTrackUi(
                            song = if (song.coverUri.isBlank()) song.copy(coverUri = avatar) else song,
                            playcount = t.playcount,
                        )
                    },
                    popularReleases = o.popularReleases.map { it.toAlbumModel() },
                    appearsOn = o.appearsOn.map { it.toAlbumModel() },
                    relatedArtists = o.relatedArtists.map { it.toArtistModel() },
                    featuringPlaylist = featuringPlaylist,
                )))
            },
            onFailure = { Log.e("Api", "getArtistOverview failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /**
     * Every song of an artist, release by release (newest first), without the copies a
     * single and its album share. [knownReleases] is used if the full list is not available.
     * Songs of compilations where the artist does not take part are left out.
     */
    suspend fun getArtistAllSongs(artistId: String, knownReleases: List<String>): List<SongsModel> {
        artistSongsCache?.let { (id, songs) -> if (id == artistId) return songs }
        if (artistId.isBlank() || !SpotifyTokenProvider.ensureToken(context)) return emptyList()
        val listed = Spotify.artistReleaseIds(artistId)
            .onFailure { Log.w("Api", "artist discography not available: ${it.message}") }
            .getOrNull().orEmpty()
        val releases = (listed + knownReleases).filter { it.isNotBlank() }.distinct()
        val limit = kotlinx.coroutines.sync.Semaphore(ARTIST_SONGS_PARALLEL)
        var failed = false
        val tracks = kotlinx.coroutines.coroutineScope {
            releases.map { release ->
                async {
                    limit.withPermit {
                        Spotify.albumTracks(release).onFailure { failed = true }.getOrNull().orEmpty()
                    }
                }
            }.awaitAll().flatten()
        }
        val songs = tracks
            .filter { t -> t.artists.any { it.id == artistId } }
            .map { it.toSongModel() }
            .distinctBy { "${it.title.trim().lowercase()}|${it.singer.lowercase()}" }
        if (!failed && songs.isNotEmpty()) artistSongsCache = artistId to songs
        return songs
    }

    /** Every release id of an artist (newest first), or null if they could not be read now. */
    suspend fun getArtistReleaseIds(artistId: String): List<String>? {
        if (artistId.isBlank() || !SpotifyTokenProvider.ensureToken(context)) return null
        return Spotify.artistReleaseIds(artistId).getOrNull()
    }

    /**
     * The songs by [artistId] on the given [releaseIds] (IT-86: only the new releases are read,
     * not the whole discography). Returns them with the releases that were read without error,
     * so the caller only forgets about those.
     */
    suspend fun getArtistReleaseSongs(
        artistId: String,
        releaseIds: List<String>,
    ): Pair<List<SongsModel>, List<String>> {
        if (releaseIds.isEmpty() || !SpotifyTokenProvider.ensureToken(context)) return emptyList<SongsModel>() to emptyList()
        val limit = kotlinx.coroutines.sync.Semaphore(ARTIST_SONGS_PARALLEL)
        val read = kotlinx.coroutines.coroutineScope {
            releaseIds.map { release ->
                async { limit.withPermit { release to Spotify.albumTracks(release).getOrNull() } }
            }.awaitAll()
        }
        val songs = read.flatMap { it.second.orEmpty() }
            .filter { t -> t.artists.any { it.id == artistId } }
            .map { it.toSongModel() }
            .distinctBy { "${it.title.trim().lowercase()}|${it.singer.lowercase()}" }
        return songs to read.filter { it.second != null }.map { it.first }
    }

    /**
     * Loads the actual track list for an album: by its Spotify id when known, or else
     * resolving its name via search. Uses GraphQL endpoints (not rate-limited).
     */
    suspend fun getAlbumSongs(albumName: String, artist: String = "", albumId: String = ""): Flow<Response<List<SongsModel>>> = flow {
        emit(Response.Loading())
        if (albumName.isBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            val col = com.music.spotui.data.preferences.OfflineCollectionsPref.getCollection(context, "album:$albumName|$artist")
            if (col != null) {
                val downloadedSongs = col.songs.filter {
                    com.music.spotui.data.preferences.isDownloaded(context, it.id.toString())
                }
                emit(Response.Success(downloadedSongs))
            } else {
                emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            }
            return@flow
        }
        // Opened by id: never guess another album by its name.
        if (albumId.isNotBlank()) {
            Spotify.album(albumId).fold(
                onSuccess = { emitAlbum(it) },
                onFailure = { Log.e("Api", "getAlbumSongs failed", it); emit(Response.Error(it.message ?: "error")) },
            )
            return@flow
        }
        // If albumName is a Spotify album ID (22-char base62), try fetching directly first.
        val directAlbum = if (albumName.matches(Regex("^[a-zA-Z0-9]{22}$"))) {
            Spotify.album(albumName).getOrNull()
        } else null

        if (directAlbum != null) {
            emitAlbum(directAlbum)
            return@flow
        }

        // Two albums can share a name (different artists). Search the name and,
        // when we know the artist, pick the candidate whose artists match instead
        // of blindly taking the first (most-popular) result.
        val candidates = Spotify.search(
            if (artist.isBlank()) albumName else "$albumName $artist",
            types = listOf("album"),
            limit = 10,
        ).getOrNull()?.albums?.items.orEmpty()
        val foundId = pickAlbum(candidates, albumName, artist)?.id
        if (foundId.isNullOrBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        Spotify.album(foundId).fold(
            onSuccess = { emitAlbum(it) },
            onFailure = { Log.e("Api", "getAlbumSongs failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /** The first tracks of an album at once, and all of them if there are more. */
    private suspend fun kotlinx.coroutines.flow.FlowCollector<Response<List<SongsModel>>>.emitAlbum(album: SpotifyAlbum) {
        val first = album.tracks?.items.orEmpty()
        emit(Response.Success(first.map { it.toSongModel() }))
        if (album.totalTracks > first.size) {
            Spotify.albumTracks(album.id).getOrNull()?.takeIf { it.size > first.size }
                ?.let { all -> emit(Response.Success(all.map { it.toSongModel() })) }
        }
    }

    /**
     * Loads the real track list for a playlist by its Spotify id (daily mixes,
     * Discover Weekly, personalized playlists, etc). Uses the fetchPlaylist GQL
     * endpoint directly — keyed by id, so it returns the *actual* playlist
     * content rather than a best-effort name search.
     *
     * Supports Reverse Offset Fetching: when sorted by "Date added (newest to oldest)"
     * (the default), fetches the newest tracks first (the last chunk) so the user
     * can start listening immediately without UI scroll jumps, loading older chunks in the
     * background.
     */
    suspend fun getPlaylistSongs(playlistId: String, force: Boolean = false): Flow<Response<List<SongsModel>>> = flow {
        val clean = cleanId(playlistId)
        val isLocal = playlistId.startsWith("local_pl_")
        val entry = if (isLocal || clean.isBlank()) null else SongListCache.get(clean)
        val cached = entry?.songs ?: if (isLocal) HomeCache.getPlaylistSongs(clean) else null
        if (cached != null) {
            emit(Response.Success(cached))
        } else {
            emit(Response.Loading())
        }

        if (playlistId.isBlank()) {
            emit(Response.Success(emptyList())); return@flow
        }
        if (playlistId.startsWith("local_pl_")) {
            val local = com.music.spotui.data.preferences.LocalPlaylistPref.getLocalPlaylist(context, playlistId)
            if (local != null) {
                HomeCache.setPlaylistSongs(clean, local.songs)
                emit(Response.Success(local.songs))
                return@flow
            }
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            val col = com.music.spotui.data.preferences.OfflineCollectionsPref.getCollection(context, clean)
            if (col != null) {
                val downloadedSongs = col.songs.filter {
                    com.music.spotui.data.preferences.isDownloaded(context, it.id.toString())
                }
                emit(Response.Success(downloadedSongs))
            } else if (cached == null) {
                emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            }
            return@flow
        }

        val sortOption = getPlaylistSortOption(context, clean)
        val isDesc = isPlaylistSortDescending(context, clean)
        val isReverse = (sortOption == PlaylistSortOption.DATE && isDesc)

        var pageSize = SONGS_PAGE_SIZE
        // Falls back to the old page size if Spotify rejects the big one.
        suspend fun fetchPage(offset: Int, limit: Int = pageSize) =
            Spotify.playlistTracks(clean, limit = limit, offset = offset).let { result ->
                if (result.isSuccess || limit <= 100) return@let result
                pageSize = 100
                Spotify.playlistTracks(clean, limit = 100, offset = offset)
            }

        val startedAt = System.currentTimeMillis()

        // With a copy on disk, reading the end of the playlist (where songs are added)
        // is usually enough to know whether it changed.
        if (entry != null && !force && !entry.isStale(SongListCache.PLAYLIST_FULL_CHECK_MS)) {
            val start = maxOf(0, entry.total - SONGS_PAGE_SIZE / 2)
            val page = fetchPage(start).getOrNull() ?: return@flow // offline: keep the copy
            val tail = page.items.map { it.track?.toSongModel() }
            // Entries dropped while parsing would shift the positions.
            val merged = if (tail.size == page.consumed) {
                SongListMerge.mergeTail(entry.songs, entry.total, tail, start, page.total)
            } else {
                null
            }
            if (merged != null) {
                if (merged.size != entry.songs.size || page.total != entry.total) {
                    SongListCache.put(clean, merged, page.total, entry.verifiedAt, startedAt)
                    emit(Response.Success(merged))
                }
                return@flow
            }
        }

        // Full read: on screen as it arrives the first time, silently (and without
        // hurry) over a copy.
        suspend fun progress(songs: List<SongsModel>) {
            if (cached == null) emit(Response.Success(songs.toList()))
            else if (!force) kotlinx.coroutines.delay(BACKGROUND_PAGE_DELAY_MS)
        }

        val probeResult = if (isReverse) fetchPage(0, limit = 1) else fetchPage(0)
        val probe = probeResult.getOrNull()
        if (probe == null) {
            val error = probeResult.exceptionOrNull()
            Log.e("Api", "getPlaylistSongs probe failed", error)
            if (cached == null) emit(Response.Error(error?.message ?: "error"))
            return@flow
        }
        val total = probe.total
        val songs = mutableListOf<SongsModel>()

        if (!isReverse) {
            songs += probe.items.mapNotNull { it.track?.toSongModel() }
            progress(songs)
            var offset = probe.consumed
            while (offset < total) {
                val page = fetchPage(offset).getOrNull() ?: return@flow
                if (page.consumed == 0) break
                songs += page.items.mapNotNull { it.track?.toSongModel() }
                offset += page.consumed
                progress(songs)
            }
        } else {
            var end = total
            while (end > 0) {
                // Aligned chunk [start, end), read forwards: the server may answer
                // with fewer items than asked for, and no track may be skipped.
                val start = (end - 1) / pageSize * pageSize
                val chunk = mutableListOf<SongsModel>()
                var offset = start
                while (offset < end) {
                    val result = fetchPage(offset, limit = minOf(pageSize, end - offset))
                    val page = result.getOrNull()
                    if (page == null) {
                        if (songs.isEmpty() && cached == null) {
                            emit(Response.Error(result.exceptionOrNull()?.message ?: "error"))
                        }
                        return@flow
                    }
                    if (page.consumed == 0) break
                    chunk += page.items.mapNotNull { it.track?.toSongModel() }
                    offset += page.consumed
                }
                songs.addAll(0, chunk)
                progress(songs)
                end = start
            }
        }
        SongListCache.put(clean, songs, total, System.currentTimeMillis(), startedAt)
        if (cached == null || songs != cached) emit(Response.Success(songs.toList()))
    }

    /**
     * Follows a paged endpoint until every item is fetched, so libraries with
     * more than one page (50+ playlists/albums) load completely.
     */
    private suspend fun <T> fetchAllPages(
        fetch: suspend (offset: Int) -> kotlin.Result<com.metrolist.spotify.models.SpotifyPaging<T>>,
    ): List<T> {
        val first = fetch(0).getOrNull() ?: return emptyList()
        val items = first.items.toMutableList()
        var offset = first.items.size
        while (offset < first.total && first.items.isNotEmpty()) {
            val page = fetch(offset).getOrNull() ?: break
            if (page.items.isEmpty()) break
            items += page.items
            offset += page.items.size
        }
        return items
    }


    private fun deduplicateLibraryEntries(entries: List<com.music.spotui.data.entity.LibraryEntry>): List<com.music.spotui.data.entity.LibraryEntry> {
        return entries.distinctBy { entry ->
            val cid = cleanId(entry.spotifyId)
            val typeKey = if (entry.isPlaylist) "playlist" else "album"
            if (cid == LIKED_SONGS_ID || cid == DOWNLOADS_ID) {
                cid
            } else if (cid.isNotBlank()) {
                "$typeKey:$cid"
            } else {
                "$typeKey:${entry.name.trim().lowercase()}"
            }
        }
    }

    /**
     * "Your Library" — the user's actual saved Spotify albums plus their
     * playlists (followed + created), merged into one list. Uses the libraryV3
     * GQL endpoint (not rate-limited). Process-cached for instant re-entry.
     */
    suspend fun getLibrary(): Flow<Response<List<com.music.spotui.data.entity.LibraryEntry>>> = flow {
        val localEntries = com.music.spotui.data.preferences.LocalPlaylistPref.getLocalPlaylists(context).map { pl ->
            com.music.spotui.data.entity.LibraryEntry(
                spotifyId = pl.id,
                name = pl.name,
                subtitle = "Local Playlist • ${pl.songs.size} song" + (if (pl.songs.size == 1) "" else "s"),
                coverUri = pl.coverUri,
                isPlaylist = true,
                isLocal = true,
            )
        }
        if (HomeCache.library != null) {
            val nonLocal = HomeCache.library!!.filterNot { it.isLocal }
            val likedAndDownloaded = nonLocal.filter { it.spotifyId == LIKED_SONGS_ID || it.spotifyId == DOWNLOADS_ID }
            val restNonLocal = nonLocal.filterNot { it.spotifyId == LIKED_SONGS_ID || it.spotifyId == DOWNLOADS_ID }
            val updatedLibrary = deduplicateLibraryEntries(likedAndDownloaded + localEntries + restNonLocal)
            HomeCache.library = updatedLibrary
            emit(Response.Success(updatedLibrary))
        } else {
            emit(Response.Loading())
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            if (HomeCache.library == null) {
                val liked = com.music.spotui.data.entity.LibraryEntry(
                    spotifyId = LIKED_SONGS_ID,
                    name = "Liked Songs",
                    subtitle = "Playlist • Liked songs",
                    coverUri = "https://misc.scdn.co/liked-songs/liked-songs-640.png",
                    isPlaylist = true,
                )
                val downloaded = com.music.spotui.data.entity.LibraryEntry(
                    spotifyId = DOWNLOADS_ID,
                    name = "Downloaded",
                    subtitle = "Available offline",
                    coverUri = "",
                    isPlaylist = true,
                )
                val offlineEntries = com.music.spotui.data.preferences.OfflineCollectionsPref.getOfflineCollections(context).map { col ->
                    com.music.spotui.data.entity.LibraryEntry(
                        spotifyId = col.id,
                        name = col.name,
                        subtitle = if (col.isPlaylist) "Playlist • Available offline" else "Album • ${col.artists} • Available offline",
                        coverUri = col.coverUri,
                        isPlaylist = col.isPlaylist,
                        artists = col.artists,
                    )
                }
                val offlineLibrary = deduplicateLibraryEntries(listOf(liked, downloaded) + localEntries + offlineEntries)
                HomeCache.library = offlineLibrary
                emit(Response.Success(offlineLibrary))
            } else {
                emit(Response.Success(HomeCache.library!!))
            }
            return@flow
        }
        val albums = fetchAllPages { offset -> Spotify.myAlbums(limit = 50, offset = offset) }.map { a ->
            com.music.spotui.data.entity.LibraryEntry(
                spotifyId = a.id,
                name = a.name,
                subtitle = "Album • " + a.artists.joinToString(", ") { it.name },
                coverUri = a.images.firstOrNull()?.url ?: "",
                isPlaylist = false,
                artists = a.artists.joinToString(", ") { it.name },
            )
        }
        val playlists = fetchAllPages { offset -> Spotify.myPlaylists(limit = 50, offset = offset) }.map { p ->
            com.music.spotui.data.entity.LibraryEntry(
                spotifyId = p.id,
                name = p.name,
                subtitle = "Playlist" + (p.owner?.displayName?.let { " • $it" } ?: ""),
                coverUri = p.images.firstOrNull()?.url ?: "",
                isPlaylist = true,
            )
        }
        // Pin "Liked Songs" first, exactly like the Spotify app.
        val liked = com.music.spotui.data.entity.LibraryEntry(
            spotifyId = LIKED_SONGS_ID,
            name = "Liked Songs",
            subtitle = "Playlist • Liked songs",
            coverUri = "https://misc.scdn.co/liked-songs/liked-songs-640.png",
            isPlaylist = true,
        )
        // Pin a "Downloaded" shortcut to the offline tracks, like Spotify's library.
        val downloaded = com.music.spotui.data.entity.LibraryEntry(
            spotifyId = DOWNLOADS_ID,
            name = "Downloaded",
            subtitle = "Available offline",
            coverUri = "",
            isPlaylist = true,
        )
        val merged = listOf(liked, downloaded) + localEntries + playlists + albums
        val offlineCollections = com.music.spotui.data.preferences.OfflineCollectionsPref.getOfflineCollections(context)
        val additional = offlineCollections.filter { col ->
            val cleanColId = cleanId(col.id)
            merged.none { entry ->
                val cleanEntryId = cleanId(entry.spotifyId)
                (cleanEntryId.isNotBlank() && cleanEntryId == cleanColId) ||
                (entry.isPlaylist == col.isPlaylist && entry.name.equals(col.name, ignoreCase = true) &&
                    (entry.isPlaylist || entry.artists.equals(col.artists, ignoreCase = true)))
            }
        }.map { col ->
            com.music.spotui.data.entity.LibraryEntry(
                spotifyId = col.id,
                name = col.name,
                subtitle = if (col.isPlaylist) "Playlist • Available offline" else "Album • ${col.artists} • Available offline",
                coverUri = col.coverUri,
                isPlaylist = col.isPlaylist,
                artists = col.artists,
            )
        }
        val finalLibrary = deduplicateLibraryEntries(merged + additional)
        HomeCache.library = finalLibrary
        emit(Response.Success(finalLibrary))
    }

    /**
     * The looping Spotify Canvas video URL for a track (or null). Process-cached
     * per track id — including negative results — so the player only fetches once.
     */
    suspend fun getCanvasUrl(trackId: String): String? {
        if (trackId.isBlank()) return null
        CanvasCache.map[trackId]?.let { return it.value }
        if (!SpotifyTokenProvider.ensureToken(context)) return null
        val url = runCatching { Spotify.canvasUrl(trackId) }.getOrNull()
        CanvasCache.map[trackId] = CanvasCache.Entry(url)
        return url
    }

    private object CanvasCache {
        class Entry(val value: String?)
        val map = java.util.concurrent.ConcurrentHashMap<String, Entry>()
    }

    /** The user's Spotify "Liked Songs" (saved tracks) as playable songs. */
    suspend fun getLikedSongs(force: Boolean = false): Flow<Response<List<SongsModel>>> = flow {
        val cached = SongListCache.get(LIKED_SONGS_ID)
        if (cached != null) emit(Response.Success(cached.songs)) else emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            if (cached != null) return@flow
            val downloaded = com.music.spotui.data.preferences.getDownloadedSongs(context)
            val likedOffline = downloaded.filter {
                com.music.spotui.data.preferences.isSongLiked(context, it.id.toString())
            }
            emit(Response.Success(likedOffline))
            return@flow
        }
        var pageSize = SONGS_PAGE_SIZE
        // Falls back to the old page size if Spotify rejects the big one.
        suspend fun fetchPage(offset: Int) =
            Spotify.likedSongs(limit = pageSize, offset = offset).let { result ->
                if (result.isSuccess || pageSize <= 50) return@let result
                pageSize = 50
                Spotify.likedSongs(limit = pageSize, offset = offset)
            }
        // Seed the local like registry so hearts/menus show these as liked
        // and unliking them can be mirrored back to Spotify.
        fun markLiked(songs: List<SongsModel>) = songs.forEach {
            com.music.spotui.data.preferences.addLikedSongId(context, it.id.toString())
        }

        val startedAt = System.currentTimeMillis()
        val firstResult = fetchPage(0)
        val first = firstResult.getOrNull()
        if (first == null) {
            val error = firstResult.exceptionOrNull()
            Log.e("Api", "getLikedSongs failed", error)
            if (cached == null) emit(Response.Error(error?.message ?: "error"))
            return@flow
        }
        val firstSongs = first.items.map { it.track.toSongModel() }

        // One page is usually enough: nothing changed, or songs were added on top.
        if (cached != null && !force && !cached.isStale(SongListCache.LIKED_FULL_CHECK_MS)) {
            val merged = SongListMerge.mergeHead(cached.songs, cached.total, firstSongs, first.total)
            if (merged != null) {
                if (merged.size != cached.songs.size) {
                    markLiked(merged.take(merged.size - cached.songs.size))
                    val songs = merged.distinctBy { it.id }
                    SongListCache.put(LIKED_SONGS_ID, songs, first.total, cached.verifiedAt, startedAt)
                    emit(Response.Success(songs))
                }
                return@flow
            }
        }

        // Full read: page by page on screen the first time, silently over a cached copy.
        val models = firstSongs.toMutableList()
        if (cached == null) {
            markLiked(firstSongs)
            emit(Response.Success(models.distinctBy { it.id }))
        }
        var offset = first.consumed
        while (offset < first.total) {
            val page = fetchPage(offset).getOrNull() ?: return@flow
            if (page.consumed == 0) break
            val pageModels = page.items.map { it.track.toSongModel() }
            models += pageModels
            offset += page.consumed
            if (cached == null) {
                markLiked(pageModels)
                emit(Response.Success(models.distinctBy { it.id }))
            }
        }
        // The screen keys rows by song: a page that shifted meanwhile must not repeat one.
        val songs = models.distinctBy { it.id }
        if (cached != null) {
            val liked = songs.mapTo(HashSet()) { it.id }
            val known = cached.songs.mapTo(HashSet()) { it.id }
            markLiked(songs.filter { it.id !in known })
            // Unliked from Spotify itself.
            if (offset >= first.total) cached.songs.filter { it.id !in liked }.forEach {
                com.music.spotui.data.preferences.removeLikedSongId(context, it.id.toString())
            }
        }
        // An incomplete read is kept, but checked in full next time.
        val verifiedAt = if (offset >= first.total) System.currentTimeMillis() else 0L
        SongListCache.put(LIKED_SONGS_ID, songs, first.total, verifiedAt, startedAt)
        if (cached == null || songs != cached.songs) emit(Response.Success(songs))
    }

    /** The logged-in user's account (name, email, avatar, plan) for settings. */
    suspend fun getAccount(): Flow<Response<com.music.spotui.data.entity.AccountModel>> = flow {
        emit(Response.Loading())
        if (!SpotifyTokenProvider.ensureToken(context)) {
            emit(Response.Error("Spotify not authenticated")); return@flow
        }
        Spotify.me().fold(
            onSuccess = { u ->
                emit(Response.Success(com.music.spotui.data.entity.AccountModel(
                    name = u.displayName ?: u.id,
                    email = u.email ?: "",
                    imageUrl = u.images.firstOrNull()?.url ?: "",
                    plan = u.product?.replaceFirstChar { it.uppercase() } ?: "",
                )))
            },
            onFailure = { Log.e("Api", "getAccount failed", it); emit(Response.Error(it.message ?: "error")) },
        )
    }

    /** Loads playlist metadata (name, cover, owner, track count) by id. */
    suspend fun getPlaylist(playlistId: String): Flow<Response<AlbumsModel>> = flow {
        val clean = cleanId(playlistId)
        val cached = HomeCache.getPlaylistDetail(clean)
        if (cached != null) {
            emit(Response.Success(cached))
        } else {
            emit(Response.Loading())
        }
        if (playlistId.isBlank()) {
            emit(Response.Error("missing playlist id")); return@flow
        }
        if (playlistId.startsWith("local_pl_")) {
            val local = com.music.spotui.data.preferences.LocalPlaylistPref.getLocalPlaylist(context, playlistId)
            if (local != null) {
                val model = AlbumsModel(
                    id = stableId("playlist:${local.id}"),
                    artists = "Local Playlist",
                    coverUri = local.coverUri,
                    name = local.name,
                    time = "${local.songs.size} song" + (if (local.songs.size == 1) "" else "s"),
                )
                HomeCache.setPlaylistDetail(clean, model)
                emit(Response.Success(model))
                return@flow
            }
        }
        if (!SpotifyTokenProvider.ensureToken(context)) {
            val col = com.music.spotui.data.preferences.OfflineCollectionsPref.getCollection(context, clean)
            if (col != null) {
                val model = AlbumsModel(
                    id = stableId("playlist:${col.id}"),
                    artists = col.artists,
                    coverUri = col.coverUri,
                    name = col.name,
                    time = "Available offline",
                )
                emit(Response.Success(model))
            } else if (cached == null) {
                emit(Response.Error("Spotify not authenticated — set sp_dc cookie"))
            }
            return@flow
        }
        Spotify.playlist(clean).fold(
            onSuccess = { p ->
                val model = AlbumsModel(
                    id = stableId("playlist:${p.id}"),
                    artists = p.owner?.displayName ?: "",
                    coverUri = p.images.firstOrNull()?.url ?: "",
                    name = p.name,
                    time = stripHtml(p.description),
                )
                HomeCache.setPlaylistDetail(clean, model)
                emit(Response.Success(model))
            },
            onFailure = {
                Log.e("Api", "getPlaylist failed", it)
                if (cached == null) emit(Response.Error(it.message ?: "error"))
            },
        )
    }

    /**
     * Spotify playlist descriptions come as HTML (e.g. `<a href=spotify:...>Rickey
     * F</a>, …`). Render to plain text — keep the link labels, drop the tags —
     * and decode entities so the UI doesn't show raw markup.
     */
    private fun stripHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return androidx.core.text.HtmlCompat
            .fromHtml(raw, androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .trim()
    }

    /**
     * From a list of same/similar-named album candidates, prefer one whose name
     * matches exactly AND whose artist matches the requested one; fall back to a
     * name match, then an artist match, then the first result.
     */
    private fun pickAlbum(
        candidates: List<com.metrolist.spotify.models.SpotifyAlbum>,
        albumName: String,
        artist: String,
    ): com.metrolist.spotify.models.SpotifyAlbum? {
        if (candidates.isEmpty()) return null
        if (artist.isBlank()) {
            return candidates.firstOrNull { it.name.equals(albumName, ignoreCase = true) }
                ?: candidates.first()
        }
        val wantArtists = artist.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
        fun artistMatches(a: com.metrolist.spotify.models.SpotifyAlbum): Boolean {
            val names = a.artists.joinToString(" ") { it.name }.lowercase()
            return wantArtists.any { it.isNotBlank() && names.contains(it) }
        }
        val nameMatches = candidates.filter { it.name.equals(albumName, ignoreCase = true) }
        return nameMatches.firstOrNull { artistMatches(it) }
            ?: candidates.firstOrNull { artistMatches(it) }
            ?: nameMatches.firstOrNull()
            ?: candidates.first()
    }
}
