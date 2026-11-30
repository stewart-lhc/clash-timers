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
    fun widgetConfigsRoundTripAndCleanupOnDelete() {
        val initial = WidgetConfigs()
            .withConfig(WidgetConfig(widgetId = 10, accountTag = "#AAA", themeStyle = WidgetThemeStyle.DARK_SLATE, listMode = WidgetListMode.SCROLLABLE))
            .withConfig(WidgetConfig(widgetId = 20, accountTag = "#BBB", themeStyle = WidgetThemeStyle.COMPACT_TOP3, listMode = WidgetListMode.FIXED))

        val decoded = WidgetConfigs.decode(initial.encode())
        assertEquals(initial, decoded)
        assertEquals("#AAA", decoded.configFor(10).accountTag)
        assertEquals(WidgetThemeStyle.DARK_SLATE, decoded.configFor(10).themeStyle)
        assertEquals(WidgetListMode.SCROLLABLE, decoded.configFor(10).listMode)

        // Unconfigured widget falls back to Auto + Classic Wood + Fixed.
        val def = decoded.configFor(999)
        assertNull(def.accountTag)
        assertEquals(WidgetThemeStyle.CLASSIC_WOOD, def.themeStyle)
        assertEquals(WidgetListMode.FIXED, def.listMode)

        // Deleted widget IDs are removed cleanly.
        val afterDelete = decoded.removeWidgets(listOf(10))
        assertFalse(10 in afterDelete.byWidgetId)
        assertTrue(20 in afterDelete.byWidgetId)
    }

    @Test
    fun accountsSupportPerTagDisplayNames() {
        val a0 = Accounts()
            .withDisplayName("#AAA", "Main TH17")
            .withDisplayName("#BBB", "Mini TH13")
        assertEquals("Main TH17", a0.displayNameFor("#AAA", "Chief"))
        assertEquals("Mini TH13", a0.displayNameFor("#BBB", "Chief"))
        assertEquals("Chief", a0.displayNameFor("#CCC", "Chief"))
        val cleared = a0.withDisplayName("#BBB", "   ")
        assertEquals("Chief", cleared.displayNameFor("#BBB", "Chief"))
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
