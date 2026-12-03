package com.music.spotui.data.api

import android.content.Context
import android.util.Log
import com.music.spotui.BuildConfig
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.alternativeStreamKey
import com.music.spotui.data.preferences.getAlternativeStream
import com.music.spotui.data.preferences.getCachedVideoIds
import com.metrolist.innertube.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Reports of wrong songs or lyrics (IT-76), received by the Worker in `worker/reports`.
 * They carry the song and the correction: nothing about the user or the account.
 * A report that cannot be sent is kept and retried when the app starts.
 */
object ReportApi {
    private const val TAG = "ReportApi"
    private const val URL = "https://spotui-reports.nonit0.dev/report"
    private const val PREF = "PendingReports"
    private const val KEY = "reports"
    private const val MAX_PENDING = 20

    private val SPOTIFY_ID = Regex("[A-Za-z0-9]{22}")

    const val MAX_LYRICS = 20_000
    const val MAX_LINK = 500
    const val MAX_NOTE = 500

    enum class Kind(val id: String) { SONG("song"), LYRICS("lyrics") }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
    private val mutex = Mutex()

    /** What the app plays now for [song]; ask before applying a correction, which forgets it. */
    fun wrongVideo(context: Context, song: SongsModel): String =
        getAlternativeStream(context, alternativeStreamKey(song))?.takeIf { it.isYouTube }?.value
            ?: matchedVideo(context, song)

    /** Sends the report, or keeps it to be sent later ([Result.RETRY]). */
    suspend fun send(
        context: Context,
        kind: Kind,
        song: SongsModel,
        wrongVideo: String,
        link: String,
        lyrics: String,
        note: String,
    ): Result = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("kind", kind.id)
            put("title", song.title.take(300))
            put("artist", song.singer.take(300))
            put("spotifyId", song.spotifyTrackId.takeIf { it.matches(SPOTIFY_ID) }.orEmpty())
            put("durationMs", song.durationMs)
            put("wrongVideo", wrongVideo)
            put("link", link.trim().take(MAX_LINK))
            put("lyrics", lyrics.trim().take(MAX_LYRICS))
            put("note", note.trim().take(MAX_NOTE))
            put("app", BuildConfig.VERSION_NAME)
        }.toString()
        val result = post(body)
        if (result == Result.RETRY) mutex.withLock { savePending(context, loadPending(context) + body) }
        result
    }

    /** Retries the reports that could not be sent. */
    suspend fun flush(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val pending = loadPending(context)
            if (pending.isNotEmpty()) savePending(context, pending.filter { post(it) == Result.RETRY })
        }
    }

    enum class Result { SENT, REJECTED, RETRY }

    private fun post(body: String): Result = runCatching {
        val request = Request.Builder()
            .url(URL)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use {
            when {
                it.isSuccessful -> Result.SENT
                it.code == 400 || it.code == 413 -> Result.REJECTED
                else -> Result.RETRY
            }
        }
    }.getOrElse {
        Log.d(TAG, "report not sent: ${it.message}")
        Result.RETRY
    }

    private fun matchedVideo(context: Context, song: SongsModel): String =
        listOf(YouTube.SearchFilter.FILTER_SONG, YouTube.SearchFilter.FILTER_VIDEO)
            .firstNotNullOfOrNull { getCachedVideoIds(context, "${song.url}|${it.value}")?.firstOrNull() }
            .orEmpty()

    private fun loadPending(context: Context): List<String> = runCatching {
        val arr = JSONArray(context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    private fun savePending(context: Context, reports: List<String>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY, JSONArray(reports.takeLast(MAX_PENDING)).toString())
            .apply()
    }
}
