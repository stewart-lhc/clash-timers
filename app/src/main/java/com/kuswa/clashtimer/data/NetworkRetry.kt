package com.kuswa.clashtimer.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpRetryableException(val code: Int, message: String = "HTTP $code") : IOException(message)

class HttpFatalException(val code: Int, message: String = "HTTP $code") : Exception(message)

class FriendlyNetworkException(message: String = "NETWORK_ERROR") : Exception(message)

/**
 * Shared 3-retry network helper (1 initial attempt + 3 automatic retries = 4 attempts total).
 * Never swallows [CancellationException] and skips retries for deterministic client/business errors.
 */
object NetworkRetry {

    val DEFAULT_DELAYS_MS = longArrayOf(350L, 800L, 1500L)

    val apiHttpClient: OkHttpClient by lazy {
        RemoteImageCache.httpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isRetryableHttpCode(code: Int): Boolean =
        code == 408 || code == 429 || code >= 500

    fun isTransientException(t: Throwable): Boolean = when (t) {
        is CancellationException -> false
        is HttpFatalException -> false
        is HttpRetryableException -> true
        is IOException -> true
        is SerializationException -> true
        else -> false
    }

    suspend fun <T> retryTransient(
        maxRetries: Int = 3,
        delaysMs: LongArray = DEFAULT_DELAYS_MS,
        shouldRetryResult: (T) -> Boolean = { false },
        shouldRetryException: (Throwable) -> Boolean = ::isTransientException,
        block: suspend (attempt: Int) -> T,
    ): T {
        var lastError: Throwable? = null
        val totalAttempts = maxRetries.coerceAtLeast(0) + 1
        for (attempt in 0 until totalAttempts) {
            if (attempt > 0) {
                val delayMs = delaysMs.getOrElse(attempt - 1) { delaysMs.lastOrNull() ?: 1500L }
                if (delayMs > 0L) delay(delayMs)
            }
            try {
                val result = block(attempt)
                if (attempt < totalAttempts - 1 && shouldRetryResult(result)) {
                    continue
                }
                return result
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                lastError = t
                if (attempt >= totalAttempts - 1 || !shouldRetryException(t)) {
                    throw t
                }
            }
        }
        throw (lastError ?: IllegalStateException("Retry loop ended unexpectedly"))
    }
}
