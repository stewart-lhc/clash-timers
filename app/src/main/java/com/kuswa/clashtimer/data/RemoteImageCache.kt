package com.kuswa.clashtimer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

/**
 * Disk + memory LRU cache for remote Supercell CDN badges and Tactical Library base previews.
 * Uses a shared HTTP/2 OkHttp pool, bounded concurrency, in-flight deduplication, and automatic
 * dual-source failover to keep preview loads reliable under flaky TLS handshakes.
 */
object RemoteImageCache {

    private const val TAG = "RemoteImageCache"
    private val memoryCache = LruCache<String, Bitmap>(64)
    private val previewMemory = LruCache<String, Bitmap>(36)
    private const val MAX_PREVIEW_DISK_BYTES = 60L * 1024L * 1024L
    private const val TARGET_PREVIEW_DISK_BYTES = 45L * 1024L * 1024L
    private const val WORKERS_DEV_COOLDOWN_MS = 45_000L

    private val previewSemaphore = Semaphore(permits = 3)
    private val inFlightPreviews = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()

    @Volatile
    private var workersDevCooldownUntilMs: Long = 0L

    val httpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 12
            maxRequestsPerHost = 3
        }
        OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .dispatcher(dispatcher)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun getMemoryCached(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return memoryCache.get(url)
    }

    fun getPreviewMemoryCached(url: String?, fallbackUrl: String? = null): Bitmap? {
        val key = primaryCacheKey(url, fallbackUrl) ?: return null
        return previewMemory.get(key)
    }

    private fun primaryCacheKey(url: String?, fallbackUrl: String?): String? =
        url?.takeIf { it.isNotBlank() } ?: fallbackUrl?.takeIf { it.isNotBlank() }

    private fun isWorkersDevUrl(url: String): Boolean =
        url.contains(".workers.dev", ignoreCase = true)

    private fun isDirectChinaFriendlyFallback(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return !lower.contains("storage.googleapis.com") &&
            !lower.contains("ytimg.com") &&
            !lower.contains("youtube.com")
    }

    suspend fun getOrLoad(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        memoryCache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            val dir = File(context.applicationContext.cacheDir, "coc_badges").apply { mkdirs() }
            val file = File(dir, "${sha256(url)}.png")
            if (file.isFile && file.length() > 0L) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.also { bmp ->
                    memoryCache.put(url, bmp)
                    return@withContext bmp
                }
            }
            val bytes = NetworkRetry.retryTransient(
                maxRetries = 3,
                delaysMs = longArrayOf(300L, 700L, 1200L),
                shouldRetryResult = { it == null },
            ) {
                val res = fetchBytesResult(url, isPreview = false)
                if (res.bytes != null) res.bytes
                else if (res.retryable) null
                else throw HttpFatalException(400)
            } ?: return@withContext null

            val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                ?: return@withContext null
            runCatching { file.writeBytes(bytes) }
            memoryCache.put(url, bmp)
            bmp
        }
    }

    suspend fun getOrLoadPreview(
        context: Context,
        url: String?,
        maxWidthPx: Int = 960,
        fallbackUrl: String? = null,
    ): Bitmap? {
        val cacheKey = primaryCacheKey(url, fallbackUrl) ?: return null
        previewMemory.get(cacheKey)?.let { return it }

        val existingFlight = inFlightPreviews[cacheKey]
        if (existingFlight != null) {
            return existingFlight.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlightPreviews.putIfAbsent(cacheKey, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val loaded = withContext(Dispatchers.IO) {
                loadPreviewInternal(context, cacheKey, url, fallbackUrl, maxWidthPx)
            }
            deferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            if (t is CancellationException) {
                deferred.cancel(t)
                throw t
            }
            deferred.complete(null)
            null
        } finally {
            inFlightPreviews.remove(cacheKey, deferred)
        }
    }

    private suspend fun loadPreviewInternal(
        context: Context,
        cacheKey: String,
        url: String?,
        fallbackUrl: String?,
        maxWidthPx: Int,
    ): Bitmap? {
        val dir = File(context.applicationContext.cacheDir, "library_previews").apply { mkdirs() }
        val hash = sha256(cacheKey)
        val file = File(dir, "$hash.img")
        if (file.isFile) {
            if (file.length() > 0L) {
                val cachedBmp = decodePreviewFile(file, maxWidthPx)
                if (cachedBmp != null) {
                    runCatching { file.setLastModified(System.currentTimeMillis()) }
                    previewMemory.put(cacheKey, cachedBmp)
                    return cachedBmp
                }
                Log.w(TAG, "Deleting corrupt cached preview for $cacheKey (${file.length()} bytes)")
            }
            runCatching { file.delete() }
        }

        val candidates = buildCandidateOrder(url, fallbackUrl)
        if (candidates.isEmpty()) return null

        return previewSemaphore.withPermit {
            previewMemory.get(cacheKey)?.let { return@withPermit it }

            candidates.forEachIndexed { index, candidateUrl ->
                val isFirst = index == 0
                val maxAttempts = 4
                val backoffsMs = longArrayOf(0L, 300L, 700L, 1400L)
                var consecutiveNetworkFailures = 0

                for (attempt in 0 until maxAttempts) {
                    val delayMs = backoffsMs.getOrElse(attempt) { 350L }
                    if (delayMs > 0L) delay(delayMs)

                    val result = fetchBytesResult(candidateUrl, isPreview = true)
                    if (result.bytes != null) {
                        val decoded = persistAndDecodePreview(
                            dir = dir,
                            file = file,
                            hash = hash,
                            cacheKey = cacheKey,
                            sourceUrl = candidateUrl,
                            bytes = result.bytes,
                            maxWidthPx = maxWidthPx,
                        )
                        if (decoded != null) {
                            return@withPermit decoded
                        }
                        // Corrupt or non-image payload; fail over to next candidate without looping.
                        break
                    }

                    if (result.isNetworkError) {
                        consecutiveNetworkFailures += 1
                        if (isWorkersDevUrl(candidateUrl) &&
                            consecutiveNetworkFailures >= 2 &&
                            candidates.size > 1 &&
                            isFirst
                        ) {
                            workersDevCooldownUntilMs = System.currentTimeMillis() + WORKERS_DEV_COOLDOWN_MS
                            Log.w(TAG, "workers.dev handshake/IO cooldown triggered; failing over for $cacheKey")
                            break
                        }
                    } else if (!result.retryable) {
                        break
                    }
                }
            }
            null
        }
    }

    private fun buildCandidateOrder(url: String?, fallbackUrl: String?): List<String> {
        val primary = url?.takeIf { it.isNotBlank() }
        val fallback = fallbackUrl?.takeIf { it.isNotBlank() && it != primary }
        val list = ArrayList<String>(2)
        val inCooldown = System.currentTimeMillis() < workersDevCooldownUntilMs
        if (primary != null && fallback != null && inCooldown && isWorkersDevUrl(primary) && isDirectChinaFriendlyFallback(fallback)) {
            list.add(fallback)
            list.add(primary)
        } else {
            if (primary != null) list.add(primary)
            if (fallback != null) list.add(fallback)
        }
        return list
    }

    private fun persistAndDecodePreview(
        dir: File,
        file: File,
        hash: String,
        cacheKey: String,
        sourceUrl: String,
        bytes: ByteArray,
        maxWidthPx: Int,
    ): Bitmap? {
        if (bytes.isEmpty()) {
            Log.w(TAG, "Empty preview response body for $sourceUrl")
            return null
        }
        val tmp = File(dir, "$hash.tmp.${System.nanoTime()}")
        return try {
            tmp.writeBytes(bytes)
            val bmp = decodePreviewFile(tmp, maxWidthPx)
            if (bmp == null) {
                Log.w(TAG, "Failed to decode preview bitmap for $sourceUrl (${bytes.size} bytes)")
                return null
            }
            runCatching {
                if (file.exists()) file.delete()
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
                prunePreviewCacheIfNeeded(dir)
            }.onFailure { err ->
                Log.w(TAG, "Failed to persist preview cache for $cacheKey: ${err.message}")
            }
            previewMemory.put(cacheKey, bmp)
            bmp
        } finally {
            if (tmp.exists()) {
                runCatching { tmp.delete() }
            }
        }
    }

    private data class FetchResult(
        val bytes: ByteArray? = null,
        val isNetworkError: Boolean = false,
        val retryable: Boolean = false,
    )

    private fun fetchBytesOnce(url: String, isPreview: Boolean): ByteArray? =
        fetchBytesResult(url, isPreview).bytes

    private fun fetchBytesResult(url: String, isPreview: Boolean): FetchResult {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "CCBuddy-Android/1.0")
            .header("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
            .build()
        return try {
            httpClient.newCall(req).execute().use { res ->
                val code = res.code
                if (code in 200..299) {
                    val body = res.body?.bytes()
                    if (body != null && body.isNotEmpty()) {
                        FetchResult(bytes = body)
                    } else {
                        FetchResult(retryable = true)
                    }
                } else {
                    if (isPreview) {
                        Log.w(TAG, "Preview HTTP $code for $url")
                    }
                    FetchResult(retryable = code == 408 || code == 429 || code >= 500)
                }
            }
        } catch (err: Exception) {
            if (err is CancellationException) throw err
            val isNet = err is SSLHandshakeException || err is IOException
            if (isPreview) {
                Log.w(TAG, "Preview download failed for $url: ${err.javaClass.simpleName}: ${err.message}")
            }
            FetchResult(isNetworkError = isNet, retryable = isNet)
        }
    }

    private fun decodePreviewFile(file: File, maxWidthPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (maxWidthPx > 0 && w > maxWidthPx && h > 0) {
                        val targetH = ((h.toLong() * maxWidthPx) / w).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(maxWidthPx, targetH)
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "ImageDecoder failed for ${file.name}: ${err.message}")
            }.getOrNull()
            if (decoded != null) return decoded
        }
        return decodeSampledFile(file, maxWidthPx)
    }

    private fun decodeSampledFile(file: File, maxWidthPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxWidthPx)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }
            .onFailure { err ->
                Log.w(TAG, "BitmapFactory failed for ${file.name}: ${err.message}")
            }
            .getOrNull()
    }

    private fun computeInSampleSize(width: Int, height: Int, maxWidthPx: Int): Int {
        if (width <= 0 || height <= 0 || maxWidthPx <= 0) return 1
        var inSampleSize = 1
        while ((width / inSampleSize) > maxWidthPx) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun prunePreviewCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.contains(".tmp.") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_PREVIEW_DISK_BYTES) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= TARGET_PREVIEW_DISK_BYTES) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
