package com.kuswa.clashtimer.core

import com.kuswa.clashtimer.core.SampleExports.names
import com.kuswa.clashtimer.core.SampleExports.times
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/**
 * Verifies one-time (non-recurrent) helper sessions where Clash exports `helper_timer > 0`
 * with `helper_recurrent: false` or omitted (e.g. assigning Builder's Apprentice to Royal Champion).
 */
class OneTimeHelperSessionTest {

    private val t0 = 1_795_000_000L
    private val cooldown = 82_600L // ~22h 56m until next session

    private fun royalChampionExport(
        helperTimer: Long = 3400L,
        remainingTimer: Long = 100_000L,
        helperRecurrentClause: String = "\"helper_recurrent\":false,",
        extraBuilderTimer: Long = 200_000L,
    ): String = """
        {
          "tag": "#RC001",
          "timestamp": $t0,
          "helpers": [
            {"data": 93000000, "lvl": 8, "helper_cooldown": $cooldown},
            {"data": 93000001, "lvl": 12, "helper_cooldown": $cooldown}
          ],
          "buildings": [
            {"data": 1000001, "lvl": 18, "cnt": 1},
            {"data": 1000015, "lvl": 7, "cnt": 5},
            {"data": 1000011, "lvl": 16, "timer": $extraBuilderTimer}
          ],
          "heroes": [
            {"data": 28000004, "lvl": 50, "timer": $remainingTimer, $helperRecurrentClause "helper_timer": $helperTimer}
          ]
        }
    """.trimIndent()

    private fun synced(json: String, old: AppState = AppState()): AppState =
        (SyncLogic.apply(old, json) as SyncLogic.Outcome.Synced).state

    @Test fun `one-time apprentice on Royal Champion with helper_recurrent false counts active session only`() {
        val state = synced(royalChampionExport(helperTimer = 3400L, remainingTimer = 100_000L))
        val export = state.export!!
        val rc = export.builderJobs.single { it.dataId == 28000004 }

        assertFalse(rc.helperLinked)
        assertEquals(3400L, rc.helperTimer)
        assertNull(state.links.apprenticeJobKey)

        // Lv.8 Apprentice saves 3400 * 8 = 27200 s during the active shift; no future 23 h sessions.
        val finish = TimerEngine().finishTime(rc, export, state.links, state.boosts)
        assertEquals(t0 + 100_000L - 27_200L, finish)
    }

    @Test fun `one-time apprentice with helper_recurrent omitted behaves identically and clears stale manual link`() {
        val prevJson = royalChampionExport(helperTimer = 0L, helperRecurrentClause = "")
        val prev = synced(prevJson).let {
            val wt = it.export!!.builderJobs.single { j -> j.dataId == 1000011 }
            WidgetActions.toggleHelper(it, wt.key)
        }
        assertEquals("BUILDER:1000011:17#0", prev.links.apprenticeJobKey)

        val nextJson = royalChampionExport(
            helperTimer = 3400L,
            remainingTimer = 100_000L,
            helperRecurrentClause = "",
        ).replace("\"timestamp\": $t0", "\"timestamp\": ${t0 + 60}")
        val next = synced(nextJson, old = prev)
        val export = next.export!!
        val rc = export.builderJobs.single { it.dataId == 28000004 }

        assertNull(next.links.apprenticeJobKey)
        assertEquals(export.timestamp + 100_000L - 27_200L, TimerEngine().finishTime(rc, export, next.links, next.boosts))
    }

    @Test fun `Royal Champion finishing mid-session completes at accelerated rate`() {
        // 9000 s left at T0, Lv.8 Apprentice (9x total speed) with 3400 s left -> finishes in 1000 s.
        val state = synced(royalChampionExport(helperTimer = 3400L, remainingTimer = 9_000L))
        val export = state.export!!
        val rc = export.builderJobs.single { it.dataId == 28000004 }

        assertEquals(t0 + 1_000L, TimerEngine().finishTime(rc, export, state.links, state.boosts))
    }

    @Test fun `one-time helper_timer stacks additively with Builder Potion`() {
        val json = royalChampionExport(helperTimer = 3400L, remainingTimer = 100_000L)
            .replace("\"heroes\": [", "\"boosts\": {\"builder_boost\": 3600},\n  \"heroes\": [")
        val state = synced(json)
        val export = state.export!!
        val rc = export.builderJobs.single { it.dataId == 28000004 }

        // Builder Potion (+9) + Apprentice Lv.8 (+8): 3600*9 + 3400*8 = 32400 + 27200 = 59600 s saved.
        assertEquals(t0 + 100_000L - 59_600L, TimerEngine().finishTime(rc, export, state.links, state.boosts))
    }

