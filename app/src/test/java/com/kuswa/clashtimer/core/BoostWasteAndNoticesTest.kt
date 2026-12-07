package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoostWasteAndNoticesTest {

    private fun sampleState(petRemainingSec: Long, labRemainingSec: Long = 100_000L): AppState {
        val t0 = 1_700_000_000L
        val exportJson = """
            {
              "tag": "#WASTE1",
              "timestamp": $t0,
              "buildings": [{"data": 1000001, "lvl": 16}, {"data": 1000015, "lvl": 1, "cnt": 5}],
              "units": [{"data": 4000000, "lvl": 5, "timer": $labRemainingSec}],
              "pets": [{"data": 73000000, "lvl": 4, "timer": $petRemainingSec}]
            }
        """.trimIndent()
        return SyncLogic.apply(AppState(), exportJson).state
    }

    @Test
    fun calculatesExact24xPetPotionWasteAndLostSavedTime() {
        val t0 = 1_700_000_000L
        // 24x Pet Potion runs for 3600s; 43 minutes (2580s) of real time saves 2580 * 24 = 61,920s.
        // Remaining 17 minutes (1020s) of potion goes to waste = 1020 * 23 = 23,460s (~6.5h saved time).
        val petRemaining = 2580L * 24L
        val s0 = sampleState(petRemainingSec = petRemaining)
        val s1 = WidgetActions.addBoost(s0, BoostType.PET_POTION, now = t0, settings = BoostSettings())

        val model = WidgetModelBuilder.build(s1, AppSettings(), NameMap(emptyMap()), UpgradeTimes(emptyMap()), t0)
        val waste = model.petRow.wasteWarning
        assertNotNull(waste)
        assertEquals(1020L, waste!!.wastedWallSec)
        assertEquals(1020L * 23L, waste.wastedSavedSec)
        assertEquals("!17m", waste.badgeText)
        assertTrue(BoostType.PET_POTION in waste.wastedBoostTypes)
    }

    @Test
    fun integratesOverlappingResearchPotionAndStudySoupWaste() {
        val t0 = 1_700_000_000L
        // Lab needs 1800s * (1 + 23 + 3) = 48,600s when both Research Potion (24x) and Study Soup (4x) run for 1h.
        // Pet also finishes before Study Soup ends (1000s * 4 = 4000s -> 1000s), so both boosts go idle at t0 + 1800 -> rate 26.
        val s0 = sampleState(petRemainingSec = 4000L, labRemainingSec = 1800L * 27L)
        val s1 = WidgetActions.addBoost(s0, BoostType.RESEARCH_POTION, now = t0, settings = BoostSettings())
        val s2 = WidgetActions.addBoost(s1, BoostType.STUDY_SOUP, now = t0, settings = BoostSettings())

        val model = WidgetModelBuilder.build(s2, AppSettings(), NameMap(emptyMap()), UpgradeTimes(emptyMap()), t0)
        val labWaste = model.labRow.wasteWarning
        assertNotNull(labWaste)
        assertEquals(1800L, labWaste!!.wastedWallSec)
        assertEquals(1800L * 26L, labWaste.wastedSavedSec)
        assertEquals(setOf(BoostType.RESEARCH_POTION, BoostType.STUDY_SOUP), labWaste.wastedBoostTypes)
    }

    @Test
    fun noWasteWhenJobOutlastsBoostWindow() {
        val t0 = 1_700_000_000L
        val s0 = sampleState(petRemainingSec = 300_000L)
        val s1 = WidgetActions.addBoost(s0, BoostType.PET_POTION, now = t0, settings = BoostSettings())
        val model = WidgetModelBuilder.build(s1, AppSettings(), NameMap(emptyMap()), UpgradeTimes(emptyMap()), t0)
        assertNull(model.petRow.wasteWarning)
    }

    @Test
    fun emitsBoostWasteWarningAndPerCategoryAdvanceRemindersAndDeduplicates() {
        val t0 = 1_700_000_000L
        // Pet finishes at t0 + 2580 while 3600s potion runs; Lab finishes at t0 + 100_000.
        val s0 = sampleState(petRemainingSec = 2580L * 24L, labRemainingSec = 100_000L)
        val s1 = WidgetActions.addBoost(s0, BoostType.PET_POTION, now = t0, settings = BoostSettings())
        val settings = AppSettings(
            notifications = NotificationPrefs(
                advanceReminderMin = 0,
                advanceReminderByCategory = mapOf(JobCategory.PET to 15),
                boostWasteWarningEnabled = true,
                boostWasteLeadMin = 20,
            ),
        )

        // At t0 + 1680 (15m = 900s before t0 + 2580), BOTH advance reminder (15m) and boost waste alert (20m) are active!
        val checkAt = t0 + 1680L
        val first = FinishNotices.check(s1, settings, NameMap(emptyMap()), checkAt)
        val wasteNotice = first.notices.firstOrNull { it.channel == NoticeChannel.BOOST_WARNING }
        val advNotice = first.notices.firstOrNull { it.jobKey.startsWith("advance:") }
        assertNotNull(wasteNotice)
        assertNotNull(advNotice)
        assertTrue(first.notices.none { it.jobKey.contains("LAB") })

        // Re-checking with recorded `notified` never double-notifies.
        val sNotified = s1.copy(notified = first.notified)
        val second = FinishNotices.check(sNotified, settings, NameMap(emptyMap()), checkAt + 60L)
        assertTrue(second.notices.isEmpty())
    }

    @Test
    fun supportsOneMinuteAdvanceReminderAndOneMinuteWasteLead() {
        assertTrue(1 in NotificationPrefs.ADVANCE_LEAD_OPTIONS)
        assertTrue(1 in NotificationPrefs.BOOST_WASTE_LEAD_OPTIONS)

        val t0 = 1_700_000_000L
        // Pet finishes at t0 + 2580s under 24x Pet Potion (3600s).
        val s0 = sampleState(petRemainingSec = 2580L * 24L, labRemainingSec = 100_000L)
        val s1 = WidgetActions.addBoost(s0, BoostType.PET_POTION, now = t0, settings = BoostSettings())
        val settings = AppSettings(
            notifications = NotificationPrefs(
                advanceReminderMin = 1,
                boostWasteWarningEnabled = true,
                boostWasteLeadMin = 1,
            ),
        )

        // 70s before finish (t0 + 2510): neither 1m advance reminder nor 1m waste alert should fire yet.
        val before = FinishNotices.check(s1, settings, NameMap(emptyMap()), t0 + 2510L)
        assertTrue(before.notices.isEmpty())

        // 58s before finish (t0 + 2522): both 1m advance reminder and 1m waste alert fire!
        val at1Min = FinishNotices.check(s1, settings, NameMap(emptyMap()), t0 + 2522L)
        assertTrue(at1Min.notices.any { it.jobKey.startsWith("advance:") && it.channel == NoticeChannel.UPGRADE_DONE })
        assertTrue(at1Min.notices.any { it.jobKey.startsWith("waste:") && it.channel == NoticeChannel.BOOST_WARNING })
    }
}
