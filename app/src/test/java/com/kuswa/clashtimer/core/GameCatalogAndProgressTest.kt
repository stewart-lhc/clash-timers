package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameCatalogAndProgressTest {

    private fun loadBundledCatalog(): GameCatalog {
        val candidates = listOf(
            File("app/src/main/assets/game_catalog.json"),
            File("src/main/assets/game_catalog.json"),
        )
        val file = candidates.first { it.exists() }
        return GameCatalog.fromJsonStrict(file.readText())
    }

    private fun loadFixture(name: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("fixtures/$name")
            ?: error("Missing fixture $name")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `bundled game_catalog loads items, equipment, zapQuake, and achievements`() {
        val catalog = loadBundledCatalog()
        assertTrue(catalog.itemsById.size >= 150)
        assertTrue(catalog.equipmentById.size >= 30)
        assertTrue(catalog.data.zapQuake.defenses.isNotEmpty())
        assertTrue(catalog.data.zapQuake.lightning.isNotEmpty())
        assertTrue(catalog.data.zapQuake.earthquake.isNotEmpty())
        assertNotNull(catalog.achievementTiers("Games Champion"))
        assertTrue(catalog.starBonus(17).shiny > 0)
        assertTrue("Expected >= 34 ranked league tiers, got ${catalog.data.leagueTiers.size}", catalog.data.leagueTiers.size >= 34)
        val byName = catalog.rankedLeagueTier("Electro League 32")
        val byId = catalog.rankedLeagueTier(id = 105000032)
        assertNotNull(byName)
        assertNotNull(byId)
        assertEquals(18, byName!!.battleCount)
        assertEquals(20, byName.promotePct)
        assertEquals(3000, byName.maxWeeklyMedals)
        assertEquals(byName, byId)
    }

    @Test
    fun `ExportParser extracts full inventory, equipment, blacksmith, hero hall, and cosmetics`() {
        val raw = loadFixture("export_full_anon.json")
        val res = ExportParser.parse(raw) as ParseResult.Success
        val exp = res.export
        assertTrue(exp.inventory.isNotEmpty())
        assertTrue(exp.equipment.isNotEmpty())
        assertEquals(9, exp.blacksmithLevel)
        assertEquals(10, exp.heroHallLevel)
        assertTrue(exp.cosmetics.skins > 0)
        assertTrue(exp.cosmetics.decos > 0)
        assertTrue(exp.cosmetics.houseParts > 0)
        assertTrue(exp.cosmetics.emotes > 0)
    }

    @Test
    fun `VillageProgressEngine computes non-negative maxing stats, Gold Pass scaling, ROI, and collisions`() {
        val catalog = loadBundledCatalog()
        val exp = (ExportParser.parse(loadFixture("export_full_anon.json")) as ParseResult.Success).export

        val report0 = VillageProgressEngine.evaluate(
            export = exp,
            catalog = catalog,
            builderCount = 6,
            goldPassBoostPct = 0,
            now = exp.timestamp,
        )
        val report20 = VillageProgressEngine.evaluate(
            export = exp,
            catalog = catalog,
            builderCount = 6,
            goldPassBoostPct = 20,
            now = exp.timestamp,
        )

        assertTrue(report0.overall.pct in 1..100)
        assertTrue(report0.remainingBuilderSecRaw >= 0L)
        assertTrue(report0.remainingGold >= 0L)
        assertTrue(report0.remainingWallGold >= 0L)
        assertTrue(report20.remainingBuilderSecEffective <= report0.remainingBuilderSecEffective)
        assertTrue(report20.remainingGold <= report0.remainingGold)
        assertTrue(report0.magicItemTop.isNotEmpty())
        assertTrue(report0.magicItemTop[0].timeSavedSec >= report0.magicItemTop.last().timeSavedSec)

        // Collision detector
        val now = 10_000L
        val modelWithCollision = WidgetModel(
            hasData = true,
            playerName = "Chief",
            townHall = 17,
            buildersBusy = 2,
            buildersTotal = 6,
            goblinWorking = false,
            bite = BoostPill(BoostType.BUILDER_BITE, null),
            builderPotion = BoostPill(BoostType.BUILDER_POTION, null),
            researchPotion = BoostPill(BoostType.RESEARCH_POTION, null),
            petPotion = BoostPill(BoostType.PET_POTION, null),
            studySoup = BoostPill(BoostType.STUDY_SOUP, null),
            builderRows = listOf(
                WidgetRow(RowKind.RUNNING, "X-Bow", "11", true, listOf(1000021), "XB", finishAt = now + 5000L, remaining = 5000L, progress = 0.5f, button = RowButton.NONE),
                WidgetRow(RowKind.RUNNING, "Inferno Tower", "10", true, listOf(1000027), "IT", finishAt = now + 7000L, remaining = 7000L, progress = 0.5f, button = RowButton.NONE),
            ),
            labRow = WidgetModelBuilder.idleRow("Lab", GameIds.LABORATORY),
            petRow = WidgetModelBuilder.idleRow("Pet", GameIds.PET_HOUSE),
            footerLeft = emptyList(),
            footerRight = "",
            syncFailed = false,
            nextChangeAt = null,
        )
        val collisions = VillageProgressEngine.detectBuilderCollisions(modelWithCollision, now)
        assertEquals(1, collisions.size)
        assertEquals(2000L, collisions[0].gapSec)
    }

    @Test
    fun `ArmyReadinessChecker offline mode evaluates export inventory and underleveled warnings`() {
        val catalog = loadBundledCatalog()
        val exp = (ExportParser.parse(loadFixture("export_full_anon.json")) as ParseResult.Success).export
        val army = ParsedArmy(
            heroes = listOf(ParsedHero(0, "Barbarian King", equipmentNames = listOf("Giant Gauntlet"))),
            troops = listOf(ParsedUnit(8, "Dragon", 5, "Troop", 20, isFlying = true)),
            spells = listOf(ParsedUnit(2, "Rage", 2, "Spell", 2)),
            sieges = listOf(ParsedUnit(52, "Battle Blimp", 1, "Siege", 1)),
        )
        val res = ArmyReadinessChecker.evaluateOffline(army, exp, catalog)
        assertEquals(ReadinessLevel.READY, res.level)
        assertTrue(res.readyCount >= 4)
    }
}
