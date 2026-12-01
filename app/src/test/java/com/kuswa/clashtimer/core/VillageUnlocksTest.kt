package com.kuswa.clashtimer.core

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageUnlocksTest {

    private fun assetFile(relPath: String): File = listOf(
        File("src/main/assets/$relPath"),
        File("app/src/main/assets/$relPath"),
    ).firstOrNull { it.isFile }
        ?: error("Missing test asset: $relPath from cwd=${File(".").absolutePath}")

    private fun buildModel(json: String, now: Long = 1000L): WidgetModel {
        val state = (SyncLogic.apply(AppState(), json) as SyncLogic.Outcome.Synced).state
        return WidgetModelBuilder.build(
            state = state,
            settings = AppSettings(villageScope = VillageScope.MIXED),
            names = NameMap(emptyMap()),
            times = UpgradeTimes.EMPTY,
            now = now,
        )
    }

    @Test
    fun officialFacilityUnlocksJsonMatchesConstants() {
        val root = Json.parseToJsonElement(assetFile("facility_unlocks.json").readText()).jsonObject
        val home = root.getValue("home_buildings").jsonObject
        val helpers = root.getValue("helpers").jsonObject
        val bb = root.getValue("builder_base_buildings").jsonObject

        fun reqTh(obj: kotlinx.serialization.json.JsonObject, key: String): Int =
            obj.getValue(key).jsonObject.getValue("required_townhall").jsonPrimitive.int

        fun reqBh(obj: kotlinx.serialization.json.JsonObject, key: String): Int =
            obj.getValue(key).jsonObject.getValue("required_builderhall").jsonPrimitive.int

        assertEquals(VillageUnlocks.MIN_TH_LABORATORY, reqTh(home, "laboratory"))
        assertEquals(VillageUnlocks.MIN_TH_BUILDER_BASE, reqTh(home, "builder_base"))
        assertEquals(VillageUnlocks.MIN_TH_HELPER_HUT, reqTh(home, "helper_hut"))
        assertEquals(VillageUnlocks.MIN_TH_PET_HOUSE, reqTh(home, "pet_house"))

        assertEquals(VillageUnlocks.MIN_TH_LAB_ASSISTANT, reqTh(helpers, "lab_assistant"))
        assertEquals(VillageUnlocks.MIN_TH_APPRENTICE, reqTh(helpers, "apprentice"))
        assertEquals(VillageUnlocks.MIN_TH_PROSPECTOR, reqTh(helpers, "prospector"))
        assertEquals(VillageUnlocks.MIN_TH_ALCHEMIST, reqTh(helpers, "alchemist"))

        assertEquals(VillageUnlocks.MIN_BH_STAR_LABORATORY, reqBh(bb, "star_laboratory"))
        assertEquals(VillageUnlocks.MIN_BH_CLOCK_TOWER, reqBh(bb, "clock_tower"))
        assertEquals(VillageUnlocks.MIN_BH_OTTO_OUTPOST, reqBh(bb, "otto_outpost"))
    }

    @Test
    fun th2HidesLabPetsBuilderBaseAndHelpersEvenWithGhostBuildings2() {
        val variants = listOf(
            // (1) without buildings2
            """
            {
              "tag": "#TH2A",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 2},
                {"data": 1000015, "lvl": 1, "cnt": 2},
                {"data": 1000008, "lvl": 2, "timer": 300}
              ]
            }
            """.trimIndent(),
            // (2) with ghost lvl=0 BH
            """
            {
              "tag": "#TH2B",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 2},
                {"data": 1000015, "lvl": 1, "cnt": 2},
                {"data": 1000008, "lvl": 2, "timer": 300}
              ],
              "buildings2": [
                {"data": 1000034, "lvl": 0}
              ]
            }
            """.trimIndent(),
            // (3) with ghost lvl=1 BH + Star Lab + Clock Tower cooldown
            """
            {
              "tag": "#TH2C",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 2},
                {"data": 1000015, "lvl": 1, "cnt": 2},
                {"data": 1000008, "lvl": 2, "timer": 300}
              ],
              "buildings2": [
                {"data": 1000034, "lvl": 1},
                {"data": 1000046, "lvl": 1}
              ],
              "boosts": {"clocktower_cooldown": 1200}
            }
            """.trimIndent(),
        )

        for (json in variants) {
            val m = buildModel(json)
            assertEquals(2, m.townHall)
            assertFalse(m.hasLaboratory)
            assertFalse(m.hasPetHouse)
            assertFalse(m.hasBuilderBase)
            assertFalse(m.hasStarLaboratory)
            assertFalse(m.hasClockTower)
            assertNull(m.builderHall)
            assertTrue(m.allHelperStatuses.isEmpty())
            assertEquals(1, m.builderRows.size)
            assertEquals(RowButton.NONE, m.builderRows.single().button)
            assertEquals(m.builderRows, m.allRows)
        }
    }

    @Test
    fun th3GatesLaboratoryOnBuiltStatus() {
        val unbuilt = """
            {
              "tag": "#TH3A",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 3},
                {"data": 1000015, "lvl": 1, "cnt": 2}
              ]
            }
        """.trimIndent()
        val mUnbuilt = buildModel(unbuilt)
        assertFalse(mUnbuilt.hasLaboratory)
        assertFalse(mUnbuilt.hasBuilderBase)
        assertFalse(mUnbuilt.hasPetHouse)

        val underConstruction = """
            {
              "tag": "#TH3B",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 3},
                {"data": 1000015, "lvl": 1, "cnt": 2},
                {"data": 1000007, "lvl": 0, "timer": 600}
              ]
            }
        """.trimIndent()
        val mBuilding = buildModel(underConstruction)
        assertFalse(mBuilding.hasLaboratory)

        val built = """
            {
              "tag": "#TH3C",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 3},
                {"data": 1000015, "lvl": 1, "cnt": 2},
                {"data": 1000007, "lvl": 1}
              ]
            }
        """.trimIndent()
        val mBuilt = buildModel(built)
        assertTrue(mBuilt.hasLaboratory)
        assertFalse(mBuilt.hasBuilderBase)
        assertFalse(mBuilt.hasPetHouse)
    }

    @Test
    fun th4AndBuilderHallGatesStarLabAndClockTower() {
        val bh1NoStarLab = """
            {
              "tag": "#TH4A",
              "timestamp": 1000,
              "buildings": [{"data": 1000001, "lvl": 4}, {"data": 1000007, "lvl": 2}],
              "buildings2": [{"data": 1000034, "lvl": 1}]
            }
        """.trimIndent()
        val mBh1 = buildModel(bh1NoStarLab)
        assertTrue(mBh1.hasBuilderBase)
        assertFalse(mBh1.hasStarLaboratory)
        assertFalse(mBh1.hasClockTower)

        val bh2StarLab = """
            {
              "tag": "#TH4B",
              "timestamp": 1000,
              "buildings": [{"data": 1000001, "lvl": 4}, {"data": 1000007, "lvl": 2}],
              "buildings2": [{"data": 1000034, "lvl": 2}, {"data": 1000046, "lvl": 1}]
            }
        """.trimIndent()
        val mBh2 = buildModel(bh2StarLab)
        assertTrue(mBh2.hasBuilderBase)
        assertTrue(mBh2.hasStarLaboratory)
        assertFalse(mBh2.hasClockTower)

        val bh4ClockTower = """
            {
              "tag": "#TH4C",
              "timestamp": 1000,
              "buildings": [{"data": 1000001, "lvl": 4}, {"data": 1000007, "lvl": 2}],
              "buildings2": [
                {"data": 1000034, "lvl": 4},
                {"data": 1000046, "lvl": 3},
                {"data": 1000039, "lvl": 1}
              ]
            }
        """.trimIndent()
        val mBh4 = buildModel(bh4ClockTower)
        assertTrue(mBh4.hasBuilderBase)
        assertTrue(mBh4.hasStarLaboratory)
        assertTrue(mBh4.hasClockTower)
    }

    @Test
    fun th9LabAssistantLinksOnlyLabJobsAndNotBuilderJobs() {
        val th9 = """
            {
              "tag": "#TH9A",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 9},
                {"data": 1000015, "lvl": 1, "cnt": 4},
                {"data": 1000007, "lvl": 7},
                {"data": 1000093, "lvl": 1},
                {"data": 1000008, "lvl": 10, "timer": 3600}
              ],
              "units": [
                {"data": 4000000, "lvl": 5, "timer": 7200}
              ],
              "helpers": [
                {"data": 93000001, "lvl": 1, "helper_cooldown": 0}
              ]
            }
        """.trimIndent()
        val m = buildModel(th9)
        assertEquals(RowButton.LINK, m.labRow.button)
        assertEquals(RowButton.NONE, m.builderRows.single().button)
    }

    @Test
    fun th13VsTh14PetHouseUnlock() {
        val th13 = """
            {
              "tag": "#TH13",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 13},
                {"data": 1000007, "lvl": 11}
              ],
              "buildings2": [{"data": 1000034, "lvl": 9}, {"data": 1000046, "lvl": 9}]
            }
        """.trimIndent()
        val m13 = buildModel(th13)
        assertTrue(m13.hasLaboratory)
        assertTrue(m13.hasBuilderBase)
        assertFalse(m13.hasPetHouse)

        val th14Building = """
            {
              "tag": "#TH14A",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 14},
                {"data": 1000007, "lvl": 12},
                {"data": 1000068, "lvl": 0, "timer": 10000}
              ]
            }
        """.trimIndent()
        assertFalse(buildModel(th14Building).hasPetHouse)

        val th14Built = """
            {
              "tag": "#TH14B",
              "timestamp": 1000,
              "buildings": [
                {"data": 1000001, "lvl": 14},
                {"data": 1000007, "lvl": 12},
                {"data": 1000068, "lvl": 1}
              ]
            }
        """.trimIndent()
        assertTrue(buildModel(th14Built).hasPetHouse)
    }
}
