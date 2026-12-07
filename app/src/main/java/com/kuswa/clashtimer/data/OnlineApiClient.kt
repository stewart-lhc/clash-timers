package com.kuswa.clashtimer.data

import com.kuswa.clashtimer.core.HealthStatus
import com.kuswa.clashtimer.core.OnlineAccountSnapshot
import com.kuswa.clashtimer.core.OnlineSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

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
