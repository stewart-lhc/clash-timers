package com.kuswa.clashtimer.data

import android.content.Context
import com.kuswa.clashtimer.core.ClanGamesResponse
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
import okhttp3.Request
import java.io.BufferedReader
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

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
 * Lightweight HTTPS client for the CC Buddy Cloudflare Worker API.
 * Uses only platform HttpURLConnection + kotlinx.serialization so zero heavy dependencies are added.
 */
object OnlineApiClient {

    private val json = Json { ignoreUnknownKeys = true }
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    suspend fun fetchHealth(settings: OnlineSettings): Result<HealthStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${settings.cleanBaseUrl}/health"
            val (code, body) = getRequest(url, settings.clientToken)
            if (code !in 200..299) {
                error("HTTP $code: ${body.take(180)}")
            }
            json.decodeFromString(HealthStatus.serializer(), body)
        }
    }

    suspend fun fetchBundle(
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): OnlineFetchResult = withContext(Dispatchers.IO) {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) {
            return@withContext OnlineFetchResult.NetworkError("Empty player tag")
        }
        val encoded = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        val url = "${settings.cleanBaseUrl}/v1/bundle/$encoded$suffix"

        return@withContext try {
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
                        OnlineFetchResult.NetworkError(err?.message?.ifBlank { null } ?: "HTTP 404", 404)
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
                        else -> OnlineFetchResult.NetworkError(err?.message?.ifBlank { null } ?: "HTTP 503", 503)
                    }
                }
                else -> {
                    val err = runCatching { json.decodeFromString(WorkerErrorPayload.serializer(), body) }.getOrNull()
                    OnlineFetchResult.NetworkError(
                        err?.message?.ifBlank { null } ?: err?.error?.ifBlank { null } ?: "HTTP $code",
                        code,
                    )
                }
            }
        } catch (t: Throwable) {
            OnlineFetchResult.NetworkError("${t.javaClass.simpleName}: ${t.message ?: "Request failed"}")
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
        if (normalized.isEmpty()) return Result.failure(IllegalArgumentException("Empty clan tag"))
        val enc = URLEncoder.encode(normalized, "UTF-8")
        val suffix = if (forceRefresh) "?refresh=1" else ""
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/clan/$enc/warlog$suffix", 30L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchPlayerInsights(
        context: Context,
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<PlayerInsightsResponse> {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(IllegalArgumentException("Empty player tag"))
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
        if (normalized.isEmpty()) return Result.failure(IllegalArgumentException("Empty clan tag"))
        val enc = URLEncoder.encode(normalized, "UTF-8")
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/clan/$enc/clangames", 10L * 60L * 1000L, forceRefresh)
    }

    suspend fun fetchPlayerSnapshots(
        context: Context,
        playerTag: String,
        settings: OnlineSettings,
        forceRefresh: Boolean = false,
    ): Result<PlayerSnapshotsResponse> {
        val normalized = playerTag.trim().removePrefix("#").uppercase().replace('O', '0')
        if (normalized.isEmpty()) return Result.failure(IllegalArgumentException("Empty player tag"))
        val enc = URLEncoder.encode(normalized, "UTF-8")
        return getCachedEndpoint(context, settings, "${settings.cleanBaseUrl}/v1/player/$enc/snapshots", 10L * 60L * 1000L, forceRefresh)
    }

    suspend fun lookupStaticIds(
        ids: List<Int>,
        settings: OnlineSettings,
    ): Result<StaticLookupResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = ids.distinct().take(50)
            if (clean.isEmpty()) return@runCatching StaticLookupResponse()
            val url = "${settings.cleanBaseUrl}/v1/static/lookup?ids=${clean.joinToString(",")}"
            val (code, body) = getRequest(url, settings.clientToken)
            if (code !in 200..299) error("HTTP $code: ${body.take(180)}")
            json.decodeFromString(StaticLookupResponse.serializer(), body)
        }
    }

    private fun cacheFile(context: Context, fullUrl: String): File {
        val cleanUrl = fullUrl.removeSuffix("?refresh=1")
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
        val cached = cacheFile(context, fullUrl)
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached.exists() && (now - cached.lastModified()) < ttlMs) {
            runCatching {
                json.decodeFromString<T>(cached.readText(StandardCharsets.UTF_8))
            }.onSuccess { return@withContext Result.success(it) }
        }
        val attempt = runCatching {
            val reqBuilder = Request.Builder()
                .url(fullUrl)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", "CCBuddy-Android/1.4")
            val tok = settings.clientToken.trim()
            if (tok.isNotEmpty()) reqBuilder.header("X-CCBuddy-Token", tok)
            RemoteImageCache.httpClient.newCall(reqBuilder.build()).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("HTTP ${res.code}: ${body.take(180)}")
                val parsed = json.decodeFromString<T>(body)
                runCatching { cached.writeText(body, StandardCharsets.UTF_8) }
                parsed
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
        if (attempt.isSuccess) return@withContext attempt
        if (cached.exists()) {
            runCatching {
                json.decodeFromString<T>(cached.readText(StandardCharsets.UTF_8))
            }.onSuccess { return@withContext Result.success(it) }
        }
        attempt
    }

    private fun getRequest(urlString: String, clientToken: String): Pair<Int, String> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CCBuddy-Android/1.3")
            val tok = clientToken.trim()
            if (tok.isNotEmpty()) {
                setRequestProperty("X-CCBuddy-Token", tok)
            }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }
}
