package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OrePlannerTest {

    private fun loadBundledCatalog(): GameCatalog {
        val candidates = listOf(
            File("app/src/main/assets/game_catalog.json"),
            File("src/main/assets/game_catalog.json"),
        )
        return GameCatalog.fromJsonStrict(candidates.first { it.exists() }.readText())
    }

    @Test
    fun `OrePlanner computes remaining ores and estimates days with and without trader ore`() {
        val catalog = loadBundledCatalog()
        val gauntlet = catalog.equipmentByName("Giant Gauntlet")!!.first
        val rageVial = catalog.equipmentByName("Rage Vial")!!.first

        val export = VillageExport(
            tag = "#TEST1",
            timestamp = 1_750_000_000L,
            townHallLevel = 16,
            builderHutCount = 5,
            helpers = emptyList(),
            jobs = emptyList(),
            equipment = listOf(
                EquipmentEntry(gauntlet, 18),
                EquipmentEntry(rageVial, 15),
            ),
        )

        val allPlan = OrePlanner.calculate(
            export = export,
            onlinePlayer = null,
            catalog = catalog,
            filter = OreFilterMode.ALL,
            warsPerWeek = 3,
            warWinRatePct = 60,
            includeTraderOre = false,
        )
        assertEquals(2, allPlan.items.size)
        assertTrue(allPlan.totalStarryNeeded > 0L)
        assertTrue(allPlan.totalShinyNeeded > 0L)
        assertTrue(allPlan.estimatedDaysToMax > 0)

        val epicOnly = OrePlanner.calculate(
            export = export,
            onlinePlayer = null,
            catalog = catalog,
            filter = OreFilterMode.EPIC_ONLY,
            warsPerWeek = 3,
            warWinRatePct = 60,
            includeTraderOre = true,
        )
        assertEquals(1, epicOnly.items.size)
        assertTrue(epicOnly.dailyStarryIncome > allPlan.dailyStarryIncome)
        assertTrue(epicOnly.daysForStarry <= allPlan.daysForStarry)
    }
}
