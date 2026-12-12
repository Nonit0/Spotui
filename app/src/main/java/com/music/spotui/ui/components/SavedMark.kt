package com.music.spotui.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.spotify.Spotify
import com.music.spotui.R
import com.music.spotui.data.api.SpotifySync
import com.music.spotui.data.api.SpotifyTokenProvider
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.LocalPlaylistPref
import com.music.spotui.data.preferences.getLikedSongIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Where the user already keeps songs: Liked Songs, local playlists and their own
 * Spotify playlists. Used to mark every track row as saved (✓) or not (+).
 */
class SavedIndex(
    private val likedIds: Set<Int>,
    private val localSongIds: Set<Int>,
    private val localTrackIds: Set<String>,
    /** Spotify track ids in the user's own playlists; null while still loading. */
    private val remoteTrackIds: Set<String>?,
) {
    /** true = saved somewhere, false = nowhere, null = not known yet. */
    fun isSaved(song: SongsModel): Boolean? {
        val tid = song.spotifyTrackId
        if (song.id in likedIds || song.id in localSongIds) return true
        if (tid.isNotBlank() && tid in localTrackIds) return true
        if (tid.isBlank()) return false
        val remote = remoteTrackIds ?: return null
        return tid in remote
    }

    companion object {
        fun local(context: Context, remote: Set<String>?): SavedIndex {
            val locals = LocalPlaylistPref.getLocalPlaylists(context).flatMap { it.songs }
            return SavedIndex(
                likedIds = runCatching { getLikedSongIds(context) }.getOrDefault(emptySet()),
                localSongIds = locals.map { it.id }.toSet(),
                localTrackIds = locals.map { it.spotifyTrackId }.filter { it.isNotBlank() }.toSet(),
                remoteTrackIds = remote,
            )
        }

        /** Track ids of every playlist the user owns (each one cached by SpotifySync). */
        suspend fun remoteTrackIds(context: Context): Set<String> = withContext(Dispatchers.IO) {
            if (!SpotifyTokenProvider.ensureToken(context.applicationContext)) return@withContext emptySet()
            val myId = Spotify.me().getOrNull()?.id
            val mine = Spotify.myPlaylists().getOrNull()?.items.orEmpty()
                .filter { it.id.isNotBlank() && (myId == null || it.owner?.id.isNullOrBlank() || it.owner?.id == myId) }
            coroutineScope {
                mine.chunked(4).flatMap { batch ->
                    batch.map { p -> async { SpotifySync.playlistTrackIds(context, p.id) } }.awaitAll()
                }.flatten().toSet()
            }
        }
    }
}

/**
 * Saved state for a track list. Bump [refreshKey] after the user changes where a song
 * is saved (e.g. when the "Saved in" sheet closes).
 */
@Composable
fun rememberSavedIndex(context: Context, refreshKey: Int): SavedIndex {
    var remote by remember { mutableStateOf<Set<String>?>(null) }
    var index by remember { mutableStateOf(SavedIndex.local(context, null)) }
    LaunchedEffect(refreshKey) {
        // Liked + local playlists answer at once; Spotify playlists fill in after
        // (keeping the last known set meanwhile, so rows don't flicker).
        index = SavedIndex.local(context, remote)
        remote = SavedIndex.remoteTrackIds(context)
        index = SavedIndex.local(context, remote)
        if (refreshKey > 0) {
            // Playlist edits on Spotify land a moment after the sheet closes.
            delay(1500)
            remote = SavedIndex.remoteTrackIds(context)
            index = SavedIndex.local(context, remote)
        }
    }
    return index
}

/** Green check when the song is saved anywhere, "+" when it isn't, a faint ring while unknown. */
@Composable
fun SavedMark(saved: Boolean?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val click = Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
    Box(modifier = modifier.size(40.dp).then(click), contentAlignment = Alignment.Center) {
        when (saved) {
            true -> Icon(
                imageVector = Icons.Default.CheckCircle,
                tint = Color(0xFF1ED760),
                modifier = Modifier.size(22.dp),
                contentDescription = "Saved",
            )
            false -> Icon(
                painter = painterResource(id = R.drawable.ic_add),
                tint = Color.LightGray,
                modifier = Modifier.size(22.dp),
                contentDescription = "Add",
            )
            null -> Box(
                Modifier
                    .size(18.dp)
                    .background(Color(0xFF2A2A2A), CircleShape)
            )
        }
    }
}
