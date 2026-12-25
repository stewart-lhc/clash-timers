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

    @Test
    fun `GameCalendar rankedTournament handles Monday settlement and Tuesday battle week boundaries`() {
        // Monday 2026-12-07T04:00:00Z -> still active in battle week, 1h left
        val mon0400 = Instant.parse("2026-12-07T04:00:00Z").epochSecond
        val rMon04 = GameCalendar.rankedTournament(mon0400)
        assertEquals(CalendarEventKind.RANKED_TOURNAMENT, rMon04.kind)
        assertTrue(rMon04.isActiveNow)
        assertEquals(3600L, rMon04.secondsLeft)

        // Monday 2026-12-07T05:00:00Z -> settling window, 24h until Tuesday 05:00 UTC
        val mon0500 = Instant.parse("2026-12-07T05:00:00Z").epochSecond
        val rMon05 = GameCalendar.rankedTournament(mon0500)
        assertFalse(rMon05.isActiveNow)
        assertEquals(86400L, rMon05.secondsLeft)

        // Tuesday 2026-12-08T04:59:00Z -> still settling, 60s left
        val tue0459 = Instant.parse("2026-12-08T04:59:00Z").epochSecond
        val rTue0459 = GameCalendar.rankedTournament(tue0459)
        assertFalse(rTue0459.isActiveNow)
        assertEquals(60L, rTue0459.secondsLeft)

        // Tuesday 2026-12-08T05:00:00Z -> battle week starts, 6 days until next Monday 05:00 UTC
        val tue0500 = Instant.parse("2026-12-08T05:00:00Z").epochSecond
        val rTue05 = GameCalendar.rankedTournament(tue0500)
        assertTrue(rTue05.isActiveNow)
        assertEquals(6L * 86400L, rTue05.secondsLeft)
    }
}
