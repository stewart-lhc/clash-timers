package com.kuswa.clashtimer.data

import android.content.Context
import android.util.Log
import com.kuswa.clashtimer.core.LibraryArmyListResponse
import com.kuswa.clashtimer.core.LibraryBaseListResponse
import com.kuswa.clashtimer.core.LibraryDetailResponse
import com.kuswa.clashtimer.core.LibraryEventRequest
import com.kuswa.clashtimer.core.LibraryMetaResponse
import com.kuswa.clashtimer.core.OnlineSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

object LibraryApiClient {
    private const val TAG = "LibraryApiClient"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private const val CACHE_TTL_MS = 15L * 60L * 1000L
    private val memoryCache = ConcurrentHashMap<String, Pair<Long, String>>()

    private fun baseUrl(settings: OnlineSettings): String =
        settings.cleanBaseUrl.ifBlank { OnlineSettings.DEFAULT_BASE_URL }.trimEnd('/')

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun buildUrl(base: String, path: String, params: List<Pair<String, String?>>): String {
        val clean = params.mapNotNull { (k, v) ->
            if (v.isNullOrBlank()) null else "$k=${encodeParam(v)}"
        }
        return if (clean.isEmpty()) "$base$path" else "$base$path?${clean.joinToString("&")}"
    }

    private fun cacheFile(context: Context, fullUrl: String): File {
        val dir = File(context.cacheDir, "library_cache_v7").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(fullUrl.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$digest.json")
    }

    private suspend inline fun <reified T> getJsonCached(
        context: Context,
        settings: OnlineSettings,
        fullUrl: String,
        forceRefresh: Boolean,
    ): Result<T> = withContext(Dispatchers.IO) {
        val cached = cacheFile(context, fullUrl)
        val now = System.currentTimeMillis()
        if (forceRefresh) {
            memoryCache.remove(fullUrl)
        } else {
            memoryCache[fullUrl]?.let { (ts, body) ->
                if ((now - ts) < CACHE_TTL_MS) {
                    runCatching { json.decodeFromString<T>(body) }
                        .onSuccess { return@withContext Result.success(it) }
                }
            }
            if (cached.exists() && (now - cached.lastModified()) < CACHE_TTL_MS) {
                runCatching {
                    val text = cached.readText(StandardCharsets.UTF_8)
                    val parsed = json.decodeFromString<T>(text)
                    memoryCache[fullUrl] = cached.lastModified() to text
                    parsed
                }.onSuccess { return@withContext Result.success(it) }
            }
        }

        val networkAttempt = runCatching {
            NetworkRetry.retryTransient(maxRetries = 3) {
                val reqBuilder = Request.Builder()
                    .url(fullUrl)
                    .get()
                    .header("Accept", "application/json")
                    .header("User-Agent", "CCBuddy-Android/1.5")
                if (settings.clientToken.isNotBlank()) {
                    reqBuilder.header("X-CCBuddy-Token", settings.clientToken.trim())
                }
                NetworkRetry.apiHttpClient.newCall(reqBuilder.build()).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        if (NetworkRetry.isRetryableHttpCode(res.code)) throw HttpRetryableException(res.code)
                        throw HttpFatalException(res.code)
                    }
                    val parsed = json.decodeFromString<T>(body)
                    memoryCache[fullUrl] = System.currentTimeMillis() to body
                    runCatching { cached.writeText(body, StandardCharsets.UTF_8) }
                    parsed
                }
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Library request failed for $fullUrl: ${err.javaClass.simpleName}: ${err.message}")
        }

        if (networkAttempt.isSuccess) return@withContext networkAttempt

        // Fallback to stale memory/disk cache when offline
        memoryCache[fullUrl]?.let { (_, body) ->
            runCatching { json.decodeFromString<T>(body) }
                .onSuccess { return@withContext Result.success(it) }
        }
        if (cached.exists()) {
            runCatching {
                val text = cached.readText(StandardCharsets.UTF_8)
                val parsed = json.decodeFromString<T>(text)
                memoryCache[fullUrl] = cached.lastModified() to text
                parsed
            }.onSuccess { return@withContext Result.success(it) }
        }
        Result.failure(FriendlyNetworkException())
    }

