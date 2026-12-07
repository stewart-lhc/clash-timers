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
        val zh = strings.isChinese
        val alerts = mutableListOf<PriorityAlert>()

        // 1. Clan War / CWL Battle Day or Preparation Day attacks remaining
        if (online != null && online.war.playerInWar && online.warRemainingAttacks > 0) {
            val war = online.war
            val leftRem = war.remainingAttacks
            val totalAtt = war.playerAttacksTotal.coerceAtLeast(1)
            val warLabel = if (war.isCwl) {
                if (zh) "联赛${war.cwlRound?.let { "R$it" } ?: ""}" else "CWL${war.cwlRound?.let { " R$it" } ?: ""}"
            } else {
                if (zh) "部落战" else "War"
            }
            when (war.state) {
                "inWar" -> {
                    val leftSec = ((war.endTime ?: 0L) - now).coerceAtLeast(0L)
                    if (leftSec > 0L || war.endTime == null) {
                        val sev = if (leftSec in 1L..7200L) AlertSeverity.CRITICAL else AlertSeverity.WARNING
                        val leftStr = if (leftSec > 0L) OnlineFormat.formatShortTimeLeft(leftSec, zh) else ""
                        val chip = if (zh) {
                            "$warLabel 剩${leftRem}刀" + if (leftStr.isNotEmpty()) "·$leftStr" else ""
                        } else {
                            "$warLabel ${leftRem}/${totalAtt}" + if (leftStr.isNotEmpty()) "·$leftStr" else ""
                        }
                        val detail = if (zh) {
                            "${war.clanName ?: ""} ${war.clanStars}★ vs ${war.opponentStars}★ · 剩余 $leftRem/$totalAtt 刀"
                        } else {
                            "${war.clanStars}★ vs ${war.opponentStars}★ · $leftRem/$totalAtt attacks left"
                        }
                        alerts += PriorityAlert(
                            id = "war_battle",
                            severity = sev,
                            target = AlertTarget.WAR,
                            shortChipText = chip,
                            headline = if (zh) "$warLabel 战斗日待出刀" else "$warLabel attacks pending",
                            detail = detail,
                        )
                    }
                }
                "preparation" -> {
                    val startIn = ((war.startTime ?: 0L) - now).coerceAtLeast(0L)
                    if (startIn > 0L) {
                        val tStr = OnlineFormat.formatShortTimeLeft(startIn, zh)
                        alerts += PriorityAlert(
                            id = "war_prep",
                            severity = AlertSeverity.INFO,
                            target = AlertTarget.WAR,
                            shortChipText = if (zh) "$warLabel 准备中·$tStr" else "$warLabel prep·$tStr",
                            headline = if (zh) "$warLabel 准备日" else "$warLabel preparation",
                            detail = if (zh) "$tStr 后开启战斗日（共 $totalAtt 刀）" else "Battle day starts in $tStr ($totalAtt att)",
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
            val leftStr = OnlineFormat.formatShortTimeLeft(leftSec, zh)
            val chip = if (zh) "突袭 ${raid.playerAttacksUsed}/$totalAtt·$leftStr" else "Raid ${raid.playerAttacksUsed}/$totalAtt·$leftStr"
            alerts += PriorityAlert(
                id = "raid_weekend",
                severity = sev,
                target = AlertTarget.RAID,
                shortChipText = chip,
                headline = if (zh) "都城突袭周末未打满" else "Capital Raid attacks left",
                detail = if (zh) "已打 ${raid.playerAttacksUsed}/$totalAtt 刀 · 还剩 $leftStr 结束" else "${raid.playerAttacksUsed}/$totalAtt used · $leftStr remaining",
            )
        }

        // 3. Boost Waste Alert on local jobs
        val wasteJobs = model.allRows.filter { it.kind == RowKind.RUNNING && it.wasteWarning != null }
        if (wasteJobs.isNotEmpty()) {
            val worst = wasteJobs.maxByOrNull { it.wasteWarning?.wastedWallSec ?: 0L }!!
            val wallStr = BoostWaste.formatDurationShort(worst.wasteWarning!!.wastedWallSec)
            alerts += PriorityAlert(
                id = "boost_waste",
                severity = AlertSeverity.CRITICAL,
                target = AlertTarget.BUILDERS,
                shortChipText = if (zh) "药水将空转 $wallStr" else "Boost idle $wallStr",
                headline = if (zh) "防药水浪费提醒" else "Boost waste alert",
                detail = if (zh) "${worst.name} 完工后将空转 $wallStr 加速" else "${worst.name} leaves $wallStr boost idle",
            )
        }

        // 4. Idle Regular Builders
        if (model.hasData && model.idleBuildersCount > 0) {
            val c = model.idleBuildersCount
            alerts += PriorityAlert(
                id = "idle_builders",
                severity = AlertSeverity.WARNING,
                target = AlertTarget.BUILDERS,
                shortChipText = if (zh) "${c}工人空闲" else "$c Builder free",
                headline = if (zh) "有 $c 名建筑工人空闲" else "$c builder(s) idle",
                detail = if (zh) "请尽快安排新升级避免浪费时间" else "Start an upgrade so builders keep working",
            )
        }

        // 5. Idle Lab
        if (model.hasData && model.hasLaboratory && model.labRow.kind == RowKind.IDLE) {
            alerts += PriorityAlert(
                id = "idle_lab",
                severity = AlertSeverity.WARNING,
                target = AlertTarget.LAB,
                shortChipText = if (zh) "实验室空闲" else "Lab idle",
                headline = if (zh) "实验室未安排研究" else "Laboratory is idle",
                detail = if (zh) "兵种/法术/攻城研究目前闲置" else "Start a new lab research",
            )
        }

        // 6. Idle Pet House
        if (model.hasData && model.hasPetHouse && model.petRow.kind == RowKind.IDLE) {
            alerts += PriorityAlert(
                id = "idle_pet",
                severity = AlertSeverity.INFO,
                target = AlertTarget.PET,
                shortChipText = if (zh) "战宠空闲" else "Pets idle",
                headline = if (zh) "战宠小屋空闲" else "Pet House is idle",
                detail = if (zh) "可安排战宠升级" else "Start a pet upgrade",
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
                shortChipText = if (zh) "帮手就绪(${readyHelpers.size})" else "Helper ready(${readyHelpers.size})",
                headline = if (zh) "${readyHelpers.size} 个村庄帮手已就绪" else "${readyHelpers.size} helper(s) ready",
                detail = namesStr,
            )
        }

        // 8. Builder Finish Collision (2+ builders finishing within 2 hours)
        val collisions = VillageProgressEngine.detectBuilderCollisions(model, now)
        if (collisions.isNotEmpty()) {
            val c = collisions.first()
            val gapStr = OnlineFormat.formatShortTimeLeft(c.gapSec.coerceAtLeast(60L), zh)
            alerts += PriorityAlert(
                id = "builder_collision",
                severity = AlertSeverity.INFO,
                target = AlertTarget.BUILDERS,
                shortChipText = if (zh) "工人撞车·差$gapStr" else "Builders close·$gapStr",
                headline = if (zh) "工人完工时间相近" else "Builder finish collision",
                detail = if (zh) "${c.firstName} 与 ${c.secondName} 间隔仅 $gapStr，注意预留资源"
                else "${c.firstName} & ${c.secondName} finish within $gapStr",
            )
        }

        // 9. Gold Pass (<48h) & Trader Reset (<12h) calendar reminders
        if (showCalendarAlerts && now >= 1_700_000_000L) {
            val gp = GameCalendar.goldPass(now, goldPassEndTime)
            if (gp.secondsLeft in 1L..(48 * 3600L)) {
                val leftStr = OnlineFormat.formatShortTimeLeft(gp.secondsLeft, zh)
                alerts += PriorityAlert(
                    id = "gold_pass_ending",
                    severity = AlertSeverity.INFO,
                    target = AlertTarget.BUILDERS,
                    shortChipText = if (zh) "月卡余$leftStr" else "Gold Pass·$leftStr",
                    headline = if (zh) "黄金令牌赛季即将结束" else "Gold Pass season ending",
                    detail = if (zh) "还剩 $leftStr，记得领取奖励并消耗资源库" else "Ends in $leftStr — claim rewards & spend bank",
                )
            }
            val trader = GameCalendar.traderReset(now)
            if (trader.secondsLeft in 1L..(12 * 3600L)) {
                val leftStr = OnlineFormat.formatShortTimeLeft(trader.secondsLeft, zh)
                alerts += PriorityAlert(
                    id = "trader_reset",
                    severity = AlertSeverity.INFO,
                    target = AlertTarget.RAID,
                    shortChipText = if (zh) "商人刷新·$leftStr" else "Trader·$leftStr",
                    headline = if (zh) "商人每周商店即将刷新" else "Trader weekly reset soon",
                    detail = if (zh) "还剩 $leftStr 刷新，可用突袭奖章兑换矿石/药水" else "Resets in $leftStr — spend Raid Medals",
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
