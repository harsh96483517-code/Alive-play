package com.aliveplay.tv.domain

import com.aliveplay.tv.data.net.WebDav
import com.aliveplay.tv.data.repo.FolderScanner
import com.aliveplay.tv.player.SubtitleSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerSupportTest {
    @Test fun webmIsScannedLocallyAndOnWebDav() {
        assertTrue("webm" in FolderScanner.VIDEO_EXT)
        assertTrue(WebDav.isVideo("clip.WEBM"))
    }
    @Test fun allRequestedContainersAreScanned() {
        listOf("mkv", "mp4", "avi", "mov", "webm", "ts", "mts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp", "vob", "ogv")
            .forEach { assertTrue("$it missing", it in FolderScanner.VIDEO_EXT) }
    }
    @Test fun subtitleLanguageGuess() {
        assertEquals("en", SubtitleSupport.guessLanguage("Movie.en.srt"))
    }
}
