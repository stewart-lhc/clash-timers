package com.kuswa.clashtimer.core

import com.kuswa.clashtimer.widget.TapCodes
import com.kuswa.clashtimer.widget.WidgetListEntries
import com.kuswa.clashtimer.widget.WidgetListEntry
import com.kuswa.clashtimer.widget.WidgetRenderer
import com.kuswa.clashtimer.widget.WidgetRowLayoutKind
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
        // With 2 unnamed accounts, displayLabel falls back to friendly numbered village names (never raw #TAG).
        assertEquals("Village 1", afterB1.displayLabel("#AAA", "Main"))
        assertEquals("Village 2", afterB1.displayLabel("#BBB", "Main"))
        assertEquals("村庄 1", afterB1.displayLabel("#AAA", "首领", ChineseCoreStrings))
        assertEquals("村庄 2", afterB1.displayLabel("#BBB", "首领", ChineseCoreStrings))
        assertFalse(afterB1.hasExplicitName("#AAA"))

        // promoteSinglePlayerName preserves the global playerName onto the sole account before adding a 2nd.
        val promoted = afterA1.promoteSinglePlayerName("Kuswa")
        assertEquals("Kuswa", promoted.displayNames["#AAA"])
        assertTrue(promoted.hasExplicitName("#AAA"))

        val withName = afterB1.withDisplayName("#AAA", "大号")
        val (afterA2, oA2) = AccountSync.apply(withName, jA2)
        assertTrue(oA2 is SyncLogic.Outcome.Synced)
        assertEquals("大号", afterA2.displayLabel("#AAA", "Main"))
        assertEquals(3000L, afterA2.byTag.getValue("#AAA").export?.timestamp)
        assertEquals(2000L, afterA2.byTag.getValue("#BBB").export?.timestamp)
    }

    @Test
    fun widgetBottomTabWindowHandlesDirectAndPagedAccounts() {
        val cfg = WidgetConfig(widgetId = 50)
        // <= 4 accounts fit directly with no paging arrows.
        val four = listOf("#A1", "#B2", "#C3", "#D4")
        val w4 = cfg.visibleTabWindow(four)
        assertFalse(w4.needsPaging)
        assertEquals(four, w4.tags)

        // > 4 accounts show 3 wrapping tabs + paging arrows.
        val six = listOf("#A1", "#B2", "#C3", "#D4", "#E5", "#F6")
        val w6 = cfg.visibleTabWindow(six)
        assertTrue(w6.needsPaging)
        assertEquals(listOf("#A1", "#B2", "#C3"), w6.tags)

        val shiftedRight = cfg.shiftTabWindow(six, 1)
        assertEquals(listOf("#B2", "#C3", "#D4"), shiftedRight.visibleTabWindow(six).tags)

        val shiftedLeftWrap = cfg.shiftTabWindow(six, -1)
        assertEquals(listOf("#F6", "#A1", "#B2"), shiftedLeftWrap.visibleTabWindow(six).tags)

        // Selecting an off-window account jumps the window to keep it visible.
        val jumped = cfg.withActiveAccount("#E5", six)
        assertEquals("#E5", jumped.activeAccountTag)
        assertEquals(listOf("#E5", "#F6", "#A1"), jumped.visibleTabWindow(six).tags)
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

    @Test
    fun widgetListEntriesBuildAndStableIdsDisjointAcrossAccounts() {
        val t0 = 1_700_000_000L
        val json = """
            {
              "tag": "#LIST1",
              "timestamp": $t0,
              "buildings": [
                {"data": 1000001, "lvl": 16},
                {"data": 1000015, "lvl": 1, "cnt": 5},
                {"data": 1000002, "lvl": 10, "timer": 40000},
                {"data": 1000003, "lvl": 10, "timer": 10000}
              ],
              "buildings2": [
                {"data": 1000034, "lvl": 9},
                {"data": 1000039, "lvl": 8, "timer": 25000}
              ],
              "units": [{"data": 4000000, "lvl": 5, "timer": 20000}],
              "units2": [{"data": 4000031, "lvl": 12, "timer": 15000}],
              "pets": [{"data": 73000000, "lvl": 4, "timer": 5000}]
            }
        """.trimIndent()
        val state = SyncLogic.apply(AppState(), json).state
        val settings = AppSettings(villageScope = VillageScope.MIXED, liveCountdown = true)
        val model = WidgetModelBuilder.build(state, settings, NameMap(emptyMap()), UpgradeTimes.EMPTY, t0, strings = EnglishCoreStrings)

        // Empty model produces no entries
        val emptyModel = WidgetModelBuilder.build(AppState(), settings, NameMap(emptyMap()), UpgradeTimes.EMPTY, t0, strings = EnglishCoreStrings)
        assertTrue(WidgetListEntries.build(emptyModel, WidgetConfig(56), "#EMPTY", AppState(), t0, EnglishCoreStrings).isEmpty())

        // Dual-village scrollable entries
        val fullEntries = WidgetListEntries.build(model, WidgetConfig(56), "#AAA", state, t0, EnglishCoreStrings)
        val sectionKeys = fullEntries.filterIsInstance<WidgetListEntry.Section>().map { it.idKey }
        assertTrue(sectionKeys.contains("sec:builders"))
        assertTrue(sectionKeys.contains("sec:lab"))
        assertTrue(sectionKeys.contains("sec:pets"))
        assertTrue(sectionKeys.contains("sec:bb_builders"))
        assertTrue(sectionKeys.contains("sec:star_lab"))

        // COMPACT_TOP3 entries
        val compactEntries = WidgetListEntries.build(
            model,
            WidgetConfig(56, themeStyle = WidgetThemeStyle.COMPACT_TOP3),
            "#AAA",
            state,
            t0,
            EnglishCoreStrings,
        )
        assertEquals("sec:top3", compactEntries.filterIsInstance<WidgetListEntry.Section>().first().idKey)

        // Deterministic, valid, and disjoint across accounts
        val idsA1 = fullEntries.mapIndexed { i, e -> WidgetListEntries.stableItemId("#AAA", e, i) }
        val idsA2 = fullEntries.mapIndexed { i, e -> WidgetListEntries.stableItemId("#AAA", e, i) }
        val idsB = fullEntries.mapIndexed { i, e -> WidgetListEntries.stableItemId("#BBB", e, i) }
        assertEquals(idsA1, idsA2)
        assertEquals(idsA1.size, idsA1.toSet().size)
        assertTrue(idsA1.none { it == Long.MIN_VALUE || it == -1L })
        assertTrue(idsB.none { it == Long.MIN_VALUE || it == -1L })
        assertTrue(idsA1.intersect(idsB.toSet()).isEmpty())
    }

    @Test
    fun classifyCompactRowSelectsFastestLeanLayout() {
        fun row(
            kind: RowKind = RowKind.RUNNING,
            button: RowButton = RowButton.LINK,
            goblin: Boolean = false,
            waste: BoostWasteInfo? = null,
        ) = WidgetRow(
            kind = kind,
            name = "Wizard Tower",
            levelText = "15",
            showArrow = true,
            iconIds = listOf(1000012),
            initials = "WT",
            finishAt = 1_700_003_600L,
            remaining = 3600,
            progress = 0.5f,
            button = button,
            goblin = goblin,
            jobKey = "k1",
            fallbackIcon = FallbackIcon.BUILDING,
            strings = EnglishCoreStrings,
            wasteWarning = waste,
        )

        // Normal static running row with LINK or NONE uses FAST_STATIC
        assertEquals(WidgetRowLayoutKind.FAST_STATIC, WidgetRenderer.classifyCompactRow(row(button = RowButton.LINK), hasTickingSegment = false))
        assertEquals(WidgetRowLayoutKind.FAST_STATIC, WidgetRenderer.classifyCompactRow(row(button = RowButton.NONE), hasTickingSegment = false))

        // Completed and Idle rows use DONE (0 ProgressBars)
        assertEquals(WidgetRowLayoutKind.DONE, WidgetRenderer.classifyCompactRow(row(kind = RowKind.COMPLETED, button = RowButton.NONE), hasTickingSegment = false))
        assertEquals(WidgetRowLayoutKind.DONE, WidgetRenderer.classifyCompactRow(row(kind = RowKind.IDLE, button = RowButton.NONE), hasTickingSegment = false))

        // Waste warning uses WARN (single warning ProgressBar)
        val warn = BoostWasteInfo(
            wastedWallSec = 600,
            wastedSavedSec = 5400,
            wastedBoostTypes = setOf(BoostType.BUILDER_POTION),
            boostEndsAt = 1_700_004_200L,
        )
        assertEquals(WidgetRowLayoutKind.WARN, WidgetRenderer.classifyCompactRow(row(waste = warn), hasTickingSegment = false))

        // Helper badge, goblin tag, or live ticking chronometer uses RICH
        assertEquals(WidgetRowLayoutKind.RICH, WidgetRenderer.classifyCompactRow(row(button = RowButton.APPRENTICE), hasTickingSegment = false))
        assertEquals(WidgetRowLayoutKind.RICH, WidgetRenderer.classifyCompactRow(row(button = RowButton.LAB_ASSISTANT), hasTickingSegment = false))
        assertEquals(WidgetRowLayoutKind.RICH, WidgetRenderer.classifyCompactRow(row(goblin = true), hasTickingSegment = false))
        assertEquals(WidgetRowLayoutKind.RICH, WidgetRenderer.classifyCompactRow(row(), hasTickingSegment = true))
    }

    @Test
    fun onAccountSyncedAutoExpandsSingleAccountWidgetAndSwitchesActiveTag() {
        val a0 = Accounts(byTag = mapOf("#AAA" to AppState()), current = "#AAA")
        val a2 = Accounts(byTag = mapOf("#AAA" to AppState(), "#BBB" to AppState()), current = "#BBB")
        val a3 = Accounts(byTag = mapOf("#AAA" to AppState(), "#BBB" to AppState(), "#CCC" to AppState()), current = "#CCC")

        // 1. All-accounts widget with sticky activeAccountTag="#AAA" switches to "#BBB" when #BBB is imported
        val c1 = WidgetConfigs(mapOf(10 to WidgetConfig(10, activeAccountTag = "#AAA")))
            .onAccountSynced("#BBB", beforeAccounts = a0, afterAccounts = a2, isNewAccount = true)
        assertEquals(listOf("#AAA", "#BBB"), c1.configFor(10).resolvedTags(a2))
        assertEquals("#BBB", c1.configFor(10).resolvedActiveTag(a2))

        // 2. Single-account pinned/legacy widget when only #AAA existed auto-expands to include #BBB and switches
        val c2 = WidgetConfigs(mapOf(20 to WidgetConfig(20, accountTags = listOf("#AAA"), activeAccountTag = "#AAA")))
            .onAccountSynced("#BBB", beforeAccounts = a0, afterAccounts = a2, isNewAccount = true)
        assertTrue(c2.configFor(20).isAllAccounts)
        assertEquals(listOf("#AAA", "#BBB"), c2.configFor(20).resolvedTags(a2))
        assertEquals("#BBB", c2.configFor(20).resolvedActiveTag(a2))

        val c2Legacy = WidgetConfigs(mapOf(21 to WidgetConfig(21, accountTag = "#AAA")))
            .onAccountSynced("#BBB", beforeAccounts = a0, afterAccounts = a2, isNewAccount = true)
        assertTrue(c2Legacy.configFor(21).isAllAccounts)
        assertEquals("#BBB", c2Legacy.configFor(21).resolvedActiveTag(a2))

        // 3. Explicit subset widgets (Widget 1=["#AAA"], Widget 2=["#BBB"] out of {#AAA, #BBB}) stay pinned when #CCC is imported
        val c3 = WidgetConfigs(
            mapOf(
                31 to WidgetConfig(31, accountTags = listOf("#AAA"), activeAccountTag = "#AAA"),
                32 to WidgetConfig(32, accountTags = listOf("#BBB"), activeAccountTag = "#BBB"),
            ),
        ).onAccountSynced("#CCC", beforeAccounts = a2, afterAccounts = a3, isNewAccount = true)
        assertEquals(listOf("#AAA"), c3.configFor(31).resolvedTags(a3))
        assertEquals("#AAA", c3.configFor(31).resolvedActiveTag(a3))
        assertEquals(listOf("#BBB"), c3.configFor(32).resolvedTags(a3))
        assertEquals("#BBB", c3.configFor(32).resolvedActiveTag(a3))

        // 4. Re-syncing existing #AAA on an all-accounts widget currently on #BBB switches activeAccountTag to "#AAA"
        val c4 = c1.onAccountSynced("#AAA", beforeAccounts = a2, afterAccounts = a2, isNewAccount = false)
        assertEquals("#AAA", c4.configFor(10).resolvedActiveTag(a2))

        // 5. followAppAccount updates all-accounts widgets without touching explicitly pinned widgets
        val c5 = WidgetConfigs(
            mapOf(
                41 to WidgetConfig(41, activeAccountTag = "#AAA"),
                42 to WidgetConfig(42, accountTags = listOf("#AAA"), activeAccountTag = "#AAA"),
            ),
        ).followAppAccount("#BBB", a2)
        assertEquals("#BBB", c5.configFor(41).resolvedActiveTag(a2))
        assertEquals("#AAA", c5.configFor(42).resolvedActiveTag(a2))
    }
}
