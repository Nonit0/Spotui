package com.music.spotui.lyrics

import android.util.Base64
import android.util.Log
import com.music.spotui.data.api.LyricsMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * KuGou, last lyrics source. Two steps: find the song in its catalogue (and check that it
 * is the right one), then ask for the lyrics of that exact file. Searching lyrics straight
 * by text, as this class used to do, returns nothing.
 */
object KuGouLyricsProvider {
    private const val SONG_SEARCH_API = "https://mobileservice.kugou.com/api/v3/search/song"
    private const val LYRICS_SEARCH_API = "https://lyrics.kugou.com/search"
    private const val DOWNLOAD_API = "https://lyrics.kugou.com/download"
    private const val USER_AGENT = "Spotui-Android/1.0"

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    /** "live", "concert", "backing track" in Chinese: other recordings. */
    private val otherVersion = Regex("现场|演唱会|伴奏|翻唱")
    private val credits = Regex(
        """^\s*(lyrics|written|composed|produced|arranged|mixed|mastered)\b[^:：]*by\s*[:：]|^\s*(作?词|作?曲|编曲|制作人|混音|母带)\s*[:：]""",
        RegexOption.IGNORE_CASE,
    )
    private val leadingTags = Regex("""^(?:\[[^]]*])+""")

    /** Synced lyrics in LRC format, or null. */
    suspend fun getLyrics(title: String, artist: String, query: String, durationSeconds: Int): String? =
        withContext(Dispatchers.IO) {
            try {
                findSongHashes(title, artist, query, durationSeconds)
                    .firstNotNullOfOrNull { lyricsOf(it, title) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("KuGou", "lyrics failed: ${e.message}")
                null
            }
        }

    private fun findSongHashes(title: String, artist: String, query: String, durationSeconds: Int): List<String> {
        val url = SONG_SEARCH_API.toHttpUrl().newBuilder()
            .addQueryParameter("version", "9108")
            .addQueryParameter("plat", "0")
            .addQueryParameter("pagesize", "8")
            .addQueryParameter("showtype", "0")
            .addQueryParameter("keyword", "$query ${artist.substringBefore(",").trim()}".trim())
            .build()
        val info = getJson(url.toString())?.optJSONObject("data")?.optJSONArray("info") ?: return emptyList()
        return (0 until info.length())
            .mapNotNull { info.optJSONObject(it) }
            .filter { song ->
                val name = song.optString("songname")
                !otherVersion.containsMatchIn(name) && LyricsMatcher.isSameSong(
                    title = title,
                    artist = artist,
                    durationSec = durationSeconds,
                    candidateTitle = name,
                    candidateArtist = song.optString("singername"),
                    candidateDurationSec = song.optDouble("duration", 0.0),
                )
            }
            .sortedBy { kotlin.math.abs(it.optDouble("duration", 0.0) - durationSeconds) }
            .map { it.optString("hash") }
            .filter { it.isNotBlank() }
            .take(2)
    }

    private fun lyricsOf(hash: String, title: String): String? {
        val search = LYRICS_SEARCH_API.toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("man", "yes")
            .addQueryParameter("client", "pc")
            .addQueryParameter("hash", hash)
            .build()
        val candidate = getJson(search.toString())?.optJSONArray("candidates")?.optJSONObject(0) ?: return null
        val download = DOWNLOAD_API.toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("client", "pc")
            .addQueryParameter("id", candidate.optString("id"))
            .addQueryParameter("accesskey", candidate.optString("accesskey"))
            .addQueryParameter("fmt", "lrc")
            .addQueryParameter("charset", "utf8")
            .build()
        val content = getJson(download.toString())?.optString("content")?.takeIf { it.isNotBlank() } ?: return null
        return clean(String(Base64.decode(content, Base64.DEFAULT), Charsets.UTF_8), title)
    }

    /** Drops the "title - artist" heading and the credits KuGou puts as lyric lines. */
    internal fun clean(lrc: String, title: String): String? {
        if (lrc.contains("纯音乐")) return null // "instrumental, enjoy"
        var first = true
        return lrc.lineSequence()
            .filter { line ->
                val text = line.trim().removePrefix("﻿").replace(leadingTags, "").trim()
                if (text.isEmpty()) return@filter true
                val heading = first && text.contains(" - ") && text.contains(title.substringBefore(" - "), ignoreCase = true)
                first = false
                !heading && !credits.containsMatchIn(text)
            }
            .joinToString("\n")
    }

    private fun getJson(url: String): JSONObject? {
        val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body.string().takeIf { it.isNotBlank() }?.let(::JSONObject)
        }
    }
}
