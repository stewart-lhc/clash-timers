package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class CatalogLevel(
    val lvl: Int,
    val cost: Long = 0L,
    val time: Long = 0L,
    val thReq: Int = 1,
    val hp: Int? = null,
    val dmg: Int? = null,
    val eqPct: Double? = null,
)

@Serializable
data class CatalogItem(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val village: String = "home",
    val resource: String = "gold",
    val countsByTh: Map<String, Int> = emptyMap(),
    val levels: List<CatalogLevel> = emptyList(),
) {
    fun maxLevelForTh(th: Int): Int =
        levels.filter { it.thReq <= th }.maxOfOrNull { it.lvl } ?: 0

    fun expectedCountForTh(th: Int): Int {
        if (countsByTh.isEmpty()) {
            val minTh = levels.minOfOrNull { it.thReq } ?: Int.MAX_VALUE
            return if (th >= minTh) 1 else 0
        }
        return countsByTh[th.toString()] ?: 0
    }

    fun levelInfo(lvl: Int): CatalogLevel? = levels.firstOrNull { it.lvl == lvl }
}

@Serializable
data class CatalogEquipmentLevel(
    val lvl: Int,
    val shiny: Int = 0,
    val glowy: Int = 0,
    val starry: Int = 0,
    val bsReq: Int = 1,
)

@Serializable
data class CatalogEquipment(
    val id: String = "",
    val name: String = "",
    val hero: String = "",
    val rarity: String = "common",
    val maxLevel: Int = 18,
    val levels: List<CatalogEquipmentLevel> = emptyList(),
) {
    val isEpic: Boolean get() = rarity.equals("epic", ignoreCase = true)
}

@Serializable
data class OreIncomeEntry(
    val shiny: Int = 0,
    val glowy: Int = 0,
    val starry: Int = 0,
)

@Serializable
data class WarLeagueInfo(
    val firstPlace: Int = 0,
    val positionDiff: Int = 0,
    val bonusReward: Int = 0,
    val minBonuses: Int = 0,
    val promotions: Int = 0,
    val demotions: Int = 0,
)

@Serializable
data class RankedLeagueTierInfo(
    val id: Int = 0,
    val tier: Int = 0,
    val groupSize: Int = 100,
    val battleCount: Int = 0,
    val promotePct: Int = 0,
    val demotePct: Int = 0,
    val maxWeeklyMedals: Int = 0,
    val battleModifier: String? = null,
) {
    val isLegendTier: Boolean get() = tier >= 34
    val isTopLegendDaily: Boolean get() = tier >= 36
}

@Serializable
data class AchievementTierInfo(
    val tier: Int,
    val req: Long = 0L,
    val reqText: String? = null,
    val gems: Int = 0,
)

@Serializable
data class ZapDefenseLevel(
    val lvl: Int,
    val hp: Int,
)

@Serializable
data class ZapDefense(
    val dataId: Int,
    val name: String,
    val levels: List<ZapDefenseLevel> = emptyList(),
)

@Serializable
data class ZapQuakeData(
    val lightning: Map<String, Int> = emptyMap(),
    val earthquake: Map<String, Double> = emptyMap(),
    val defenses: List<ZapDefense> = emptyList(),
)

@Serializable
data class GameCatalogData(
    val source: String = "",
    val items: Map<String, CatalogItem> = emptyMap(),
    val equipment: Map<String, CatalogEquipment> = emptyMap(),
    val starBonusByTh: Map<String, OreIncomeEntry> = emptyMap(),
    val warOreByTh: Map<String, OreIncomeEntry> = emptyMap(),
    val warLeagues: Map<String, WarLeagueInfo> = emptyMap(),
    val leagueTiers: Map<String, RankedLeagueTierInfo> = emptyMap(),
    val achievements: Map<String, List<AchievementTierInfo>> = emptyMap(),
    val zapQuake: ZapQuakeData = ZapQuakeData(),
)

