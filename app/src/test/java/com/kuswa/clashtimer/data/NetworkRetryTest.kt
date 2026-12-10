package com.kuswa.clashtimer.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class NetworkRetryTest {

    @Test
    fun retriesThreeTimesAndSucceedsOnFourthAttempt() = runBlocking {
        var attempts = 0
        val result = NetworkRetry.retryTransient(
            maxRetries = 3,
            delaysMs = longArrayOf(1L, 1L, 1L),
        ) { attempt ->
            attempts++
            if (attempt < 3) throw IOException("transient #$attempt")
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(4, attempts)
    }

    @Test
    fun failsAfterExhaustingAllThreeRetries() = runBlocking {
        var attempts = 0
        var caught: Throwable? = null
        try {
            NetworkRetry.retryTransient(
                maxRetries = 3,
                delaysMs = longArrayOf(1L, 1L, 1L),
            ) {
                attempts++
                throw HttpRetryableException(503)
            }
        } catch (t: Throwable) {
            caught = t
        }
        assertEquals(4, attempts)
        assertTrue(caught is HttpRetryableException)
    }

    @Test
    fun doesNotRetryFatalClientError() = runBlocking {
        var attempts = 0
        var caught: Throwable? = null
        try {
            NetworkRetry.retryTransient(
                maxRetries = 3,
                delaysMs = longArrayOf(1L, 1L, 1L),
            ) {
                attempts++
                throw HttpFatalException(404)
            }
        } catch (t: Throwable) {
            caught = t
        }
        assertEquals(1, attempts)
        assertTrue(caught is HttpFatalException)
    }

    @Test
    fun retriesPredicateFailuresUpToMaxRetries() = runBlocking {
        var attempts = 0
        val result = NetworkRetry.retryTransient(
            maxRetries = 3,
            delaysMs = longArrayOf(1L, 1L, 1L),
            shouldRetryResult = { it == null },
        ) { attempt ->
            attempts++
            if (attempt < 2) null else "recovered"
        }
        assertEquals("recovered", result)
        assertEquals(3, attempts)
    }
}
