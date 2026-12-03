package com.music.spotui.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.data.api.LyricsApi
import com.music.spotui.data.api.ReportApi
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.alternativeStreamKey
import com.music.spotui.data.preferences.setYouTubeAlternativeStream
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.theme.AppPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Report a wrong song or wrong lyrics, optionally with the right one. A YouTube link
 * or the user's own lyrics can also be used on this phone: when sending, it asks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    song: SongsModel,
    context: Context,
    initialKind: ReportApi.Kind = ReportApi.Kind.SONG,
    onDismiss: () -> Unit,
) {
    val accent = Color(AppPalette.toArgb())
    var kind by remember { mutableStateOf(initialKind) }
    var link by remember { mutableStateOf("") }
    val ownLyrics = remember { LyricsApi.customLyrics(song) }
    var lyrics by remember { mutableStateOf(ownLyrics.orEmpty()) }
    var note by remember { mutableStateOf("") }
    var send by remember { mutableStateOf(true) }

    val isSong = kind == ReportApi.Kind.SONG
    val videoId = if (isSong) SongPlayer.videoIdFromYouTubeLink(link) else null
    val newLyrics = !isSong && lyrics.isNotBlank() && lyrics.trim() != ownLyrics?.trim()
    val badLink = isSong && link.isNotBlank() && videoId == null && !link.trim().matches(Regex("""https://\S+"""))

    var askToApply by remember { mutableStateOf(false) }

    fun submit(apply: Boolean) {
        // Before applying the correction, which forgets them.
        val wrongVideo = if (isSong) ReportApi.wrongVideo(context, song) else ""
        val source = if (isSong) SongPlayer.sourceOf(song.url) else ""
        if (apply && videoId != null) {
            setYouTubeAlternativeStream(context, alternativeStreamKey(song), videoId)
            SongPlayer.invalidateSongCache(song, context, reloadIfPlaying = true, clearAltStream = false)
        }
        if (apply && newLyrics) LyricsApi.setCustomLyrics(song, lyrics)
        if (send) {
            val app = context.applicationContext
            // Detached scope: the report must survive the sheet closing.
            CoroutineScope(Dispatchers.Main).launch {
                val result = ReportApi.send(
                    app, kind, song,
                    wrongVideo = wrongVideo,
                    source = source,
                    link = when {
                        !isSong -> ""
                        videoId != null -> "https://www.youtube.com/watch?v=$videoId"
                        else -> link
                    },
                    lyrics = if (newLyrics) lyrics else "",
                    note = note,
                )
                val text = when (result) {
                    ReportApi.Result.SENT -> "Report sent, thank you"
                    ReportApi.Result.RETRY -> "Report saved, it will be sent later"
                    ReportApi.Result.REJECTED -> "The report was not accepted"
                }
                Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
            }
        }
        onDismiss()
    }

    if (askToApply) {
        AlertDialog(
            onDismissRequest = { askToApply = false },
            containerColor = Color(0xFF282828),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFB3B3B3),
            title = { Text("Use it on this phone too?") },
            text = {
                Text(
                    if (isSong) "The song will play from your YouTube link from now on."
                    else "Your lyrics will be shown for this song from now on."
                )
            },
            confirmButton = {
                TextButton(onClick = { askToApply = false; submit(apply = true) }) {
                    Text("Use and send", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { askToApply = false; submit(apply = false) }) {
                    Text("Only send", color = Color.White)
                }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1A1A1A),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text("Report a problem", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "${song.title} · ${song.singer}",
                color = Color.Gray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row {
                KindChip("Wrong song", isSong, accent) { kind = ReportApi.Kind.SONG }
                Spacer(Modifier.width(8.dp))
                KindChip("Wrong lyrics", !isSong, accent) { kind = ReportApi.Kind.LYRICS }
            }
            Spacer(Modifier.height(8.dp))
            if (isSong) {
                Field(
                    value = link,
                    onValueChange = { link = it.take(ReportApi.MAX_LINK) },
                    label = "Right link (YouTube, Deezer…), optional",
                    singleLine = true,
                )
                Text(
                    text = when {
                        badLink -> "Paste a full link, starting with https://"
                        videoId != null -> "Valid YouTube link: you can use it on this phone too"
                        else -> "A YouTube link can also be used on this phone"
                    },
                    color = if (badLink) Color(0xFFE57373) else Color.Gray,
                    fontSize = 12.sp,
                )
            } else {
                Field(
                    value = lyrics,
                    onValueChange = { lyrics = it.take(ReportApi.MAX_LYRICS) },
                    label = "Your lyrics (plain text or LRC), optional",
                    modifier = Modifier.heightIn(min = 120.dp, max = 260.dp),
                )
                Text("Your lyrics can also be used on this phone", color = Color.Gray, fontSize = 12.sp)
                if (ownLyrics != null) {
                    TextButton(onClick = {
                        LyricsApi.removeCustomLyrics(song)
                        onDismiss()
                    }) { Text("Remove my lyrics", color = Color(0xFFE57373)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Field(
                value = note,
                onValueChange = { note = it.take(ReportApi.MAX_NOTE) },
                label = "Comment, optional",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { send = !send },
            ) {
                Checkbox(
                    checked = send,
                    onCheckedChange = { send = it },
                    colors = CheckboxDefaults.colors(checkedColor = accent),
                )
                Text("Send it to the Spotui developer (anonymous)", color = Color.White, fontSize = 13.sp)
            }
            Button(
                onClick = {
                    if (send && (videoId != null || newLyrics)) askToApply = true
                    else submit(apply = true)
                },
                enabled = !badLink && (send || videoId != null || newLyrics),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (send) "Send" else "Use on this phone") }
        }
    }
}

@Composable
private fun KindChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            labelColor = Color.White,
            selectedContainerColor = accent,
            selectedLabelColor = Color.Black,
        ),
    )
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
        label = { Text(label, color = Color(0xFFB3B3B3)) },
        modifier = modifier.fillMaxWidth(),
    )
}
