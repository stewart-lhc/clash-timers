package com.kuswa.clashtimer.data

import android.content.Context
import android.util.Log
import com.kuswa.clashtimer.core.ClanGamesResponse
import com.kuswa.clashtimer.core.ClanWarResponse
import com.kuswa.clashtimer.core.EventsMetaResponse
import com.kuswa.clashtimer.core.HealthStatus
import com.kuswa.clashtimer.core.OnlineAccountSnapshot
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.PlayerInsightsResponse
import com.kuswa.clashtimer.core.PlayerSnapshotsResponse
import com.kuswa.clashtimer.core.StaticLookupResponse
import com.kuswa.clashtimer.core.WarLogResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

sealed interface OnlineFetchResult {
    data class Success(val snapshot: OnlineAccountSnapshot) : OnlineFetchResult
    data class ApiKeyNotConfigured(val whitelistIp: String, val setupHint: String) : OnlineFetchResult
    data object PlayerNotFoundCnHint : OnlineFetchResult
    data object Maintenance : OnlineFetchResult
    data class NetworkError(val message: String, val httpStatus: Int? = null) : OnlineFetchResult
}

@Serializable
private data class WorkerErrorPayload(
    val error: String = "",
    val message: String = "",
    val whitelistIp: String = "45.79.218.79",
    val setupHint: String = "",
    val cnServerHint: Boolean = false,
)

/**
 * HTTPS client for the CC Buddy Cloudflare Worker API using shared OkHttp pool,
 * 3-retry transient failover, and in-memory + disk caching for instant tab switches.
 */
object OnlineApiClient {

    private const val TAG = "OnlineApiClient"
    private val json = Json { ignoreUnknownKeys = true }
    private val memoryCache = ConcurrentHashMap<String, Pair<Long, String>>()

    suspend fun fetchHealth(settings: OnlineSettings): Result<HealthStatus> = withContext(Dispatchers.IO) {
        runCatching {
            NetworkRetry.retryTransient(maxRetries = 3) {
                val url = "${settings.cleanBaseUrl}/health"
                val (code, body) = getRequest(url, settings.clientToken)
                if (code !in 200..299) {
                    if (NetworkRetry.isRetryableHttpCode(code)) throw HttpRetryableException(code)
                    throw HttpFatalException(code)
                }
                json.decodeFromString(HealthStatus.serializer(), body)
            }
        }.recoverCatching { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Health check failed: ${err.javaClass.simpleName}: ${err.message}")
            throw FriendlyNetworkException()
        }
    }

    suspend fun fetchBundle(
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): OnlineFetchResult = withContext(Dispatchers.IO) {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) {
            return@withContext OnlineFetchResult.NetworkError(OnlineSyncManager.ERROR_CODE_NETWORK)
        }
        val encoded = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        val url = "${settings.cleanBaseUrl}/v1/bundle/$encoded$suffix"

