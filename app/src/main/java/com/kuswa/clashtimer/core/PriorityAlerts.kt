package com.kuswa.clashtimer.core

enum class AlertSeverity { CRITICAL, WARNING, READY, INFO }

enum class AlertTarget { WAR, RAID, BUILDERS, LAB, PET, HELPERS }

data class PriorityAlert(
    val id: String,
    val severity: AlertSeverity,
    val target: AlertTarget,
    val shortChipText: String,
    val headline: String,
    val detail: String,
)

/**
 * Computes ordered, scroll-free priority reminders for both the App's top Radar
 * and the Desktop Widget's pinned 1-page Priority Strip.
 */
object PriorityAlerts {

    fun evaluate(
        model: WidgetModel,
        online: OnlineAccountSnapshot?,
        now: Long,
        strings: CoreStrings = EnglishCoreStrings,
        goldPassEndTime: Long? = null,
        showCalendarAlerts: Boolean = true,
    ): List<PriorityAlert> {
        val alerts = mutableListOf<PriorityAlert>()

        // 1. Clan War / CWL Battle Day or Preparation Day attacks remaining
        if (online != null && online.war.playerInWar && online.warRemainingAttacks > 0) {
            val war = online.war
            val leftRem = war.remainingAttacks
            val totalAtt = war.playerAttacksTotal.coerceAtLeast(1)
            val warLabel = strings.warTypeShort(war.isCwl, war.cwlRound)
            when (war.state) {
                "inWar" -> {
                    val leftSec = ((war.endTime ?: 0L) - now).coerceAtLeast(0L)
                    if (leftSec > 0L || war.endTime == null) {
                        val sev = if (leftSec in 1L..7200L) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                        val leftStr = if (leftSec > 0L) strings.formatShortTimeLeft(leftSec) else null
                        val chip = strings.warAlertChip(warLabel, leftRem, totalAtt, leftStr)
                        val detail = strings.warAlertDetailRem(war.clanStars, war.opponentStars, leftRem, totalAtt)
                        alerts += PriorityAlert(
                            id = "war_battle",
                            severity = sev,
                            target = AlertTarget.WAR,
                            shortChipText = chip,
                            headline = strings.warAlertHeadPending(warLabel),
                            detail = detail,
                        )
                    }
                }
                "preparation" -> {
                    val startIn = ((war.startTime ?: 0L) - now).coerceAtLeast(0L)
                    if (startIn > 0L) {
                        val tStr = strings.formatShortTimeLeft(startIn)
                        alerts += PriorityAlert(
                            id = "war_prep",
                            severity = AlertSeverity.INFO,
                            target = AlertTarget.WAR,
                            shortChipText = strings.warAlertChipPrep(warLabel, tStr),
                            headline = strings.warAlertHeadPrep(warLabel),
                            detail = strings.warAlertDetailPrep(tStr, totalAtt),
                        )
                    }
                }
            }
        }

        // 2. Capital Raid Weekend ongoing attacks
        if (online != null && online.isRaidActionNeeded(now)) {
            val raid = online.raid
            val totalAtt = maxOf(raid.playerAttacksTotal, raid.playerAttacksUsed, 1)
            val leftSec = ((raid.endTime ?: 0L) - now).coerceAtLeast(0L)
            val sev = if (leftSec in 1L..(6 * 3600L)) AlertSeverity.CRITICAL else AlertSeverity.WARNING
            val leftStr = strings.formatShortTimeLeft(leftSec)
            val chip = strings.raidAlertChip(raid.playerAttacksUsed, totalAtt, leftStr)
            alerts += PriorityAlert(
                id = "raid_weekend",
                severity = sev,
                target = AlertTarget.RAID,
                shortChipText = chip,
                headline = strings.raidAlertHead(),
                detail = strings.raidAlertDetail(raid.playerAttacksUsed, totalAtt, leftStr),
            )
        }

        // 3. Boost Waste Alert on local jobs
        val wasteJobs = model.allRows.filter { it.kind == RowKind.RUNNING && it.wasteWarning != null }
        if (wasteJobs.isNotEmpty()) {
            val worst = wasteJobs.maxByOrNull { it.wasteWarning?.wastedWallSec ?: 0L }!!
            val wallStr = strings.formatDurationShort(worst.wasteWarning!!.wastedWallSec)
            alerts += PriorityAlert(
                id = "boost_waste",
                severity = AlertSeverity.CRITICAL,
                target = AlertTarget.BUILDERS,
                shortChipText = strings.wasteAlertChip(wallStr),
                headline = strings.wasteAlertHead(),
                detail = strings.wasteAlertDetail(worst.name, wallStr),
            )
        }

        // 4. Idle Regular Builders
        if (model.hasData && model.idleBuildersCount > 0) {
            val c = model.idleBuildersCount
            alerts += PriorityAlert(
                id = "idle_builders",
                severity = AlertSeverity.WARNING,
                target = AlertTarget.BUILDERS,
                shortChipText = strings.idleBuildersChip(c),
                headline = strings.idleBuildersHead(c),
                detail = strings.idleBuildersDetail(),
            )
        }

        // 5. Idle Lab
        if (model.hasData && model.hasLaboratory && model.labRow.kind == RowKind.IDLE) {
            alerts += PriorityAlert(
                id = "idle_lab",
                severity = AlertSeverity.WARNING,
                target = AlertTarget.LAB,
                shortChipText = strings.idleLabChip(),
                headline = strings.idleLabHead(),
                detail = strings.idleLabDetail(),
            )
        }

        // 6. Idle Pet House
        if (model.hasData && model.hasPetHouse && model.petRow.kind == RowKind.IDLE) {
            alerts += PriorityAlert(
                id = "idle_pet",
                severity = AlertSeverity.INFO,
                target = AlertTarget.PET,
                shortChipText = strings.idlePetChip(),
                headline = strings.idlePetHead(),
                detail = strings.idlePetDetail(),
            )
        }

        // 7. Cooled-down Helpers Ready
        val readyHelpers = model.allHelperStatuses.filterIsInstance<AllHelperStatus.Ready>()
        if (readyHelpers.isNotEmpty()) {
            val namesStr = readyHelpers.joinToString("/") { strings.helperName(it.kind) }
            alerts += PriorityAlert(
                id = "helpers_ready",
                severity = AlertSeverity.READY,
                target = AlertTarget.HELPERS,
                shortChipText = strings.helpersReadyChip(readyHelpers.size),
                headline = strings.helpersReadyHead(readyHelpers.size),
                detail = namesStr,
            )
        }

        // 8. Builder Finish Collision (2+ builders finishing within 2 hours)
        val collisions = VillageProgressEngine.detectBuilderCollisions(model, now)
        if (collisions.isNotEmpty()) {
            val c = collisions.first()
            val gapStr = strings.formatShortTimeLeft(c.gapSec.coerceAtLeast(60L))
            alerts += PriorityAlert(
                id = "builder_collision",
                severity = AlertSeverity.INFO,
                target = AlertTarget.BUILDERS,
                shortChipText = strings.collisionChip(gapStr),
                headline = strings.collisionHead(),
                detail = strings.collisionDetail(c.firstName, c.secondName, gapStr),
            )
        }

        // 9. Gold Pass (<48h) & Trader Reset (<12h) calendar reminders
        if (showCalendarAlerts && now >= 1_700_000_000L) {
            val gp = GameCalendar.goldPass(now, goldPassEndTime)
            if (gp.secondsLeft in 1L..(48 * 3600L)) {
                val leftStr = strings.formatShortTimeLeft(gp.secondsLeft)
                alerts += PriorityAlert(
                    id = "gold_pass_ending",
                    severity = AlertSeverity.INFO,
                    target = AlertTarget.BUILDERS,
                    shortChipText = strings.goldPassChip(leftStr),
                    headline = strings.goldPassHead(),
                    detail = strings.goldPassDetail(leftStr),
                )
            }
            val trader = GameCalendar.traderReset(now)
            if (trader.secondsLeft in 1L..(12 * 3600L)) {
                val leftStr = strings.formatShortTimeLeft(trader.secondsLeft)
                alerts += PriorityAlert(
                    id = "trader_reset",
                    severity = AlertSeverity.INFO,
                    target = AlertTarget.RAID,
                    shortChipText = strings.traderChip(leftStr),
                    headline = strings.traderHead(),
                    detail = strings.traderDetail(leftStr),
                )
            }
        }

        return alerts.sortedBy { severityRank(it.severity) }
    }

