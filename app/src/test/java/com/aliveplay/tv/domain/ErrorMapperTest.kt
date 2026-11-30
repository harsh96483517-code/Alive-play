package com.aliveplay.tv.domain

import androidx.media3.common.PlaybackException
import com.aliveplay.tv.domain.error.ErrorCategory
import com.aliveplay.tv.domain.error.ErrorMapper
import com.aliveplay.tv.domain.error.RecoveryPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMapperTest {
    @Test fun unsupportedFormat() {
        val i = ErrorMapper.map(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED)
        assertEquals(ErrorCategory.UNSUPPORTED_CODEC, i.category); assertFalse(i.canRetry)
    }
    @Test fun networkIsTransient() {
        val i = ErrorMapper.map(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        assertEquals(ErrorCategory.NETWORK, i.category); assertTrue(i.transient)
    }
    @Test fun httpAuthOverridesCode() {
        assertEquals(ErrorCategory.AUTHENTICATION, ErrorMapper.map(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 401).category)
    }
    @Test fun missingFile() {
        assertEquals(ErrorCategory.FILE_MISSING, ErrorMapper.map(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND).category)
    }
    @Test fun retryIsBounded() {
        val info = ErrorMapper.map(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        val p = RecoveryPolicy(maxAttempts = 2)
        assertTrue(p.shouldAutoRetry(info)); assertEquals(1500L, p.onAttempt())
        assertTrue(p.shouldAutoRetry(info)); assertEquals(3000L, p.onAttempt())
        assertFalse(p.shouldAutoRetry(info))
        p.onStable()
        assertTrue(p.shouldAutoRetry(info))
    }
    @Test fun nonTransientNeverAutoRetries() {
        assertFalse(RecoveryPolicy().shouldAutoRetry(ErrorMapper.map(PlaybackException.ERROR_CODE_DECODING_FAILED)))
    }
}
