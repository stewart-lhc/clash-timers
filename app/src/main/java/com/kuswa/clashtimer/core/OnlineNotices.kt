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
    ): Result {
        val online = state.online ?: return Result(emptyList(), emptySet())
        val prefs = settings.notifications
        val zh = strings.isChinese
        val notices = mutableListOf<FinishNotice>()
        val activeKeys = mutableSetOf<String>()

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
                        val remTime = OnlineFormat.formatShortTimeLeft(endTime - now, zh)
                        val modeLabel = if (war.isCwl) {
                            if (zh) "部落战联赛" else "CWL"
                        } else {
                            if (zh) "部落战" else "Clan War"
                        }
                        notices += FinishNotice(
                            jobKey = key,
                            title = if (zh) "$modeLabel 催刀：剩余 ${war.remainingAttacks} 刀" else "$modeLabel: ${war.remainingAttacks} attack(s) left",
                            text = if (zh) {
                                "${war.clanName ?: ""} ${war.clanStars}★ vs ${war.opponentStars}★ · 还有 $remTime 结束"
                            } else {
                                "${war.clanStars}★ vs ${war.opponentStars}★ · Ends in $remTime"
                            },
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
                        val remTime = OnlineFormat.formatShortTimeLeft(endTime - now, zh)
                        notices += FinishNotice(
                            jobKey = key,
                            title = if (zh) "都城突袭提醒：还剩 ${raid.remainingAttacks} 刀" else "Capital Raid: ${raid.remainingAttacks} attack(s) left",
                            text = if (zh) {
                                "本周已打 ${raid.playerAttacksUsed}/${raid.playerAttacksTotal} 刀 · 还有 $remTime 结束"
                            } else {
                                "${raid.playerAttacksUsed}/${raid.playerAttacksTotal} used · Ends in $remTime"
                            },
                            channel = NoticeChannel.RAID_REMINDER,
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
    ): Long? {
        val online = state.online ?: return null
        val prefs = settings.notifications
        val candidates = mutableListOf<Long>()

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

        return candidates.minOrNull()
    }
}
