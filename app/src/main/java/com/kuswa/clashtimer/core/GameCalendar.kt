package com.kuswa.clashtimer.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class CalendarEventKind {
    GOLD_PASS,
    CWL,
    RANKED_TOURNAMENT,
    CLAN_GAMES,
    RAID_WEEKEND,
    TRADER_RESET,
}

data class CalendarEventStatus(
    val kind: CalendarEventKind,
    val isActiveNow: Boolean,
    val targetEpochSec: Long,
    val secondsLeft: Long,
    val isCalibratedFromApi: Boolean = false,
)

/**
 * Deterministic UTC schedule calculator for recurring Clash of Clans events
 * (Gold Pass, CWL, Clan Games, Raid Weekend, and Trader Weekly Reset).
 * Works 100% offline for Global + CN servers, and calibrates Gold Pass / Raid from official API when available.
 */
object GameCalendar {

    fun evaluateAll(
        nowEpochSec: Long,
        goldPassEndTime: Long? = null,
        raid: OnlineRaidSnapshot? = null,
    ): List<CalendarEventStatus> = listOf(
        goldPass(nowEpochSec, goldPassEndTime),
        cwl(nowEpochSec),
        rankedTournament(nowEpochSec),
        clanGames(nowEpochSec),
        raidWeekend(nowEpochSec, raid),
        traderReset(nowEpochSec),
    )

    fun goldPass(nowEpochSec: Long, apiEndTime: Long? = null): CalendarEventStatus {
        if (apiEndTime != null && apiEndTime > nowEpochSec) {
            return CalendarEventStatus(
                kind = CalendarEventKind.GOLD_PASS,
                isActiveNow = true,
                targetEpochSec = apiEndTime,
                secondsLeft = apiEndTime - nowEpochSec,
                isCalibratedFromApi = true,
            )
        }
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val thisReset = zdt.withDayOfMonth(1).withHour(8).withMinute(0).withSecond(0).withNano(0)
        val nextReset = if (zdt.isBefore(thisReset)) thisReset else thisReset.plusMonths(1)
        val endSec = nextReset.toEpochSecond()
        return CalendarEventStatus(
            kind = CalendarEventKind.GOLD_PASS,
            isActiveNow = true,
            targetEpochSec = endSec,
            secondsLeft = (endSec - nowEpochSec).coerceAtLeast(0L),
            isCalibratedFromApi = false,
        )
    }

