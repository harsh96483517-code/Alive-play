package com.aliveplay.tv.domain

import com.aliveplay.tv.data.net.UpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test fun newerVersionDetected() {
        assertTrue(UpdateChecker.isNewer("v1.2.0", "1.1.0-debug"))
        assertTrue(UpdateChecker.isNewer("1.10.0", "1.9.9"))
    }
    @Test fun sameOrOlderIsNotNewer() {
        assertFalse(UpdateChecker.isNewer("v1.1.0", "1.1.0"))
        assertFalse(UpdateChecker.isNewer("1.0.9", "1.1.0"))
    }
    @Test fun repoValidation() {
        assertTrue(UpdateChecker.isValidRepo("owner/AlivePlay"))
        assertFalse(UpdateChecker.isValidRepo("not a repo"))
        assertFalse(UpdateChecker.isValidRepo("https://github.com/a/b"))
    }
}