    fun accountUrgency(
        model: WidgetModel?,
        online: OnlineAccountSnapshot?,
        now: Long,
    ): AlertSeverity? {
        if (online != null) {
            if (online.war.playerInWar && online.war.state == "inWar" && online.warRemainingAttacks > 0) {
                val left = (online.war.endTime ?: Long.MAX_VALUE) - now
                return if (left <= 7200L) AlertSeverity.CRITICAL else AlertSeverity.WARNING
            }
            if (online.isRaidActionNeeded(now)) {
                val left = (online.raid.endTime ?: Long.MAX_VALUE) - now
                return if (left <= 6 * 3600L) AlertSeverity.CRITICAL else AlertSeverity.WARNING
            }
        }
        if (model != null && model.hasData) {
            if (model.allRows.any { it.kind == RowKind.RUNNING && it.wasteWarning != null }) return AlertSeverity.CRITICAL
            if (model.idleBuildersCount > 0 || (model.hasLaboratory && model.labRow.kind == RowKind.IDLE)) {
                return AlertSeverity.WARNING
            }
            if (model.allHelperStatuses.any { it is AllHelperStatus.Ready }) return AlertSeverity.READY
        }
        return null
    }

    private fun severityRank(sev: AlertSeverity): Int = when (sev) {
        AlertSeverity.CRITICAL -> 0
        AlertSeverity.WARNING -> 1
        AlertSeverity.READY -> 2
        AlertSeverity.INFO -> 3
    }
}