    fun cwl(nowEpochSec: Long): CalendarEventStatus {
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val startThisMonth = zdt.withDayOfMonth(1).withHour(8).withMinute(0).withSecond(0).withNano(0)
        val endThisMonth = zdt.withDayOfMonth(11).withHour(8).withMinute(0).withSecond(0).withNano(0)
        return if (!zdt.isBefore(startThisMonth) && zdt.isBefore(endThisMonth)) {
            val endSec = endThisMonth.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.CWL,
                isActiveNow = true,
                targetEpochSec = endSec,
                secondsLeft = (endSec - nowEpochSec).coerceAtLeast(0L),
            )
        } else {
            val nextStart = if (zdt.isBefore(startThisMonth)) startThisMonth else startThisMonth.plusMonths(1)
            val startSec = nextStart.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.CWL,
                isActiveNow = false,
                targetEpochSec = startSec,
                secondsLeft = (startSec - nowEpochSec).coerceAtLeast(0L),
            )
        }
    }

    /**
     * Weekly Ranked Tournament cycle in UTC:
     * - Battle Week: Tuesday 05:00 UTC -> next Monday 05:00 UTC (`isActiveNow = true`)
     * - Settlement / Reset: Monday 05:00 UTC -> Tuesday 05:00 UTC (`isActiveNow = false`)
     */
    fun rankedTournament(nowEpochSec: Long): CalendarEventStatus {
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val monStart = zdt.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .withHour(5).withMinute(0).withSecond(0).withNano(0)
        val weekAnchorMon = if (zdt.isBefore(monStart)) monStart.minusWeeks(1) else monStart
        val tueStart = weekAnchorMon.plusDays(1)
        val nextMonEnd = weekAnchorMon.plusWeeks(1)
        return if (!zdt.isBefore(tueStart)) {
            val endSec = nextMonEnd.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.RANKED_TOURNAMENT,
                isActiveNow = true,
                targetEpochSec = endSec,
                secondsLeft = (endSec - nowEpochSec).coerceAtLeast(0L),
            )
        } else {
            val startSec = tueStart.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.RANKED_TOURNAMENT,
                isActiveNow = false,
                targetEpochSec = startSec,
                secondsLeft = (startSec - nowEpochSec).coerceAtLeast(0L),
            )
        }
    }

    fun clanGames(nowEpochSec: Long): CalendarEventStatus {
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val startThisMonth = zdt.withDayOfMonth(22).withHour(8).withMinute(0).withSecond(0).withNano(0)
        val endThisMonth = zdt.withDayOfMonth(28).withHour(8).withMinute(0).withSecond(0).withNano(0)
        return if (!zdt.isBefore(startThisMonth) && zdt.isBefore(endThisMonth)) {
            val endSec = endThisMonth.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.CLAN_GAMES,
                isActiveNow = true,
                targetEpochSec = endSec,
                secondsLeft = (endSec - nowEpochSec).coerceAtLeast(0L),
            )
        } else {
            val nextStart = if (zdt.isBefore(startThisMonth)) startThisMonth else startThisMonth.plusMonths(1)
            val startSec = nextStart.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.CLAN_GAMES,
                isActiveNow = false,
                targetEpochSec = startSec,
                secondsLeft = (startSec - nowEpochSec).coerceAtLeast(0L),
            )
        }
    }

    fun raidWeekend(nowEpochSec: Long, raid: OnlineRaidSnapshot? = null): CalendarEventStatus {
        if (raid != null && raid.isOngoing && raid.endTime != null && raid.endTime > nowEpochSec) {
            return CalendarEventStatus(
                kind = CalendarEventKind.RAID_WEEKEND,
                isActiveNow = true,
                targetEpochSec = raid.endTime,
                secondsLeft = raid.endTime - nowEpochSec,
                isCalibratedFromApi = true,
            )
        }
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val friStart: ZonedDateTime = zdt.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))
            .withHour(7).withMinute(0).withSecond(0).withNano(0)
        val monEnd = friStart.plusDays(3) // Monday 07:00 UTC
        return if (!zdt.isBefore(friStart) && zdt.isBefore(monEnd)) {
            val endSec = monEnd.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.RAID_WEEKEND,
                isActiveNow = true,
                targetEpochSec = endSec,
                secondsLeft = (endSec - nowEpochSec).coerceAtLeast(0L),
            )
        } else {
            val nextFri = if (zdt.isBefore(friStart)) friStart else friStart.plusWeeks(1)
            val startSec = nextFri.toEpochSecond()
            CalendarEventStatus(
                kind = CalendarEventKind.RAID_WEEKEND,
                isActiveNow = false,
                targetEpochSec = startSec,
                secondsLeft = (startSec - nowEpochSec).coerceAtLeast(0L),
            )
        }
    }

    fun traderReset(nowEpochSec: Long): CalendarEventStatus {
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(ZoneOffset.UTC)
        val thisTue = zdt.with(TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY))
            .withHour(8).withMinute(0).withSecond(0).withNano(0)
        val nextTue = if (zdt.isBefore(thisTue)) thisTue else thisTue.plusWeeks(1)
        val sec = nextTue.toEpochSecond()
        return CalendarEventStatus(
            kind = CalendarEventKind.TRADER_RESET,
            isActiveNow = false,
            targetEpochSec = sec,
            secondsLeft = (sec - nowEpochSec).coerceAtLeast(0L),
        )
    }
}