    suspend fun fetchMeta(
        context: Context,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<LibraryMetaResponse> {
        val url = buildUrl(baseUrl(settings), "/v1/library/meta", emptyList())
        return getJsonCached(context, settings, url, forceRefresh)
    }

    suspend fun fetchBases(
        context: Context,
        settings: OnlineSettings,
        th: Int? = null,
        village: String? = null,
        region: String? = null,
        category: String? = null,
        tag: String? = null,
        tier: String? = null,
        q: String? = null,
        hasVideo: Boolean = false,
        sort: String = "recommended",
        lang: String = "zh",
        limit: Int = 20,
        offset: Int = 0,
        forceRefresh: Boolean = false,
    ): Result<LibraryBaseListResponse> {
        val url = buildUrl(
            baseUrl(settings),
            "/v1/library/bases",
            listOf(
                "th" to th?.takeIf { it > 0 }?.toString(),
                "village" to village,
                "region" to region,
                "category" to category,
                "tag" to tag,
                "tier" to tier,
                "q" to q?.trim()?.takeIf { it.isNotEmpty() },
                "hasVideo" to if (hasVideo) "1" else null,
                "sort" to sort,
                "lang" to lang,
                "limit" to limit.toString(),
                "offset" to offset.toString(),
            ),
        )
        return getJsonCached(context, settings, url, forceRefresh)
    }

    suspend fun fetchArmies(
        context: Context,
        settings: OnlineSettings,
        th: Int? = null,
        style: String? = null,
        scenario: String? = null,
        difficulty: Int? = null,
        unit: String? = null,
        tag: String? = null,
        tier: String? = null,
        q: String? = null,
        hasVideo: Boolean = false,
        sort: String = "recommended",
        lang: String = "zh",
        limit: Int = 20,
        offset: Int = 0,
        forceRefresh: Boolean = false,
    ): Result<LibraryArmyListResponse> {
        val url = buildUrl(
            baseUrl(settings),
            "/v1/library/armies",
            listOf(
                "th" to th?.takeIf { it > 0 }?.toString(),
                "style" to style,
                "scenario" to scenario,
                "difficulty" to difficulty?.takeIf { it in 1..3 }?.toString(),
                "unit" to unit,
                "tag" to tag,
                "tier" to tier,
                "q" to q?.trim()?.takeIf { it.isNotEmpty() },
                "hasVideo" to if (hasVideo) "1" else null,
                "sort" to sort,
                "lang" to lang,
                "limit" to limit.toString(),
                "offset" to offset.toString(),
            ),
        )
        return getJsonCached(context, settings, url, forceRefresh)
    }

    suspend fun fetchDetail(
        context: Context,
        settings: OnlineSettings,
        type: String,
        id: String,
        lang: String = "zh",
        forceRefresh: Boolean = false,
    ): Result<LibraryDetailResponse> {
        val url = buildUrl(
            baseUrl(settings),
            "/v1/library/detail/$type/${encodeParam(id)}",
            listOf("lang" to lang),
        )
        return getJsonCached(context, settings, url, forceRefresh)
    }

    suspend fun reportEvent(
        settings: OnlineSettings,
        type: String,
        id: String,
        action: String,
    ) = withContext(Dispatchers.IO) {
        try {
            NetworkRetry.retryTransient(maxRetries = 2) {
                val url = "${baseUrl(settings)}/v1/library/event"
                val payload = json.encodeToString(LibraryEventRequest(type = type, id = id, action = action))
                val reqBuilder = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                if (settings.clientToken.isNotBlank()) {
                    reqBuilder.header("X-CCBuddy-Token", settings.clientToken.trim())
                }
                NetworkRetry.apiHttpClient.newCall(reqBuilder.build()).execute().use { res ->
                    if (!res.isSuccessful && NetworkRetry.isRetryableHttpCode(res.code)) {
                        throw HttpRetryableException(res.code)
                    }
                }
            }
        } catch (err: Exception) {
            if (err is CancellationException) throw err
        }
        Unit
    }
}
