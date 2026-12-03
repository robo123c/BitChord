package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Lyrics from [Lyrics.ovh](https://lyrics.ovh) — a free, key-less lyrics API.
 *
 * One call: `GET https://api.lyrics.ovh/v1/{artist}/{title}` returns JSON with a
 * `lyrics` field, or an `error` field when nothing is published. Results are
 * plain text — Lyrics.ovh has no timing, so each line highlights whole, like
 * [LyricsSource.GENIUS].
 */
object LyricsOvh {

    private const val BASE = "https://api.lyrics.ovh/v1"

    /** Plain lyrics for a track, or null when nothing usable is published. */
    suspend fun lyrics(title: String, artist: String): List<LyricLine>? =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim()
            val cleanArtist = artist.trim()
            if (cleanTitle.isEmpty() || cleanArtist.isEmpty()) return@withContext null

            val url = BASE.toHttpUrl().newBuilder()
                .addPathSegment(cleanArtist)
                .addPathSegment(cleanTitle)
                .build()
                .toString()

            val body = lyricsGet(url) ?: return@withContext null
            parseResponse(body)
        }

    internal fun parseResponse(body: String): List<LyricLine>? {
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull()
            ?: return null
        val lyrics = response.lyrics?.takeIf { it.isNotBlank() } ?: return null
        return linesOf(lyrics).takeIf { lines -> lines.any { !it.isGap } }
    }

    /** Turn a raw lyrics block into one line per stanza, collapsing repeated blank lines. */
    internal fun linesOf(text: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        var lastWasGap = false
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (!lastWasGap && result.isNotEmpty()) {
                    result.add(LyricLine(timeMs = 0L, text = ""))
                    lastWasGap = true
                }
            } else {
                result.add(LyricLine(timeMs = 0L, text = line))
                lastWasGap = false
            }
        }
        while (result.isNotEmpty() && result.first().isGap) result.removeAt(0)
        while (result.isNotEmpty() && result.last().isGap) result.removeAt(result.lastIndex)
        return result
    }

    @Serializable
    internal data class Response(
        val lyrics: String? = null,
        val error: String? = null,
    )
}
