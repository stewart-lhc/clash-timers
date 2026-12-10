package com.kuswa.clashtimer.core

/**
 * Generates system notification alerts and wakeup alarm timestamps for online War/CWL
 * and Capital Raid Weekend remaining attacks.
 */
object OnlineNotices {

    data class Result(
        val notices: List<FinishNotice>,
        val activeKeys: Set<String>,
    )

    fun check(
        state: AppState,
        settings: AppSettings,
        now: Long,
        strings: CoreStrings = EnglishCoreStrings,
        goldPassEndTime: Long? = null,
    ): Result {
        val prefs = settings.notifications
        val notices = mutableListOf<FinishNotice>()
        val activeKeys = mutableSetOf<String>()

        val online = state.online
        if (online != null) {
            // 1. Clan War / CWL Battle Day reminder
            val war = online.war
            if (prefs.warReminderEnabled && war.playerInWar && war.state == "inWar" && war.remainingAttacks > 0) {
                val endTime = war.endTime
                if (endTime != null && endTime > now) {
                    val leadSec = prefs.warReminderLeadHours.coerceAtLeast(1) * 3600L
                    if (endTime - now <= leadSec) {
                        val key = "online:war:${war.warType}:${endTime}:${war.playerAttacksUsed}"
                        activeKeys += key
                        if (key !in state.notified) {
                            val remTime = strings.formatShortTimeLeft(endTime - now)
                            val modeLabel = strings.warTypeShort(war.isCwl, war.cwlRound)
                            notices += FinishNotice(
                                jobKey = key,
                                title = strings.noticeWarTitle(modeLabel, war.remainingAttacks),
                                text = strings.noticeWarText(war.clanStars, war.opponentStars, remTime),
                                channel = NoticeChannel.WAR_REMINDER,
                            )
                        }
                    }
                }
            }

            // 2. Capital Raid Weekend reminder
            val raid = online.raid
            if (prefs.raidReminderEnabled && raid.isOngoing && raid.remainingAttacks > 0) {
                val endTime = raid.endTime
                if (endTime != null && endTime > now) {
                    val leadSec = prefs.raidReminderLeadHours.coerceAtLeast(1) * 3600L
                    if (endTime - now <= leadSec) {
                        val key = "online:raid:${endTime}:${raid.playerAttacksUsed}:${raid.playerAttacksTotal}"
                        activeKeys += key
                        if (key !in state.notified) {
                            val remTime = strings.formatShortTimeLeft(endTime - now)
                            notices += FinishNotice(
                                jobKey = key,
                                title = strings.noticeRaidTitle(raid.remainingAttacks),
                                text = strings.noticeRaidText(raid.playerAttacksUsed, raid.playerAttacksTotal, remTime),
                                channel = NoticeChannel.RAID_REMINDER,
                            )
                        }
                    }
                }
            }
        }

        // 3. Gold Pass (<24h) and Trader weekly reset (<6h) reminders (offline-capable)
        if (now >= 1_700_000_000L) {
            if (prefs.goldPassReminderEnabled) {
                val gp = GameCalendar.goldPass(now, goldPassEndTime)
                if (gp.secondsLeft in 1L..(24 * 3600L)) {
                    val key = "event:goldpass:${gp.targetEpochSec}"
                    activeKeys += key
                    if (key !in state.notified) {
                        val remTime = strings.formatShortTimeLeft(gp.secondsLeft)
                        notices += FinishNotice(
                            jobKey = key,
                            title = strings.noticeGoldPassTitle(),
                            text = strings.noticeGoldPassText(remTime),
                            channel = NoticeChannel.EVENT_REMINDER,
                        )
                    }
                }
            }
            if (prefs.traderReminderEnabled) {
                val trader = GameCalendar.traderReset(now)
                if (trader.secondsLeft in 1L..(6 * 3600L)) {
                    val key = "event:trader:${trader.targetEpochSec}"
                    activeKeys += key
                    if (key !in state.notified) {
                        val remTime = strings.formatShortTimeLeft(trader.secondsLeft)
                        notices += FinishNotice(
                            jobKey = key,
                            title = strings.noticeTraderTitle(),
                            text = strings.noticeTraderText(remTime),
                            channel = NoticeChannel.EVENT_REMINDER,
                        )
                    }
                }
            }
        }

        return Result(notices, activeKeys)
    }

    fun nextAlarmAt(
        state: AppState,
        settings: AppSettings,
        now: Long,
        goldPassEndTime: Long? = null,
    ): Long? {
        val prefs = settings.notifications
        val candidates = mutableListOf<Long>()

        val online = state.online
        if (online != null) {
            val war = online.war
            if (prefs.warReminderEnabled && war.playerInWar && war.state == "inWar" && war.remainingAttacks > 0) {
                war.endTime?.let { end ->
                    val triggerAt = end - prefs.warReminderLeadHours.coerceAtLeast(1) * 3600L
                    if (triggerAt > now) candidates += triggerAt
                }
            }

            val raid = online.raid
            if (prefs.raidReminderEnabled && raid.isOngoing && raid.remainingAttacks > 0) {
                raid.endTime?.let { end ->
                    val triggerAt = end - prefs.raidReminderLeadHours.coerceAtLeast(1) * 3600L
                    if (triggerAt > now) candidates += triggerAt
                }
            }
        }

        if (now >= 1_700_000_000L) {
            if (prefs.goldPassReminderEnabled) {
                val gp = GameCalendar.goldPass(now, goldPassEndTime)
                val triggerAt = gp.targetEpochSec - 24 * 3600L
                if (triggerAt > now) candidates += triggerAt
            }
            if (prefs.traderReminderEnabled) {
                val trader = GameCalendar.traderReset(now)
                val triggerAt = trader.targetEpochSec - 6 * 3600L
                if (triggerAt > now) candidates += triggerAt
            }
        }

        return candidates.minOrNull()
    }
}
