package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncShareAndDedupeTest {

    private val text1 = SampleExports.text("export_1.json")
    private val text2 = SampleExports.text("export_2.json")

    @Test fun precheckRejectsNonVillagePayloadsQuickly() {
        assertFalse(SyncPrecheck.looksLikeVillageExport(null))
        assertFalse(SyncPrecheck.looksLikeVillageExport(""))
        assertFalse(SyncPrecheck.looksLikeVillageExport("https://example.com"))
        assertFalse(SyncPrecheck.looksLikeVillageExport("[1,2,3]"))
        assertFalse(SyncPrecheck.looksLikeVillageExport("""{"foo":"bar"}"""))
        assertFalse(SyncPrecheck.looksLikeVillageExport("""{"tag":"#A"}"""))
        assertTrue(SyncPrecheck.looksLikeVillageExport(text1))
        assertTrue(SyncPrecheck.looksLikeVillageExport("  $text2  "))
    }

    @Test fun identicalTimestampReturnsUpToDateAndPreservesManualBoostsAndLinks() {
        val initial = (SyncLogic.apply(AppState(), text1) as SyncLogic.Outcome.Synced).state
        val t0 = SampleExports.export1.timestamp
        val withManual = WidgetActions.addBoost(initial, BoostType.BUILDER_POTION, t0 + 100, BoostSettings())
            .let { WidgetActions.toggleHelper(it, SampleExports.export1.builderJobs.first().key) }
            .copy(notified = setOf("some-key"), syncFailed = true)

        val dup = SyncLogic.apply(withManual, text1)
        assertTrue(dup is SyncLogic.Outcome.UpToDate)
        assertEquals(withManual.boosts, dup.state.boosts)
        assertEquals(withManual.links, dup.state.links)
        assertEquals(withManual.notified, dup.state.notified)
        assertFalse(dup.state.syncFailed)
        assertTrue(dup.describe(SampleExports.names).contains("up to date", ignoreCase = true))
        assertTrue(dup.describeToast().contains("up to date", ignoreCase = true))
    }

    @Test fun accountSyncSilentModeDoesNotClobberStateOnInvalidOrDuplicateClipboard() {
        val text5 = SampleExports.text("export_5.json")
        val textAlt = SampleExports.text("alt_export_1.json")
        val (a, _) = AccountSync.apply(Accounts(), text5)
        val (ab, _) = AccountSync.apply(a, textAlt)
        assertEquals("#TEST006", ab.current)

        // Silent invalid clipboard leaves current state & syncFailed untouched.
        val (afterInvalid, invalidOutcome) = AccountSync.apply(ab, "random text", silent = true)
        assertTrue(invalidOutcome is SyncLogic.Outcome.Failed)
        assertFalse(afterInvalid.currentState.syncFailed)
        assertEquals(ab, afterInvalid)

        // Silent duplicate of non-current export keeps current account pointer untouched.
        val (afterDup, dupOutcome) = AccountSync.apply(ab, text5, silent = true)
        assertTrue(dupOutcome is SyncLogic.Outcome.UpToDate)
        assertEquals("#TEST006", afterDup.current)

        // Non-silent duplicate switches back to that account cleanly.
        val (afterManualDup, _) = AccountSync.apply(ab, text5, silent = false)
        assertEquals("#TEST005", afterManualDup.current)
    }

    @Test fun toastSummaryIncludesBusyBuildersAndNextFinish() {
        val outcome = SyncLogic.apply(AppState(), text2)
        assertTrue(outcome is SyncLogic.Outcome.Synced)
        val toast = outcome.describeToast(AppSettings(), SampleExports.export2.timestamp)
        assertTrue("got: $toast", toast.contains("TH18"))
        assertTrue("got: $toast", toast.contains("6/6"))
        assertTrue("got: $toast", toast.contains("next done"))
    }
}
