package com.aliveplay.tv.domain

import com.aliveplay.tv.domain.media.EpisodeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeParserTest {
    @Test fun parsesSxxExx() {
        val e = EpisodeParser.parse("Breaking.Bad.S02E10.720p.mkv")!!
        assertEquals("breaking bad", e.show); assertEquals(2, e.season); assertEquals(10, e.episode)
    }
    @Test fun parsesNxNN() {
        val e = EpisodeParser.parse("Some Show 3x04.mp4")!!
        assertEquals(3, e.season); assertEquals(4, e.episode)
    }
    @Test fun moviesAreNotEpisodes() {
        assertNull(EpisodeParser.parse("Inception.2010.1080p.mkv"))
    }
}
