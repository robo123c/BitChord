package com.music.bitchord.data.lyrics

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LyricsOvhTest {

    @Test
    fun `parses valid lyrics response and normalizes stanzas`() {
        val body = """{"lyrics":"Line one\r\n\r\n\r\nLine two\n\n"}"""
        val lines = LyricsOvh.parseResponse(body)!!
        assertEquals(3, lines.size)
        assertEquals("Line one", lines[0].text)
        assertEquals("", lines[1].text)
        assertEquals("Line two", lines[2].text)
        assertEquals(0L, lines[0].timeMs)
    }

    @Test
    fun `returns null on error or blank lyrics`() {
        assertNull(LyricsOvh.parseResponse("""{"error":"No lyrics found"}"""))
        assertNull(LyricsOvh.parseResponse("""{"lyrics":"   \n\n  "}"""))
        assertNull(LyricsOvh.parseResponse("""not json"""))
    }

    @Test
    fun `pick skips lyrics ovh when a synced or earlier plain result exists`() = runBlocking {
        var ovhCalled = false
        val picked = LyricsRepository.pick(
            listOf(
                LyricsSource.LRCLIB to suspend {
                    LyricsRepository.Result(LyricsSource.LRCLIB, listOf(LyricLine(1_000L, "synced")))
                },
                LyricsSource.LYRICS_OVH to suspend {
                    ovhCalled = true
                    LyricsRepository.Result(LyricsSource.LYRICS_OVH, listOf(LyricLine(0L, "plain")))
                },
            ),
            prioritizeSyllableSync = false,
        )
        assertEquals(LyricsSource.LRCLIB, picked?.source)
        assertEquals(false, ovhCalled)
    }
}