    @Test fun `widget, footer, and AllHelpers transition cleanly from Working to Cooldown to Ready`() {
        val state = synced(royalChampionExport(helperTimer = 3400L, remainingTimer = 100_000L))
        val export = state.export!!
        val rcKey = export.builderJobs.single { it.dataId == 28000004 }.key
        val settings = AppSettings()

        // During active session (T0 + 60): button is APPRENTICE, helperRecurrent=false, remaining reflects 27200 s saved.
        val duringEn = WidgetModelBuilder.build(state, settings, names, times, t0 + 60, ZoneOffset.UTC, EnglishCoreStrings)
        val rcRowEn = duringEn.builderRows.single { it.jobKey == rcKey }
        assertEquals(RowButton.APPRENTICE, rcRowEn.button)
        assertFalse(rcRowEn.helperRecurrent)
        assertEquals((100_000L - 27_200L) - 60L, rcRowEn.remaining)
        assertEquals(FooterPart("Apprentice: Champion"), duringEn.footerLeft.first())

        val zhNames = NameMap(mapOf(28000004 to "飞盾战神"))
        val duringZh = WidgetModelBuilder.build(state, settings, zhNames, times, t0 + 60, ZoneOffset.UTC, ChineseCoreStrings)
        assertEquals(FooterPart("学徒: 飞盾战神"), duringZh.footerLeft.first())

        val allDuring = AllHelpers.of(state, settings.boosts, t0 + 60)
        val apprDuring = allDuring.single { it.kind == VillageHelperKind.APPRENTICE } as AllHelperStatus.Working
        assertFalse(apprDuring.isRecurrent)
        assertNull(apprDuring.nextSession)
        assertEquals(28000004, apprDuring.job.dataId)

        // Exactly when helper_timer ends (T0 + 3400): button returns to LINK, footer to Cooldown, remaining continuous (no jump).
        val afterSession = WidgetModelBuilder.build(state, settings, names, times, t0 + 3400, ZoneOffset.UTC, EnglishCoreStrings)
        val rcRowAfter = afterSession.builderRows.single { it.jobKey == rcKey }
        assertEquals(RowButton.LINK, rcRowAfter.button)
        assertEquals(100_000L - 27_200L - 3400L, rcRowAfter.remaining)
        assertEquals(FooterPart("Apprentice: 22h"), afterSession.footerLeft.first())

        val allAfter = AllHelpers.of(state, settings.boosts, t0 + 3400)
        assertTrue(allAfter.single { it.kind == VillageHelperKind.APPRENTICE } is AllHelperStatus.Cooldown)

        // When cooldown ends (T0 + cooldown): Ready!
        val allReady = AllHelpers.of(state, settings.boosts, t0 + cooldown)
        assertTrue(allReady.single { it.kind == VillageHelperKind.APPRENTICE } is AllHelperStatus.Ready)
    }

    @Test fun `FinishNotices schedules wakeup alarm and notifies when one-time helper cooldown expires`() {
        val settings = AppSettings()

        // Use a longer upgrade so cooldown expires first and verify nextFinish picks T0 + cooldown even during active shift.
        val longUpgradeState = synced(royalChampionExport(helperTimer = 3400L, remainingTimer = 500_000L))
        assertEquals(t0 + cooldown, FinishNotices.nextFinish(longUpgradeState, settings, t0))

        val notices = FinishNotices.check(longUpgradeState, settings, names, t0 + cooldown).notices
        assertTrue(notices.any { it.title == "Builder's Apprentice is ready" })
    }

    @Test fun `one-time Lab Assistant applies active session only and ignores Goblin Researcher`() {
        val json = """
            {
              "tag": "#LAB01",
              "timestamp": $t0,
              "helpers": [{"data": 93000001, "lvl": 12, "helper_cooldown": $cooldown}],
              "buildings": [{"data": 1000007, "lvl": 16, "cnt": 1}],
              "units": [
                {"data": 4000008, "lvl": 12, "timer": 100000, "helper_recurrent": false, "helper_timer": 1800},
                {"data": 4000001, "lvl": 12, "timer": 80000, "extra": true, "helper_timer": 1800, "helper_recurrent": true}
              ]
            }
        """.trimIndent()
        val state = synced(json)
        val export = state.export!!
        val dragon = export.labJob!!
        val goblin = export.goblinLabJob!!

        assertNull(state.links.labAssistantJobKey)
        // Lv.12 Lab Assistant saves 1800 * 12 = 21600 s on own research only.
        assertEquals(t0 + 100_000L - 21_600L, TimerEngine().finishTime(dragon, export, state.links, state.boosts))
        // Goblin research ignores helper_timer and helper_recurrent.
        assertEquals(t0 + 80_000L, TimerEngine().finishTime(goblin, export, state.links, state.boosts))

        val model = WidgetModelBuilder.build(state, AppSettings(), names, times, t0 + 60, ZoneOffset.UTC)
        assertEquals(RowButton.LAB_ASSISTANT, model.labRow.button)
        assertFalse(model.labRow.helperRecurrent)
        assertEquals(RowButton.NONE, model.labGoblinRow!!.button)
    }

    @Test fun `numeric helper_recurrent 1 and 0 parse accurately`() {
        val json = """
            {
              "tag": "#NUM1",
              "timestamp": $t0,
              "buildings": [{"data": 1000011, "lvl": 16, "timer": 50000, "helper_recurrent": 0, "helper_timer": 100}],
              "heroes": [{"data": 28000004, "lvl": 50, "timer": 50000, "helper_recurrent": 1, "helper_timer": 200}]
            }
        """.trimIndent()
        val export = (ExportParser.parse(json) as ParseResult.Success).export
        val wt = export.builderJobs.single { it.dataId == 1000011 }
        val rc = export.builderJobs.single { it.dataId == 28000004 }
        assertFalse(wt.helperLinked)
        assertTrue(rc.helperLinked)
    }
}