/**
 * Pure-Kotlin wrapper around `assets/game_catalog.json` providing fast lookups for
 * full-village progress, hero equipment ore planning, ZapQuake math, CWL rules, and achievements.
 */
class GameCatalog(val data: GameCatalogData) {
    val itemsById: Map<Int, CatalogItem> =
        data.items.entries.mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }.toMap()

    val equipmentById: Map<Int, CatalogEquipment> =
        data.equipment.entries.mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }.toMap()

    private val itemsByNameLower: Map<String, Pair<Int, CatalogItem>> =
        itemsById.entries.associate { (id, item) -> item.name.trim().lowercase(Locale.US) to (id to item) }

    private val equipmentByNameLower: Map<String, Pair<Int, CatalogEquipment>> =
        equipmentById.entries.associate { (id, eq) -> eq.name.trim().lowercase(Locale.US) to (id to eq) }

    private val warLeaguesByNameLower: Map<String, WarLeagueInfo> =
        data.warLeagues.entries.associate { (k, v) -> k.trim().lowercase(Locale.US) to v }

    private val leagueTiersByNameLower: Map<String, RankedLeagueTierInfo> =
        data.leagueTiers.entries.associate { (k, v) -> k.trim().lowercase(Locale.US) to v }

    private val leagueTiersById: Map<Int, RankedLeagueTierInfo> =
        data.leagueTiers.values.filter { it.id > 0 }.associateBy { it.id }

    private val achievementsByNameLower: Map<String, List<AchievementTierInfo>> =
        data.achievements.entries.associate { (k, v) -> k.trim().lowercase(Locale.US) to v }

    fun item(dataId: Int): CatalogItem? = itemsById[dataId]

    fun itemByName(englishName: String, village: String = "home"): Pair<Int, CatalogItem>? {
        val key = englishName.trim().lowercase(Locale.US)
        val exact = itemsByNameLower[key]
        if (exact != null && exact.second.village == village) return exact
        return itemsById.entries.firstOrNull {
            it.value.village == village && it.value.name.equals(englishName.trim(), ignoreCase = true)
        }?.let { it.key to it.value } ?: exact
    }

    fun equipment(dataId: Int): CatalogEquipment? = equipmentById[dataId]

    fun equipmentByName(englishName: String): Pair<Int, CatalogEquipment>? =
        equipmentByNameLower[englishName.trim().lowercase(Locale.US)]

    fun starBonus(th: Int): OreIncomeEntry =
        data.starBonusByTh[th.toString()]
            ?: data.starBonusByTh.entries.maxByOrNull { it.key.toIntOrNull() ?: 0 }?.value
            ?: OreIncomeEntry()

    fun warOre(th: Int): OreIncomeEntry =
        data.warOreByTh[th.toString()]
            ?: data.warOreByTh.entries.maxByOrNull { it.key.toIntOrNull() ?: 0 }?.value
            ?: OreIncomeEntry()

    fun warLeague(name: String?): WarLeagueInfo? =
        name?.trim()?.lowercase(Locale.US)?.let { warLeaguesByNameLower[it] }

    fun rankedLeagueTier(name: String? = null, id: Int? = null): RankedLeagueTierInfo? =
        (if (id != null && id > 0) leagueTiersById[id] else null)
            ?: name?.trim()?.lowercase(Locale.US)?.let { leagueTiersByNameLower[it] }

    fun achievementTiers(name: String): List<AchievementTierInfo>? =
        achievementsByNameLower[name.trim().lowercase(Locale.US)]

    companion object {
        val EMPTY = GameCatalog(GameCatalogData())
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(text: String): GameCatalog {
            val decoded = runCatching { json.decodeFromString(GameCatalogData.serializer(), text) }
                .getOrDefault(GameCatalogData())
            return GameCatalog(decoded)
        }

        fun fromJsonStrict(text: String): GameCatalog =
            GameCatalog(json.decodeFromString(GameCatalogData.serializer(), text))
    }
}
