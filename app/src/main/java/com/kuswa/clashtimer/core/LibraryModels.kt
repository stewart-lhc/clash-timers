package com.kuswa.clashtimer.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val libraryJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class VideoDto(
    val id: String,
    val platform: String,
    val externalId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String? = null,
    val durationSec: Int? = null,
    val lang: String = "zh",
    val startSec: Int = 0,
    val watchUrl: String,
    val embedUrl: String,
)

@Serializable
data class ParsedHero(
    val heroId: Int,
    val name: String,
    val mode: Int? = null,
    val petId: Int? = null,
    val petName: String? = null,
    val equipmentIds: List<Int> = emptyList(),
    val equipmentNames: List<String> = emptyList(),
)

@Serializable
data class ParsedUnit(
    val unitId: Int,
    val name: String,
    val count: Int,
    val type: String,
    val housingSpace: Int = 1,
    val isSuper: Boolean = false,
    val isFlying: Boolean = false,
)

@Serializable
data class ParsedArmy(
    val heroes: List<ParsedHero> = emptyList(),
    val troops: List<ParsedUnit> = emptyList(),
    val spells: List<ParsedUnit> = emptyList(),
    val sieges: List<ParsedUnit> = emptyList(),
    val ccTroops: List<ParsedUnit> = emptyList(),
    val ccSpells: List<ParsedUnit> = emptyList(),
    val housingSpace: Int = 0,
    val coreUnits: List<String> = emptyList(),
    val style: String = "ground",
    val archetypeKey: String = "general",
)

private val NOISE_WS_REGEX = Regex("\\s+")
private val NOISE_LINK_SUFFIX_REGEX = Regex("\\s*(?:Army|Base)\\s*Link\\b.*$", RegexOption.IGNORE_CASE)
private val NOISE_BP_SUFFIX_REGEX = Regex("\\s*[-–|]\\s*Blueprint(?:\\s*CoC)?\\s*$", RegexOption.IGNORE_CASE)

internal fun cleanDisplayTitle(raw: String): String {
    var s = raw
        .replace("🔗", " ")
        .replace(NOISE_WS_REGEX, " ")
        .trim()
    if (s.startsWith("Copy ", ignoreCase = true)) {
        s = s.substring(5).trim()
    } else if (s.startsWith("复制 ") || s.startsWith("复制配兵 ") || s.startsWith("复制阵型 ")) {
        s = s.removePrefix("复制配兵 ").removePrefix("复制阵型 ").removePrefix("复制 ").trim()
    }
    s = NOISE_LINK_SUFFIX_REGEX.replace(s, "").trim()
    s = NOISE_BP_SUFFIX_REGEX.replace(s, "").trim()
    return s
}

@Serializable
data class BaseLayoutItem(
    val id: String,
    val village: String = "home",
    val thLevel: Int = 17,
    val region: String = "global",
    val category: String = "war_anti3",
    val tags: List<String> = emptyList(),
    val titleZh: String = "",
    val titleEn: String = "",
    val imageUrl: String? = null,
    val fallbackImageUrl: String? = null,
    val copyUrl: String? = null,
    val cnShortCode: String? = null,
    val authorName: String = "",
    val sourceName: String = "",
    val sourceLabel: String = "",
    val qualityTier: String = "community",
    val sourceUrl: String? = null,
    val copyCount: Int = 0,
    val publishedAt: Long = 0L,
    val primaryVideo: VideoDto? = null,
    val altVideo: VideoDto? = null,
    val videoMatchType: String = "none",
    val searchFallbackUrl: String? = null,
) {
    fun localizedTitle(zh: Boolean): String {
        val raw = if (zh) titleZh.ifBlank { titleEn } else titleEn.ifBlank { titleZh }
        return cleanDisplayTitle(raw).ifBlank { raw }
    }
}

