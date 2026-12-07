package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GameCalendarTest {

    @Test
    fun `GameCalendar detects active CWL, Clan Games, Raid Weekend, and Trader reset`() {
        // 2026-12-05T10:00:00Z -> Saturday, Dec 5: CWL active (Dec 1..11), Raid active (Fri Dec 4 07:00 .. Mon Dec 7 07:00), Clan Games inactive
        val satDec5 = Instant.parse("2026-12-05T10:00:00Z").epochSecond
        val cwl = GameCalendar.cwl(satDec5)
        assertTrue(cwl.isActiveNow)

        val cg = GameCalendar.clanGames(satDec5)
        assertFalse(cg.isActiveNow)

        val raid = GameCalendar.raidWeekend(satDec5)
        assertTrue(raid.isActiveNow)

        val trader = GameCalendar.traderReset(satDec5)
        assertTrue(trader.secondsLeft in 1L..(4 * 86400L))

        // 2026-12-23T12:00:00Z -> Clan Games active
        val dec23 = Instant.parse("2026-12-23T12:00:00Z").epochSecond
        assertTrue(GameCalendar.clanGames(dec23).isActiveNow)

        // Calibrated Gold Pass overrides fallback
        val customEnd = satDec5 + 100_000L
        val gp = GameCalendar.goldPass(satDec5, customEnd)
        assertTrue(gp.isCalibratedFromApi)
        assertEquals(100_000L, gp.secondsLeft)
    }
}
