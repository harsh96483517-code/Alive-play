package com.aliveplay.tv.domain

import com.aliveplay.tv.domain.media.SubtitleMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleMatcherTest {
    private val video = "Movie.mkv"
    @Test fun exactNameMatches() = assertTrue(SubtitleMatcher.matches(video, "Movie.srt"))
    @Test fun languageSuffixMatches() {
        assertTrue(SubtitleMatcher.matches(video, "Movie.en.srt"))
        assertTrue(SubtitleMatcher.matches(video, "Movie.hi.srt"))
        assertTrue(SubtitleMatcher.matches(video, "Movie.eng.forced.srt"))
        assertTrue(SubtitleMatcher.matches(video, "Movie.ass"))
    }
    @Test fun differentMovieDoesNotMatch() {
        assertFalse(SubtitleMatcher.matches(video, "Movie 2.srt"))
        assertFalse(SubtitleMatcher.matches(video, "Movie.2010.srt"))
        assertFalse(SubtitleMatcher.matches(video, "Movies.srt"))
        assertFalse(SubtitleMatcher.matches(video, "Movie.Part.srt"))
    }
    @Test fun caseInsensitive() = assertTrue(SubtitleMatcher.matches("movie.MKV", "MOVIE.EN.SRT"))
}