@Serializable
data class ArmyCompItem(
    val id: String,
    val thLevel: Int = 17,
    val region: String = "both",
    val style: String = "ground",
    val scenario: String = "war",
    val difficulty: Int = 2,
    val tags: List<String> = emptyList(),
    val coreUnits: List<String> = emptyList(),
    val titleZh: String = "",
    val titleEn: String = "",
    val summaryZh: String = "",
    val summaryEn: String = "",
    val copyUrl: String = "",
    val parsedArmy: ParsedArmy? = null,
    val housingSpace: Int = 0,
    val authorName: String = "",
    val sourceName: String = "",
    val sourceLabel: String = "",
    val qualityTier: String = "community",
    val sourceUrl: String? = null,
    val upvotes: Int = 0,
    val copyCount: Int = 0,
    val publishedAt: Long = 0L,
    val primaryVideo: VideoDto? = null,
    val altVideo: VideoDto? = null,
    val videoMatchType: String = "none",
    val searchFallbackUrl: String? = null,
) {
    fun localizedTitle(zh: Boolean): String {
        val raw = if (zh) titleZh.ifBlank { titleEn } else titleEn.ifBlank { titleZh }
        return cleanDisplayTitle(raw).ifBlank { raw }
    }

    fun localizedSummary(zh: Boolean): String =
        if (zh) summaryZh.ifBlank { summaryEn } else summaryEn.ifBlank { summaryZh }
}

@Serializable
data class LibrarySyncSourceInfo(
    @SerialName("source_name")
    val sourceName: String = "",
    @SerialName("last_run_at")
    val lastRunAt: Long = 0L,
    @SerialName("last_status")
    val lastStatus: String = "ok",
    @SerialName("items_upserted")
    val itemsUpserted: Int = 0,
)

@Serializable
data class LibraryMetaResponse(
    val totalBases: Int = 0,
    val globalBases: Int = 0,
    val cnBases: Int = 0,
    val builderBases: Int = 0,
    val totalArmies: Int = 0,
    val totalVideos: Int = 0,
    val availableTownHalls: List<Int> = emptyList(),
    val sources: List<LibrarySyncSourceInfo> = emptyList(),
)

@Serializable
data class LibraryBaseListResponse(
    val items: List<BaseLayoutItem> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
)

@Serializable
data class LibraryArmyListResponse(
    val items: List<ArmyCompItem> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
)

@Serializable
data class LibraryDetailResponse(
    val type: String = "base",
    val base: BaseLayoutItem? = null,
    val army: ArmyCompItem? = null,
    val relatedVideos: List<VideoDto> = emptyList(),
)

@Serializable
data class LibraryEventRequest(
    val type: String,
    val id: String,
    val action: String,
)

@Serializable
data class LibraryFavorites(
    val baseIds: Set<String> = emptySet(),
    val armyIds: Set<String> = emptySet(),
    val savedBases: List<BaseLayoutItem> = emptyList(),
    val savedArmies: List<ArmyCompItem> = emptyList(),
) {
    fun isBaseFavorited(id: String): Boolean = id in baseIds

    fun isArmyFavorited(id: String): Boolean = id in armyIds

    fun toggleBase(item: BaseLayoutItem): LibraryFavorites {
        return if (item.id in baseIds) {
            copy(
                baseIds = baseIds - item.id,
                savedBases = savedBases.filterNot { it.id == item.id },
            )
        } else {
            copy(
                baseIds = baseIds + item.id,
                savedBases = listOf(item) + savedBases.filterNot { it.id == item.id },
            )
        }
    }

    fun toggleArmy(item: ArmyCompItem): LibraryFavorites {
        return if (item.id in armyIds) {
            copy(
                armyIds = armyIds - item.id,
                savedArmies = savedArmies.filterNot { it.id == item.id },
            )
        } else {
            copy(
                armyIds = armyIds + item.id,
                savedArmies = listOf(item) + savedArmies.filterNot { it.id == item.id },
            )
        }
    }

    fun encode(): String = libraryJson.encodeToString(this)

    companion object {
        fun decode(raw: String?): LibraryFavorites {
            if (raw.isNullOrBlank()) return LibraryFavorites()
            return runCatching { libraryJson.decodeFromString<LibraryFavorites>(raw) }
                .getOrDefault(LibraryFavorites())
        }
    }
}