        return@withContext try {
            NetworkRetry.retryTransient(
                maxRetries = 3,
                shouldRetryResult = { res ->
                    res is OnlineFetchResult.NetworkError &&
                        (res.httpStatus == null || NetworkRetry.isRetryableHttpCode(res.httpStatus))
                },
            ) {
                val (code, body) = getRequest(url, settings.clientToken)
                when (code) {
                    in 200..299 -> {
                        val snap = json.decodeFromString(OnlineAccountSnapshot.serializer(), body)
                        OnlineFetchResult.Success(snap)
                    }
                    404 -> {
                        val err = runCatching { json.decodeFromString(WorkerErrorPayload.serializer(), body) }.getOrNull()
                        if (err?.cnServerHint == true || err?.error == "PLAYER_NOT_FOUND") {
                            OnlineFetchResult.PlayerNotFoundCnHint
                        } else {
                            OnlineFetchResult.NetworkError(OnlineSyncManager.ERROR_CODE_NETWORK, 404)
                        }
                    }
                    503 -> {
                        val err = runCatching { json.decodeFromString(WorkerErrorPayload.serializer(), body) }.getOrNull()
                        when (err?.error) {
                            "API_KEY_NOT_CONFIGURED" -> OnlineFetchResult.ApiKeyNotConfigured(
                                whitelistIp = err.whitelistIp.ifBlank { "45.79.218.79" },
                                setupHint = err.setupHint,
                            )
                            "SUPERCELL_MAINTENANCE" -> OnlineFetchResult.Maintenance
                            else -> OnlineFetchResult.NetworkError(OnlineSyncManager.ERROR_CODE_NETWORK, 503)
                        }
                    }
                    else -> {
                        OnlineFetchResult.NetworkError(OnlineSyncManager.ERROR_CODE_NETWORK, code)
                    }
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.w(TAG, "fetchBundle failed for $normalized: ${t.javaClass.simpleName}: ${t.message}")
            OnlineFetchResult.NetworkError(OnlineSyncManager.ERROR_CODE_NETWORK)
        }
    }

    suspend fun fetchEventsMeta(
        context: Context,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<EventsMetaResponse> {
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/events/meta$suffix", 30L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchWarLog(
        context: Context,
        clanTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<WarLogResponse> {
        val normalized = clanTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(FriendlyNetworkException())
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/clan/$enc/warlog$suffix", 30L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchClanWar(
        context: Context,
        clanTag: String,
        playerTag: String?,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<ClanWarResponse> {
        val normalized = clanTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(FriendlyNetworkException())
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val normPlayer = playerTag?.trim()?.removePrefix("#")?.uppercase()?.replace('O', '0')?.takeIf { it.isNotEmpty() }
        val base = "${settings.cleanBaseUrl}/v1/clan/$enc/war"
        val withPlayer = if (normPlayer != null) "$base?playerTag=${URLEncoder.encode(normPlayer, "UTF-8")}" else base
        val fullUrl = if (forceRefresh) {
            if ('?' in withPlayer) "$withPlayer&refresh=1" else "$withPlayer?refresh=1"
        } else {
            withPlayer
        }
        val ttlMs = settings.refreshIntervalMin.coerceAtLeast(5) * 60L * 1000L
        return getCachedEndpoint(context, settings, fullUrl, ttlMs, forceRefresh)
    }

    suspend fun fetchPlayerInsights(
        context: Context,
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<PlayerInsightsResponse> {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(FriendlyNetworkException())
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/insights/$enc$suffix", 15L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchClanGames(
        context: Context,
        clanTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<ClanGamesResponse> {
        val normalized = clanTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(FriendlyNetworkException())
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/clan/$enc/clangames$suffix", 10L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchPlayerSnapshots(
        context: Context,
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<PlayerSnapshotsResponse> {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(FriendlyNetworkException())
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/player/$enc/snapshots$suffix", 10L * 60L * 1000L, forceRefresh)
    }

    suspend fun lookupStaticIds(
        ids: List<Int>,
        settings: OnlineSettings,
    ): Result<StaticLookupResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = ids.distinct().take(50)
            if (clean.isEmpty()) return@runCatching StaticLookupResponse()
            NetworkRetry.retryTransient(maxRetries = 3) {
                val url = "${settings.cleanBaseUrl}/v1/static/lookup?ids=${clean.joinToString(",")}"
                val (code, body) = getRequest(url, settings.clientToken)
                if (code !in 200..299) {
                    if (NetworkRetry.isRetryableHttpCode(code)) throw HttpRetryableException(code)
                    throw HttpFatalException(code)
                }
                json.decodeFromString(StaticLookupResponse.serializer(), body)
            }
        }.recoverCatching { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "lookupStaticIds failed: ${err.javaClass.simpleName}: ${err.message}")
            throw FriendlyNetworkException()
        }
    }

    private fun cleanCacheKey(fullUrl: String): String =
        fullUrl.replace(Regex("[?&]refresh=1$"), "")

    private fun cacheFile(context: Context, cleanUrl: String): File {
        val dir = File(context.cacheDir, "online_api_cache_v1").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(cleanUrl.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$digest.json")
    }

    private suspend inline fun <reified T> getCachedEndpoint(
        context: Context,
        settings: OnlineSettings,
        fullUrl: String,
        ttlMs: Long,
        forceRefresh: Boolean,
    ): Result<T> = withContext(Dispatchers.IO) {
        val cleanUrl = cleanCacheKey(fullUrl)
        val cached = cacheFile(context, cleanUrl)
        val now = System.currentTimeMillis()
        if (forceRefresh) {
            memoryCache.remove(cleanUrl)
        } else {
            memoryCache[cleanUrl]?.let { (ts, body) ->
                if ((now - ts) < ttlMs) {
                    runCatching { json.decodeFromString<T>(body) }
                        .onSuccess { return@withContext Result.success(it) }
                }
            }
            if (cached.exists() && (now - cached.lastModified()) < ttlMs) {
                runCatching {
                    val text = cached.readText(StandardCharsets.UTF_8)
                    val parsed = json.decodeFromString<T>(text)
                    memoryCache[cleanUrl] = cached.lastModified() to text
                    parsed
                }.onSuccess { return@withContext Result.success(it) }
            }
        }

        val attempt = runCatching {
            NetworkRetry.retryTransient(maxRetries = 3) {
                val (code, body) = getRequest(fullUrl, settings.clientToken)
                if (code !in 200..299) {
                    if (NetworkRetry.isRetryableHttpCode(code)) throw HttpRetryableException(code)
                    throw HttpFatalException(code)
                }
                val parsed = json.decodeFromString<T>(body)
                memoryCache[cleanUrl] = System.currentTimeMillis() to body
                runCatching { cached.writeText(body, StandardCharsets.UTF_8) }
                parsed
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "getCachedEndpoint failed for $cleanUrl: ${err.javaClass.simpleName}: ${err.message}")
        }
        if (attempt.isSuccess) return@withContext attempt

        // Fallback to stale memory/disk cache when offline
        memoryCache[cleanUrl]?.let { (_, body) ->
            runCatching { json.decodeFromString<T>(body) }
                .onSuccess { return@withContext Result.success(it) }
        }
        if (cached.exists()) {
            runCatching {
                val text = cached.readText(StandardCharsets.UTF_8)
                val parsed = json.decodeFromString<T>(text)
                memoryCache[cleanUrl] = cached.lastModified() to text
                parsed
            }.onSuccess { return@withContext Result.success(it) }
        }
        Result.failure(FriendlyNetworkException())
    }

    /** Verifies the in-game API token of [playerTag] via the Worker's `/v1/player/:tag/verify` route. */
    suspend fun verifyPlayerToken(
        playerTag: String,
        apiToken: String,
        settings: OnlineSettings,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
            require(normalized.isNotEmpty()) { "empty tag" }
            val encoded = URLEncoder.encode(normalized, "UTF-8")
            val bodyJson = "{\"token\":\"" + apiToken.trim().replace("\\", "\\\\").replace("\"", "\\\"") + "\"}"
            val reqBuilder = Request.Builder()
                .url("${settings.cleanBaseUrl}/v1/player/$encoded/verify")
                .post(okhttp3.RequestBody.create("application/json; charset=utf-8".toMediaTypeOrNull(), bodyJson))
                .header("Accept", "application/json")
                .header("User-Agent", "CCBuddy-Android/1.5")
            val tok = settings.clientToken.trim()
            if (tok.isNotEmpty()) reqBuilder.header("X-CCBuddy-Token", tok)
            NetworkRetry.apiHttpClient.newCall(reqBuilder.build()).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (res.code !in 200..299) throw HttpFatalException(res.code)
                Regex("\"valid\"\\s*:\\s*true").containsMatchIn(text)
            }
        }.recoverCatching { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "verifyPlayerToken failed: ${err.javaClass.simpleName}: ${err.message}")
            throw FriendlyNetworkException()
        }
    }

    private fun getRequest(urlString: String, clientToken: String): Pair<Int, String> {
        val reqBuilder = Request.Builder()
            .url(urlString)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", "CCBuddy-Android/1.5")
        val tok = clientToken.trim()
        if (tok.isNotEmpty()) {
            reqBuilder.header("X-CCBuddy-Token", tok)
        }
        NetworkRetry.apiHttpClient.newCall(reqBuilder.build()).execute().use { res ->
            val body = res.body?.string().orEmpty()
            return res.code to body
        }
    }
}
