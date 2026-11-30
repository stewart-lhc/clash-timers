package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeCalibrationTest {

    @Test
    fun clampsAndAdjustsOffsetWithinBounds() {
        assertEquals(1800L, TimeCalibration.clamp(9999L))
        assertEquals(-1800L, TimeCalibration.clamp(-9999L))
        assertEquals(300L, TimeCalibration.adjust(0L, 300L))
        assertEquals(1800L, TimeCalibration.adjust(1700L, 300L))
        assertEquals("0m (exact)", TimeCalibration.formatOffset(0L, isChinese = false))
        assertEquals("+5m", TimeCalibration.formatOffset(300L, isChinese = false))
        assertEquals("-1分钟", TimeCalibration.formatOffset(-60L, isChinese = true))
    }

    @Test
    fun offsetShiftsEffectiveFinishAndCountdownInWidgetModel() {
        val t0 = 1_700_000_000L
        val json = """
            {
              "tag": "#CAL1",
              "timestamp": $t0,
              "buildings": [
                {"data": 1000001, "lvl": 16},
                {"data": 1000015, "lvl": 1, "cnt": 5},
                {"data": 1000002, "lvl": 10, "timer": 3600}
              ]
            }
        """.trimIndent()
        val base = SyncLogic.apply(AppState(), json).state
        val mBase = WidgetModelBuilder.build(base, AppSettings(), NameMap(emptyMap()), UpgradeTimes.EMPTY, t0)
        assertEquals(3600L, mBase.builderRows.first().remaining)

        // With +5m (300s) clock calibration, effectiveNow = t0 + 300 -> remaining drops by 300s,
        // and nextChangeAt in real wall-clock time shifts earlier by 300s!
        val calibrated = base.copy(timeOffsetSec = 300L)
        val mCal = WidgetModelBuilder.build(calibrated, AppSettings(), NameMap(emptyMap()), UpgradeTimes.EMPTY, t0)
        assertEquals(3300L, mCal.builderRows.first().remaining)
        assertEquals(300L, mCal.timeOffsetSec)

        // Real wall-clock finish alarm shifts 300s earlier when calibrated forward by +300s.
        val alarmBase = FinishNotices.alarmAt(base, AppSettings(), t0)!!
        val alarmCal = FinishNotices.alarmAt(calibrated, AppSettings(), t0)!!
        assertEquals(300L, alarmBase - alarmCal)
    }
}
