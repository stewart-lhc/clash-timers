package com.kuswa.clashtimer.core

import kotlin.math.ceil

enum class OreFilterMode {
    ALL,
    EPIC_ONLY,
    EQUIPPED_ONLY,
}

enum class OreType {
    SHINY,
    GLOWY,
    STARRY,
}

data class EquipmentOreNeed(
    val dataId: Int,
    val name: String,
    val hero: String,
    val isEpic: Boolean,
    val currentLevel: Int,
    val targetLevel: Int,
    val shinyNeeded: Long,
    val glowyNeeded: Long,
    val starryNeeded: Long,
)

data class OrePlanResult(
    val townHallLevel: Int,
    val items: List<EquipmentOreNeed>,
    val totalShinyNeeded: Long,
    val totalGlowyNeeded: Long,
    val totalStarryNeeded: Long,
    val dailyShinyIncome: Double,
    val dailyGlowyIncome: Double,
    val dailyStarryIncome: Double,
    val daysForShiny: Int,
    val daysForGlowy: Int,
    val daysForStarry: Int,
    val bottleneckOre: OreType,
    val estimatedDaysToMax: Int,
)

/**
 * Calculates remaining Shiny, Glowy, and Starry Ore required for Hero Equipment and estimates
 * completion days based on Town Hall Star Bonus, weekly Clan War frequency/win-rate, and optional Trader Raid Medal ore.
 */
object OrePlanner {

    fun calculate(
        export: VillageExport?,
        onlinePlayer: OnlinePlayer?,
        catalog: GameCatalog,
        filter: OreFilterMode = OreFilterMode.ALL,
        warsPerWeek: Int = 3,
        warWinRatePct: Int = 60,
        includeTraderOre: Boolean = false,
    ): OrePlanResult {
        val th = (onlinePlayer?.townHallLevel ?: export?.townHallLevel ?: 16).coerceIn(8, 19)

        // Collect equipped names if online data is present
        val equippedLower = onlinePlayer?.heroes
            ?.flatMap { it.equipment }
            ?.map { it.name.trim().lowercase() }
            ?.toSet()
            ?: emptySet()

        // Prefer export.equipment if present (has exact dataIds and works offline), else fall back to onlinePlayer.heroEquipment
        val ownedList: List<Pair<Int, Int>> = when {
            export != null && export.equipment.isNotEmpty() -> {
                val onlineByName = onlinePlayer?.heroEquipment
                    ?.associate { it.name.trim().lowercase() to it.level }
                    ?: emptyMap()
                export.equipment.map { e ->
                    val meta = catalog.equipment(e.dataId)
                    val onlineLvl = meta?.let { onlineByName[it.name.trim().lowercase()] }
                    e.dataId to maxOf(e.level, onlineLvl ?: 0)
                }
            }
            onlinePlayer != null && onlinePlayer.heroEquipment.isNotEmpty() -> {
                onlinePlayer.heroEquipment.mapNotNull { eq ->
                    catalog.equipmentByName(eq.name)?.first?.let { id -> id to eq.level }
                }
            }
            else -> emptyList()
        }

        val items = mutableListOf<EquipmentOreNeed>()
        var totShiny = 0L
        var totGlowy = 0L
        var totStarry = 0L

        for ((dataId, curLvl) in ownedList) {
            val meta = catalog.equipment(dataId) ?: continue
            if (filter == OreFilterMode.EPIC_ONLY && !meta.isEpic) continue
            if (filter == OreFilterMode.EQUIPPED_ONLY &&
                equippedLower.isNotEmpty() &&
                meta.name.trim().lowercase() !in equippedLower
            ) {
                continue
            }

            val maxLvl = meta.maxLevel
            val clampedCur = curLvl.coerceIn(0, maxLvl)
            if (clampedCur >= maxLvl) continue

            var shiny = 0L
            var glowy = 0L
            var starry = 0L
            for (lvl in (clampedCur + 1)..maxLvl) {
                val info = meta.levels.firstOrNull { it.lvl == lvl } ?: continue
                shiny += info.shiny
                glowy += info.glowy
                starry += info.starry
            }
            if (shiny + glowy + starry <= 0L) continue

            totShiny += shiny
            totGlowy += glowy
            totStarry += starry
            items += EquipmentOreNeed(
                dataId = dataId,
                name = meta.name,
                hero = meta.hero,
                isEpic = meta.isEpic,
                currentLevel = clampedCur,
                targetLevel = maxLvl,
                shinyNeeded = shiny,
                glowyNeeded = glowy,
                starryNeeded = starry,
            )
        }

        items.sortWith(compareByDescending<EquipmentOreNeed> { it.starryNeeded }.thenByDescending { it.glowyNeeded })

        val starBonus = catalog.starBonus(th)
        val warOre = catalog.warOre(th)
        val clampedWars = warsPerWeek.coerceIn(0, 4)
        val winRatio = warWinRatePct.coerceIn(0, 100) / 100.0
        // Winning war gives 100% of 2 attacks, losing gives 50% of 2 attacks
        val avgWarMultiplierPerWar = 2.0 * (winRatio * 1.0 + (1.0 - winRatio) * 0.5)
        val dailyWarFactor = (clampedWars * avgWarMultiplierPerWar) / 7.0

        val traderDailyShiny = if (includeTraderOre) 1000.0 / 7.0 else 0.0
        val traderDailyGlowy = if (includeTraderOre) 100.0 / 7.0 else 0.0
        val traderDailyStarry = if (includeTraderOre) 10.0 / 7.0 else 0.0

        val dailyShiny = starBonus.shiny + warOre.shiny * dailyWarFactor + traderDailyShiny
        val dailyGlowy = starBonus.glowy + warOre.glowy * dailyWarFactor + traderDailyGlowy
        val dailyStarry = starBonus.starry + warOre.starry * dailyWarFactor + traderDailyStarry

        val dShiny = if (totShiny <= 0L) 0 else if (dailyShiny > 0.0) ceil(totShiny / dailyShiny).toInt() else Int.MAX_VALUE
        val dGlowy = if (totGlowy <= 0L) 0 else if (dailyGlowy > 0.0) ceil(totGlowy / dailyGlowy).toInt() else Int.MAX_VALUE
        val dStarry = if (totStarry <= 0L) 0 else if (dailyStarry > 0.0) ceil(totStarry / dailyStarry).toInt() else Int.MAX_VALUE

        val maxDays = maxOf(dShiny, dGlowy, dStarry)
        val bottleneck = when (maxDays) {
            dStarry -> OreType.STARRY
            dGlowy -> OreType.GLOWY
            else -> OreType.SHINY
        }

        return OrePlanResult(
            townHallLevel = th,
            items = items,
            totalShinyNeeded = totShiny,
            totalGlowyNeeded = totGlowy,
            totalStarryNeeded = totStarry,
            dailyShinyIncome = dailyShiny,
            dailyGlowyIncome = dailyGlowy,
            dailyStarryIncome = dailyStarry,
            daysForShiny = dShiny,
            daysForGlowy = dGlowy,
            daysForStarry = dStarry,
            bottleneckOre = bottleneck,
            estimatedDaysToMax = maxDays,
        )
    }
}
