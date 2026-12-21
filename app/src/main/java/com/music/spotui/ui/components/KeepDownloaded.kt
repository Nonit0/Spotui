package com.music.spotui.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.R
import com.music.spotui.data.preferences.KeepDownloadedPref
import com.music.spotui.data.preferences.KeepKind
import com.music.spotui.data.preferences.KeepSubscription
import com.music.spotui.data.sync.KeepDownloadedSync
import com.music.spotui.ui.theme.AppPalette

private fun KeepKind.label(): String = when (this) {
    KeepKind.PLAYLIST -> "Playlist"
    KeepKind.LIKED -> "Liked Songs"
    KeepKind.ARTIST -> "Artist"
}

/**
 * "Keep downloaded" switch for a playlist, Liked Songs or an artist (IT-86): while on, the
 * songs added to it (or the artist's new releases) download by themselves when the app opens.
 */
@Composable
fun KeepDownloadedRow(
    kind: KeepKind,
    id: String,
    name: String,
    coverUri: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val subs by KeepDownloadedPref.subscriptions(context).collectAsState()
    val key = KeepSubscription.keyOf(kind, if (kind == KeepKind.PLAYLIST) com.music.spotui.data.api.Api.cleanId(id) else id)
    val on = subs.any { it.key == key }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_download),
            contentDescription = "",
            tint = if (on) AppPalette else Color.White,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Keep downloaded", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = when {
                    !on -> if (kind == KeepKind.ARTIST) "Download new releases automatically" else "Download new songs automatically"
                    kind == KeepKind.ARTIST -> "New releases download when you open the app"
                    else -> "New songs download when you open the app"
                },
                color = Color(0xFFB3B3B3),
                fontSize = 11.sp,
            )
        }
        Switch(
            checked = on,
            onCheckedChange = { checked ->
                if (checked) KeepDownloadedSync.subscribe(context, kind, id, name, coverUri)
                else KeepDownloadedSync.unsubscribe(context, kind, id)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AppPalette,
                uncheckedThumbColor = Color(0xFFB3B3B3),
                uncheckedTrackColor = Color(0xFF333333),
            ),
        )
    }
}

/** The subscriptions, with a button to remove each and another to sync right now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepDownloadedSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val subs by KeepDownloadedPref.subscriptions(context).collectAsState()
    val running by KeepDownloadedSync.running.collectAsState()
    val message by KeepDownloadedSync.message.collectAsState()
    val lastSync = KeepDownloadedPref.lastSyncAt(context)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1A1A1A)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp, 4.dp, 16.dp, 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Keep downloaded", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = message
                            ?: if (lastSync > 0) "Last sync ${DateUtils.getRelativeTimeSpanString(lastSync)}"
                            else "New songs download when you open the app",
                        color = Color(0xFFB3B3B3),
                        fontSize = 12.sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF2A2A30))
                        .clickable(enabled = !running && subs.isNotEmpty()) { KeepDownloadedSync.syncNow(context) }
                        .padding(14.dp, 8.dp),
                ) {
                    if (running) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Sync now", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = Color(0xFF2A2A2A))
            if (subs.isEmpty()) {
                Text(
                    text = "Nothing here yet. Turn on “Keep downloaded” on a playlist, Liked Songs or an artist.",
                    color = Color(0xFFB3B3B3),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp, 20.dp, 16.dp, 28.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth()) {
                    items(subs, key = { it.key }) { sub ->
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp, 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = sub.name.ifBlank { sub.kind.label() },
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(sub.kind.label(), color = Color(0xFFB3B3B3), fontSize = 12.sp)
                            }
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Stop keeping downloaded",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { KeepDownloadedSync.unsubscribe(context, sub.kind, sub.id) }
                                    .padding(10.dp),
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
