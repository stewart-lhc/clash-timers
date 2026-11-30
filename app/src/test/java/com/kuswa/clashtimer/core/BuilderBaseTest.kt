package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuilderBaseTest {

    private fun loadFullAnonJson(): String =
        checkNotNull(javaClass.getResourceAsStream("/fixtures/export_full_anon.json")).bufferedReader().readText()

    @Test
    fun parsesBuilderBaseWithoutPollutingHomeJobsOrItems() {
        val export = (ExportParser.parse(loadFullAnonJson()) as ParseResult.Success).export
        assertEquals(10, export.builderHallLevel)
        assertEquals(10, export.clockTowerLevel)
        assertTrue(export.hasOttoOutpost)
        assertEquals(2, export.derivedBbBuilders)
        assertEquals(2723L, export.clockTowerCooldownRemaining)

        // export_full_anon has 3 BB builder timers (2 buildings2 + 1 traps2) and 1 Star Lab timer.
        assertEquals(3, export.bbBuilderJobs.size)
        assertEquals(1, export.bbLabJobs.size)
        assertTrue(export.bbLabJobs.first().dataId == 4000037)
        // BB items stay out of home `export.items` and home `export.jobs`.
        assertTrue(export.jobs.none { it.category == JobCategory.BB_BUILDER || it.category == JobCategory.BB_LAB })
        assertTrue(export.items.none { it.dataId == 1000034 })
    }

    @Test
    fun loadsBuilderBaseNamesAndUpgradeTimes() {
        val bbNamesJson = checkNotNull(javaClass.classLoader!!.getResourceAsStream("names_bb.json")
            ?: java.io.File("src/main/assets/names_bb.json").takeIf { it.exists() }?.inputStream())
            .bufferedReader().readText()
        val homeNamesJson = checkNotNull(java.io.File("src/main/assets/names.json").takeIf { it.exists() }?.inputStream())
            .bufferedReader().readText()
        val names = NameMap.fromJson(homeNamesJson, extraText = bbNamesJson)
        assertEquals("Clock Tower", names.nameOrNull(GameIds.CLOCK_TOWER))
        assertEquals("Builder Hall", names.nameOrNull(GameIds.BUILDER_HALL))
        assertEquals("Star Laboratory", names.nameOrNull(GameIds.STAR_LABORATORY))

        val bbTimesJson = java.io.File("src/main/assets/upgrade_times_bb.json").readText()
        val times = UpgradeTimes.fromJson(bbTimesJson)
        assertTrue((times.timeTo(GameIds.BUILDER_HALL, 10) ?: 0L) > 0L)
        assertTrue((times.timeTo(GameIds.CLOCK_TOWER, 10) ?: 0L) > 0L)
    }

    @Test
    fun clockTowerDurationScalesByLevelAndSpeedsUpBbJobs10x() {
        assertEquals(14 * 60L, ClockTower.durationSec(1))
        assertEquals(32 * 60L, ClockTower.durationSec(10))

        val s0 = SyncLogic.apply(AppState(), loadFullAnonJson()).state
        val export = s0.export!!
        val t0 = export.timestamp

        // Tapping Clock Tower at BH10 adds 32m boost window at 10x speed (9x extra saving = 9 * 32m = 288m).
        val s1 = WidgetActions.addBoost(s0, BoostType.CLOCK_TOWER, now = t0, settings = BoostSettings())
        val ctUse = s1.boosts.first { it.type == BoostType.CLOCK_TOWER }
        assertEquals(32 * 60L, ctUse.end - ctUse.start)

        val engine = TimerEngine()
        val sampleBbJob = export.bbBuilderJobs.first()
        val baseFinish = engine.finishTime(sampleBbJob, export, s0.links, s0.boosts)
        val boostedFinish = engine.finishTime(sampleBbJob, export, s1.links, s1.boosts)
        assertEquals(9L * 32 * 60L, baseFinish - boostedFinish)
    }

    @Test
    fun widgetModelBuildsBuilderBaseAndMixedScopes() {
        val state = SyncLogic.apply(AppState(), loadFullAnonJson()).state
        val export = state.export!!
        val bbModel = WidgetModelBuilder.build(
            state,
            AppSettings(villageScope = VillageScope.BUILDER_BASE),
            NameMap(emptyMap()),
            UpgradeTimes.EMPTY,
            export.timestamp,
        )
        assertEquals("Chief BH10", bbModel.title)
        assertEquals(3, bbModel.bbBuildersBusy)
        assertEquals(3, bbModel.bbBuildersTotal)
        assertEquals(3, bbModel.bbBuilderRows.size)
        assertEquals(RowKind.RUNNING, bbModel.bbLabRow.kind)
        assertEquals("BB BUILDERS 3/3", bbModel.bbBuildersLabel)
        assertEquals(4, bbModel.allRows.size)

        val mixed = WidgetModelBuilder.build(
            state,
            AppSettings(villageScope = VillageScope.MIXED),
            NameMap(emptyMap()),
            UpgradeTimes.EMPTY,
            export.timestamp,
        )
        assertEquals(export.builderJobs.size + export.labJobs.size + 1 + 4, mixed.allRows.size)
        assertFalse(mixed.builderRows.isEmpty())
        assertEquals(2723L, mixed.clockTowerCooldownLeft)
    }

    @Test
    fun allBuilderBaseAndUtilityIconsExistInAssets() {
        val iconsDir = java.io.File("src/main/assets/icons")
        val bbNamesJson = java.io.File("src/main/assets/names_bb.json").readText()
        val ids = Regex("\"(\\d+)\"\\s*:").findAll(bbNamesJson).map { it.groupValues[1] }.toList()
        assertEquals(49, ids.size)
        for (id in ids) {
            val f = java.io.File(iconsDir, "$id.webp")
            assertTrue("Missing Builder Base icon $id.webp", f.isFile && f.length() > 100)
        }
        for (extra in listOf("prospector", "alchemist", "study_soup", "clock_tower", "1000010")) {
            val f = java.io.File(iconsDir, "$extra.webp")
            assertTrue("Missing extra icon $extra.webp", f.isFile && f.length() > 100)
        }
    }
}
