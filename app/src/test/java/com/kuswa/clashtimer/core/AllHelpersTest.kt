package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AllHelpersTest {

    private fun loadFixture(): VillageExport {
        val stream = checkNotNull(javaClass.getResourceAsStream("/fixtures/export_full_anon.json"))
        val json = stream.bufferedReader().readText()
        return (ExportParser.parse(json) as ParseResult.Success).export
    }

    @Test
    fun tracksAllFourHelpersFromRealisticExport() {
        val export = loadFixture()
        assertEquals(4, export.helpers.size)
        val rawJson = checkNotNull(javaClass.getResourceAsStream("/fixtures/export_full_anon.json")).bufferedReader().readText()
        val state = SyncLogic.apply(AppState(), rawJson).state

        val statuses = AllHelpers.of(state, BoostSettings(), export.timestamp)
        assertEquals(
            listOf(
                VillageHelperKind.APPRENTICE,
                VillageHelperKind.LAB_ASSISTANT,
                VillageHelperKind.PROSPECTOR,
                VillageHelperKind.ALCHEMIST,
            ),
            statuses.map { it.kind },
        )

        val apprentice = statuses[0] as AllHelperStatus.Cooldown
        assertEquals(7, apprentice.level)
        assertEquals(export.timestamp + 64401L, apprentice.readyAt)

        val assistant = statuses[1] as AllHelperStatus.Working
        assertEquals(6, assistant.level)
        assertEquals(4000022, assistant.job.dataId)
        assertTrue(assistant.isRecurrent)

        val prospector = statuses[2] as AllHelperStatus.Cooldown
        assertEquals(1, prospector.level)
        assertEquals(export.timestamp + 64401L, prospector.readyAt)

        // Alchemist has no helper_cooldown in export_full_anon.json -> ready immediately without disturbing others.
        val alchemist = statuses[3] as AllHelperStatus.Ready
        assertEquals(1, alchemist.level)
        assertNull(alchemist.cooldownAtT0)
        assertFalse(alchemist.hasExplicitCooldown)
    }

    @Test
    fun widgetModelMarksHelperRecurrentAndIncludesAllHelpers() {
        val rawJson = checkNotNull(javaClass.getResourceAsStream("/fixtures/export_full_anon.json")).bufferedReader().readText()
        val state = SyncLogic.apply(AppState(), rawJson).state
        val export = state.export!!
        val model = WidgetModelBuilder.build(state, AppSettings(), NameMap(emptyMap()), UpgradeTimes(emptyMap()), export.timestamp)

        assertTrue(model.labRow.helperRecurrent)
        assertEquals(4, model.allHelperStatuses.size)
        assertNotNull(AllHelpers.compactUtilitySummary(model.allHelperStatuses, export.timestamp))
        val (summaryText, hasReady) = AllHelpers.compactUtilitySummary(model.allHelperStatuses, export.timestamp)!!
        assertTrue(summaryText.contains("Pr"))
        assertTrue(summaryText.contains("Al ready"))
        assertTrue(hasReady)
    }

    @Test
    fun utilityHelperCooldownCompletionGeneratesNoticeWhenEnabled() {
        val rawJson = checkNotNull(javaClass.getResourceAsStream("/fixtures/export_full_anon.json")).bufferedReader().readText()
        val state = SyncLogic.apply(AppState(), rawJson).state
        val export = state.export!!

        // At cooldown expiration (+64401s), Prospector becomes ready and notifies when includeAllHelpers = true.
        val atReady = export.timestamp + 64401L
        val withoutAll = FinishNotices.check(state, AppSettings(), NameMap(emptyMap()), atReady, includeAllHelpers = false)
        assertTrue(withoutAll.notices.none { it.jobKey.contains("PROSPECTOR") })

        val withAll = FinishNotices.check(state, AppSettings(), NameMap(emptyMap()), atReady, includeAllHelpers = true)
        val prospectorNotice = withAll.notices.firstOrNull { it.jobKey.contains("PROSPECTOR") }
        assertNotNull(prospectorNotice)
        assertEquals("Prospector is ready", prospectorNotice!!.title)

        // Alchemist had null cooldown (already ready at T0), so it should NOT spam a notification on sync.
        assertTrue(withAll.notices.none { it.jobKey.contains("ALCHEMIST") })
    }
}
