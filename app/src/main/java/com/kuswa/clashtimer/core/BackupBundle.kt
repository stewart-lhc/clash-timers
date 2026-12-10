package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

private val backupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class PersonalAssetBackup(
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val vault: PersonalVault = PersonalVault(),
    val favorites: LibraryFavorites = LibraryFavorites(),
    val chronicles: VillageChronicleStore = VillageChronicleStore(),
    val displayNames: Map<String, String> = emptyMap(),
    val userItems: UserItems = UserItems(),
    val verifiedTags: Set<String> = emptySet(),
)

object BackupCodec {
    const val PREFIX = "CCBUDDY-BACKUP-V1:"

    fun encodeToCode(bundle: PersonalAssetBackup): String {
        val jsonBytes = backupJson.encodeToString(bundle).toByteArray(StandardCharsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzip ->
                gzip.write(jsonBytes)
            }
            baos.toByteArray()
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return PREFIX + b64
    }

    fun decodeFromCode(raw: String): Result<PersonalAssetBackup> = runCatching {
        val cleaned = raw.trim()
        require(cleaned.isNotEmpty()) { "Empty backup code" }
        val jsonText = if (cleaned.startsWith("{")) {
            cleaned
        } else {
            val payload = cleaned.removePrefix(PREFIX).trim().replace(Regex("\\s+"), "")
            val compressed = Base64.getUrlDecoder().decode(payload)
            GZIPInputStream(ByteArrayInputStream(compressed)).use { gzip ->
                gzip.readBytes().toString(StandardCharsets.UTF_8)
            }
        }
        val decoded = backupJson.decodeFromString<PersonalAssetBackup>(jsonText)
        require(decoded.version >= 1) { "Unsupported backup version ${decoded.version}" }
        decoded
    }
}
