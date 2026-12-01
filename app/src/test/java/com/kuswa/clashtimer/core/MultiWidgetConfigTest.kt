package com.kuswa.clashtimer.core

import com.kuswa.clashtimer.widget.TapCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiWidgetConfigTest {

    @Test
    fun widgetConfigsRoundTripMultiAccountAndPrune() {
        val initial = WidgetConfigs()
            .withConfig(
                WidgetConfig(
                    widgetId = 10,
                    accountTags = listOf("#AAA", "#BBB"),
                    themeStyle = WidgetThemeStyle.DARK_SLATE,
                    listMode = WidgetListMode.SCROLLABLE,
                ),
            )
            .withConfig(WidgetConfig(widgetId = 20, accountTag = "#BBB", themeStyle = WidgetThemeStyle.COMPACT_TOP3))

        val decoded = WidgetConfigs.decode(initial.encode())
        assertEquals(initial, decoded)
        assertEquals(listOf("#AAA", "#BBB"), decoded.configFor(10).accountTags)
        assertEquals(WidgetThemeStyle.DARK_SLATE, decoded.configFor(10).themeStyle)
        assertEquals(WidgetListMode.SCROLLABLE, decoded.configFor(10).listMode)

        // Unconfigured widget falls back to All-accounts (Auto) + Classic Wood + Scrollable.
        val def = decoded.configFor(999)
        assertNull(def.accountTag)
        assertTrue(def.accountTags.isEmpty())
        assertTrue(def.isAllAccounts)
        assertEquals(WidgetThemeStyle.CLASSIC_WOOD, def.themeStyle)
        assertEquals(WidgetListMode.SCROLLABLE, def.listMode)

        // Default global AppSettings uses unified dual-village MIXED.
        assertEquals(VillageScope.MIXED, AppSettings().villageScope)

        // Pruning a removed account updates both multi-select, legacy binding, and active tag.
        val pinned = decoded.withConfig(WidgetConfig(widgetId = 10, accountTags = listOf("#AAA", "#BBB"), activeAccountTag = "#BBB"))
        val pruned = pinned.pruneAccount("#BBB")
        assertEquals(listOf("#AAA"), pruned.configFor(10).accountTags)
        assertNull(pruned.configFor(10).activeAccountTag)
        assertNull(pruned.configFor(20).accountTag)

        // Deleted widget IDs are removed cleanly.
        val afterDelete = decoded.removeWidgets(listOf(10))
        assertFalse(10 in afterDelete.byWidgetId)
        assertTrue(20 in afterDelete.byWidgetId)
    }

    @Test
    fun resolvedTagsPreservesInsertionOrderSupportsSubsetsAndLegacySingleTag() {
        val t0 = 1_700_000_000L
        fun stateFor(tag: String) = AppState(
            exportJson = """{"tag":"$tag","timestamp":$t0,"buildings":[{"data":1000001,"lvl":16}]}""",
        )
        val accounts = Accounts(
            byTag = linkedMapOf("#A1" to stateFor("#A1"), "#B2" to stateFor("#B2"), "#C3" to stateFor("#C3")),
            current = "#C3",
        )
        assertEquals(listOf("#A1", "#B2", "#C3"), accounts.orderedTags)

        // Default config shows all saved accounts in stable order.
        assertEquals(listOf("#A1", "#B2", "#C3"), WidgetConfig(1).resolvedTags(accounts))
        assertEquals("#C3", WidgetConfig(1).resolvedActiveTag(accounts))
        // Explicit widget activeAccountTag overrides global accounts.current cleanly.
        assertEquals("#B2", WidgetConfig(1, activeAccountTag = "#B2").resolvedActiveTag(accounts))
        // Fallback when pinned activeAccountTag is outside allowed subset.
        assertEquals("#C3", WidgetConfig(2, accountTags = listOf("#C3", "#A1"), activeAccountTag = "#B2").resolvedActiveTag(accounts))
        // Explicit subset.
        assertEquals(listOf("#C3", "#A1"), WidgetConfig(2, accountTags = listOf("#C3", "#A1", "#MISSING")).resolvedTags(accounts))
        // Legacy single accountTag.
        assertEquals(listOf("#B2"), WidgetConfig(3, accountTag = "#B2").resolvedTags(accounts))
        // Removing an account advances current cleanly.
        val removed = accounts.remove("#C3")
        assertEquals(listOf("#A1", "#B2"), removed.orderedTags)
        assertEquals("#A1", removed.current)
    }

    @Test
    fun accountsSupportPerTagDisplayNamesLabelsAndIsolatedSyncUpdates() {
        val a0 = Accounts()
            .withDisplayName("#AAA", "Main TH17")
            .withDisplayName("#BBB", "Mini TH13")
        assertEquals("Main TH17", a0.displayNameFor("#AAA", "Chief"))
        assertEquals("Mini TH13", a0.displayNameFor("#BBB", "Chief"))
        assertEquals("Chief", a0.displayNameFor("#CCC", "Chief"))
        val cleared = a0.withDisplayName("#BBB", "   ")
        assertEquals("Chief", cleared.displayNameFor("#BBB", "Chief"))

        // Multi-account auto-add + isolated overwrite per normalized tag.
        val jA1 = """{"tag":" #aaa ","timestamp":1000,"buildings":[{"data":1000001,"lvl":16},{"data":1000002,"lvl":10,"timer":5000}]}"""
        val jB1 = """{"tag":"#bbb","timestamp":2000,"buildings":[{"data":1000001,"lvl":13},{"data":1000003,"lvl":8,"timer":8000}]}"""
        val jA2 = """{"tag":"#AAA","timestamp":3000,"buildings":[{"data":1000001,"lvl":16},{"data":1000002,"lvl":11,"timer":9000}]}"""

        val (afterA1, oA1) = AccountSync.apply(Accounts(), jA1)
        assertTrue(oA1 is SyncLogic.Outcome.Synced)
        assertEquals(listOf("#AAA"), afterA1.orderedTags)
        assertEquals("Main", afterA1.displayLabel("#AAA", "Main"))

        val (afterB1, oB1) = AccountSync.apply(afterA1, jB1)
        assertTrue(oB1 is SyncLogic.Outcome.Synced)
        assertEquals(listOf("#AAA", "#BBB"), afterB1.orderedTags)
        // With 2 accounts, unnamed accounts fall back to their tag rather than generic playerName.
        assertEquals("#AAA", afterB1.displayLabel("#AAA", "Main"))
        assertEquals("#BBB", afterB1.displayLabel("#BBB", "Main"))

        val withName = afterB1.withDisplayName("#AAA", "大号")
        val (afterA2, oA2) = AccountSync.apply(withName, jA2)
        assertTrue(oA2 is SyncLogic.Outcome.Synced)
        assertEquals("大号", afterA2.displayLabel("#AAA", "Main"))
        assertEquals(3000L, afterA2.byTag.getValue("#AAA").export?.timestamp)
        assertEquals(2000L, afterA2.byTag.getValue("#BBB").export?.timestamp)
    }

    @Test
    fun idleBuildersAndTop3SummaryComputedOnWidgetModel() {
        val t0 = 1_700_000_000L
        val json = """
            {
              "tag": "#MULTI1",
              "timestamp": $t0,
              "buildings": [
                {"data": 1000001, "lvl": 16},
                {"data": 1000015, "lvl": 1, "cnt": 5},
                {"data": 1000002, "lvl": 10, "timer": 40000},
                {"data": 1000003, "lvl": 10, "timer": 10000}
              ],
              "units": [{"data": 4000000, "lvl": 5, "timer": 20000}],
              "pets": [{"data": 73000000, "lvl": 4, "timer": 5000}]
            }
        """.trimIndent()
        val state = SyncLogic.apply(AppState(), json).state
        val model = WidgetModelBuilder.build(state, AppSettings(), NameMap(emptyMap()), UpgradeTimes.EMPTY, t0)

        assertFalse(model.hasBuilderBase)
        // 5 builders total, 2 busy -> 3 idle
        assertEquals(3, model.idleBuildersCount)
        // Top 3 soonest running jobs: Pet (5000), Tower2 (10000), Barbarian (20000)
        assertEquals(3, model.top3Rows.size)
        assertEquals(t0 + 5000L, model.top3Rows[0].finishAt)
        assertEquals(t0 + 10000L, model.top3Rows[1].finishAt)
        assertEquals(t0 + 20000L, model.top3Rows[2].finishAt)
    }

    @Test
    fun tapCodesSeparateIntentRequestsAcrossWidgetIds() {
        val c0 = TapCodes.requestCode("add", "BUILDER_POTION", 0)
        val c1 = TapCodes.requestCode("add", "BUILDER_POTION", 101)
        val c2 = TapCodes.requestCode("add", "BUILDER_POTION", 202)
        assertEquals(TapCodes.requestCode("add", "BUILDER_POTION"), c0)
        assertNotEquals(c0, c1)
        assertNotEquals(c1, c2)
        assertTrue(c1 >= 1_000 && c2 >= 1_000)
    }
}
