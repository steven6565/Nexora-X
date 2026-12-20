package com.nexora.x.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserLifecycleTests {

    @Test
    fun retryBackoffScalesExponentiallyAndCaps() {
        assertEquals(2000L, RetryPolicy.backoffMillis(0))
        assertEquals(4000L, RetryPolicy.backoffMillis(1))
        assertEquals(8000L, RetryPolicy.backoffMillis(2))
        assertEquals(15000L, RetryPolicy.backoffMillis(5))
        assertTrue(RetryPolicy.shouldRetry(0))
        assertTrue(RetryPolicy.shouldRetry(2))
        assertFalse(RetryPolicy.shouldRetry(3))
    }

    @Test
    fun taskConfigSanitizesUnsafeBounds() {
        val raw = TaskRunConfig(
            taskName = "   ",
            targetUrl = "127.0.0.1:8080/test",
            tabCount = 99,
            maxConcurrent = 50,
            durationSeconds = 1,
            refreshIntervalSeconds = 0, // Must enforce >= 5s rate limit
            maxIterations = 500
        )
        val clean = raw.sanitized()
        assertEquals("Authorized QA Run", clean.taskName)
        assertEquals("http://127.0.0.1:8080/test", clean.targetUrl)
        assertEquals(10, clean.tabCount)
        assertEquals(10, clean.maxConcurrent)
        assertEquals(10, clean.durationSeconds)
        assertEquals(5, clean.refreshIntervalSeconds)
        assertEquals(100, clean.maxIterations)
    }

    @Test
    fun allExpectedBrowserStatesExist() {
        val labels = BrowserSessionState.entries.map { it.label }.toSet()
        assertTrue(labels.containsAll(listOf("INITIALIZING", "LOADING", "CONNECTED", "COMPLETED", "TIMEOUT", "FAILED", "STOPPED")))
    }
}
