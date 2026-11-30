package com.aliveplay.tv.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogTest {
    @Test fun redactsAuthorizationHeader() {
        val r = AppLog.redact("Authorization: Basic dXNlcjpwYXNz failed")
        assertFalse(r.contains("dXNlcjpwYXNz")); assertTrue(r.contains("[redacted]"))
    }
    @Test fun redactsPasswordPairs() {
        assertFalse(AppLog.redact("login password=hunter2 ok").contains("hunter2"))
    }
    @Test fun redactsUrlCredentials() {
        val r = AppLog.redact("GET https://bob:secret@example.com/video.mkv")
        assertFalse(r.contains("secret")); assertTrue(r.contains("example.com"))
    }
}
