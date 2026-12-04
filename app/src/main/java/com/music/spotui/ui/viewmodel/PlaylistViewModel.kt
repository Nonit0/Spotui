package com.music.spotui.ui.viewmodel

import androidx.compose.runtime.State
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.AlbumsModel
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.CurrentSongState
import com.music.spotui.ui.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val repository: AppRepository,
    private val currentSongState: CurrentSongState,
) : ViewModel() {

    val currentSongPlayingState: State<Boolean> get() = currentSongState.playingState
    val currentSongId: State<Int> get() = currentSongState.songId
    fun currentSongOccurrence(): Int = currentSongState.playingOccurrence()

    private val _songs: MutableStateFlow<Response<List<SongsModel>>> = MutableStateFlow(Response.Loading())
    val songs: StateFlow<Response<List<SongsModel>>> = _songs

    private val _playlist: MutableStateFlow<Response<AlbumsModel>> = MutableStateFlow(Response.Loading())
    val playlist: StateFlow<Response<AlbumsModel>> = _playlist

    val queue: State<List<SongsModel>> get() = currentSongState.queue

    fun updateQueue(songs: List<SongsModel>) = currentSongState.updateQueue(songs)

    fun addAllToQueue(songs: List<SongsModel>) {
        val current = currentSongState.queue.value
        val newSongs = songs.filter { s -> current.none { it.id == s.id } }
        if (newSongs.isNotEmpty()) {
            currentSongState.updateQueue(current + newSongs)
        }
    }

    fun startShuffled(songs: List<SongsModel>) = currentSongState.startShuffled(songs)

    /** Pause/resume global playback (the header play button stays visible while playing). */
    fun setPlaying(playing: Boolean) {
        if (playing) com.music.spotui.di.SongPlayer.play() else com.music.spotui.di.SongPlayer.pause()
        currentSongState.setPlaying(playing)
    }

    fun updateSongState(coverUri: String, title: String, singer: String, playingState: Boolean, songId: Int, songIndex: Int = 0, album: String = "") {
        currentSongState.updateSongState(coverUri, title, singer, playingState, songId, songIndex, album)
    }

    val likeState = currentSongState.likeState

    fun updateLikeState(likeState: Boolean) {
        currentSongState.updateLikeState(likeState)
    }

    private var playlistKey: String? = null

    init {
        // A song added to or removed from this playlist anywhere in the app.
        viewModelScope.launch {
            com.music.spotui.data.cache.SongListCache.changes.collect { id ->
                val key = playlistKey ?: return@collect
                if (id == com.music.spotui.data.api.Api.HomeCache.cleanId(key) && !_refreshing.value) {
                    reloadPlaylist(key)
                }
            }
        }
    }

    fun loadPlaylist(playlistId: String) {
        if (playlistKey == playlistId) return
        reloadPlaylist(playlistId)
    }

    fun reloadPlaylist(playlistId: String) {
        playlistKey = playlistId
        viewModelScope.launch(Dispatchers.IO) {
            repository.providePlaylist(playlistId).collect { _playlist.value = it }
        }
        loadSongs(playlistId, force = false)
    }

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing
    private var songsJob: kotlinx.coroutines.Job? = null

    /** Pull to refresh: read the whole playlist again from Spotify. */
    fun refresh() {
        val id = playlistKey ?: return
        if (_refreshing.value) return
        _refreshing.value = true
        loadSongs(id, force = true)
    }

    private fun loadSongs(playlistId: String, force: Boolean) {
        songsJob?.cancel()
        songsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.providePlaylistSongs(playlistId, force).collect { _songs.value = it }
            } finally {
                if (force) _refreshing.value = false
            }
        }
    }
}
