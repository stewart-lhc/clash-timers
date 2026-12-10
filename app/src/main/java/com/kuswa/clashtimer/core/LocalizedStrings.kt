package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private val FINISH_CLOCK_TODAY: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val FINISH_CLOCK_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

/** Localized strings used by pure-Kotlin core models (WidgetModel, FinishNotices, NameMap, SyncLogic). */
interface CoreStrings {
    val isChinese: Boolean
    val defaultPlayerName: String
    val goblinPlus: String
    val goblinTag: String
    val completed: String
    val idle: String
    val syncFailed: String
    val noData: String
    val laboratoryName: String
    val petHouseName: String
    val buildersSummaryName: String
    val buildersSection: String
    val labSection: String
    val petsSection: String
    val bitePill: String
    val soupPill: String
    val potionAddPill: String
    val finishClockFormatter: DateTimeFormatter

    fun formatFinishClock(finishAt: Long, now: Long, zone: ZoneId): String {
        val finishZdt = Instant.ofEpochSecond(finishAt).atZone(zone)
        val nowDate = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(nowDate, finishZdt.toLocalDate())
        return when {
            days <= 0L -> FINISH_CLOCK_TODAY.format(finishZdt)
            days < 7L -> finishClockFormatter.format(finishZdt)
            else -> FINISH_CLOCK_DATE.format(finishZdt)
        }
    }

    val newTag: String get() = if (isChinese) "新" else "new"
    val starLabSection: String get() = if (isChinese) "星空实验室" else "STAR LAB"
    fun bbBuildersLabel(busy: Int, total: Int): String =
        if (isChinese) "夜世界工人 $busy/$total" else "BB BUILDERS $busy/$total"
    fun freeBadge(count: Int): String = if (isChinese) "$count 空闲" else "$count FREE"
    fun updatedAtLabel(clock: String): String = if (isChinese) "更新于 $clock" else "Updated $clock"
    fun soonestTop3(busy: Int, total: Int): String =
        if (isChinese) "即将完成 Top3 · $busy/$total" else "SOONEST 3 · $busy/$total"
    fun helperName(kind: VillageHelperKind): String = when (kind) {
        VillageHelperKind.APPRENTICE -> helperFullName(HelperKind.APPRENTICE)
        VillageHelperKind.LAB_ASSISTANT -> helperFullName(HelperKind.LAB_ASSISTANT)
        VillageHelperKind.PROSPECTOR -> if (isChinese) "探矿者" else "Prospector"
        VillageHelperKind.ALCHEMIST -> if (isChinese) "炼金术士" else "Alchemist"
    }
    fun boostLabel(type: BoostType): String = when (type) {
        BoostType.BUILDER_POTION -> if (isChinese) "工人药水" else "Builder Potion"
        BoostType.BUILDER_BITE -> if (isChinese) "工人大餐" else "Builder Bite"
        BoostType.RESEARCH_POTION -> if (isChinese) "研究药水" else "Research Potion"
        BoostType.PET_POTION -> if (isChinese) "战宠药水" else "Pet Potion"
        BoostType.STUDY_SOUP -> if (isChinese) "研究浓汤" else "Study Soup"
        BoostType.CLOCK_TOWER -> if (isChinese) "时光钟塔" else "Clock Tower"
    }
    fun thShort(level: Int): String = if (isChinese) "${level}本" else "TH$level"
    fun bhShort(level: Int): String = if (isChinese) "${level}夜" else "BH$level"

    fun boostPill(type: BoostType): String = when (type) {
        BoostType.BUILDER_BITE -> bitePill
        BoostType.STUDY_SOUP -> soupPill
        BoostType.CLOCK_TOWER -> if (isChinese) "钟塔" else boostLabel(BoostType.CLOCK_TOWER)
        else -> potionAddPill
    }

    fun formatDurationShort(seconds: Long): String = BoostWaste.formatDurationShort(seconds)

    fun formatShortTimeLeft(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(1L)
        val totalMin = (clamped + 59L) / 60L
        val d = totalMin / (24 * 60)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatCompactNumber(value: Long): String {
        val abs = abs(value)
        val sign = if (value < 0) "-" else ""
        return if (isChinese) {
            when {
                abs >= 100_000_000L -> String.format(Locale.US, "%s%.1f亿", sign, abs / 100_000_000.0)
                abs >= 10_000L -> String.format(Locale.US, "%s%.1f万", sign, abs / 10_000.0)
                else -> value.toString()
            }
        } else {
            when {
                abs >= 1_000_000_000L -> String.format(Locale.US, "%s%.1fB", sign, abs / 1_000_000_000.0)
                abs >= 1_000_000L -> String.format(Locale.US, "%s%.1fM", sign, abs / 1_000_000.0)
                abs >= 1_000L -> String.format(Locale.US, "%s%.1fK", sign, abs / 1_000.0)
                else -> value.toString()
            }
        }
    }

    fun formatDateShort(epochSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val fmt = DateTimeFormatter.ofPattern(
            if (isChinese) "MM-dd HH:mm" else "MMM d HH:mm",
            if (isChinese) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH,
        )
        return fmt.format(Instant.ofEpochSecond(epochSec).atZone(zone))
    }

    fun roleLabel(role: String?): String = when (role) {
        "leader" -> if (isChinese) "首领" else "Leader"
        "coLeader" -> if (isChinese) "副首领" else "Co-Leader"
        "admin" -> if (isChinese) "长老" else "Elder"
        "member" -> if (isChinese) "成员" else "Member"
        else -> role.orEmpty()
    }

    fun clockExactLabel(): String = if (isChinese) "0 分钟（标准时间）" else "0m (exact)"

    fun formatClockOffset(offsetSec: Long): String {
        if (offsetSec == 0L) return clockExactLabel()
        val sign = if (offsetSec > 0) "+" else "-"
        val total = abs(offsetSec)
        val mins = total / 60
        val secs = total % 60
        return when {
            mins > 0 && secs > 0 -> "$sign${mins}${minUnitShort()} ${secs}${secUnitShort()}"
            mins > 0 -> "$sign${mins}${minUnitShort()}"
            else -> "$sign${secs}${secUnitShort()}"
        }
    }

    fun minUnitShort(): String = if (isChinese) "分" else "m"
    fun secUnitShort(): String = if (isChinese) "秒" else "s"

    fun syncFailureCodeMessage(code: SyncFailureCode): String = when (code) {
        SyncFailureCode.EMPTY_CLIPBOARD -> if (isChinese) "剪贴板为空，请先在游戏内复制村庄数据" else "Clipboard is empty — copy village data in Clash first."
        SyncFailureCode.NOT_VILLAGE -> if (isChinese) "剪贴板内容不是《部落冲突》村庄数据" else "Clipboard does not contain Clash village data."
        SyncFailureCode.OLDER_EXPORT -> if (isChinese) "剪贴板数据早于当前已同步记录" else "Copied data is older than your current village."
        SyncFailureCode.PARSE_ERROR -> if (isChinese) "无法识别剪贴板内容，请在游戏内重新复制" else "Could not read copied village data — copy again in Clash."
        SyncFailureCode.UNKNOWN -> if (isChinese) "无法导入村庄数据，请重试" else "Could not import village data — please try again."
    }

    fun syncUpToDateDescribe(tag: String): String =
        if (isChinese) "数据已是最新，无需重复导入 ($tag)" else "Already up to date, no need to re-import ($tag)"

    fun syncUpToDateToast(label: String?): String = if (isChinese) {
        if (label != null) "$label 数据已是最新，无需重复导入" else "数据已是最新，无需重复导入"
    } else {
        if (label != null) "$label already up to date" else "Already up to date"
    }

    fun syncToastHeader(label: String?, isNewAccount: Boolean): String = when {
        isNewAccount && label != null -> if (isChinese) "已新增账号 $label" else "Added $label"
        label != null -> if (isChinese) "已同步 $label" else "Synced $label"
        else -> if (isChinese) "已同步" else "Synced"
    }

    fun syncToastBusyNext(busy: Int, total: Int, nextRem: String?): String = buildString {
        append(if (isChinese) " · $busy/${total}忙碌" else " · $busy/$total busy")
        if (nextRem != null) {
            append(if (isChinese) " · 下项完成 $nextRem" else " · next done $nextRem")
        }
    }

    fun syncAccountSavedExtra(count: Int): String =
        if (isChinese) " · 已保存 $count 个村庄" else " · $count villages saved"

    fun villageNumbered(n: Int): String = if (isChinese) "村庄 $n" else "Village $n"

    fun accountSuffixTh(thLevel: Int): String = " · ${thShort(thLevel)}"

    fun warTypeShort(isCwl: Boolean, round: Int?): String = if (isCwl) {
        if (round != null) {
            if (isChinese) "联赛R$round" else "CWL R$round"
        } else {
            if (isChinese) "联赛" else "CWL"
        }
    } else {
        if (isChinese) "部落战" else "War"
    }

    fun warAlertChip(war: String, rem: Int, tot: Int, time: String?): String =
        if (time != null) "$war $rem/$tot · $time" else "$war $rem/$tot"

    fun warAlertHeadPending(war: String): String =
        if (isChinese) "$war 战斗日待出刀" else "$war attacks pending"

    fun warAlertDetailRem(clanStars: Int, oppStars: Int, rem: Int, tot: Int): String =
        if (isChinese) "${clanStars}★ vs ${oppStars}★ · 剩余 $rem/$tot 刀"
        else "${clanStars}★ vs ${oppStars}★ · $rem/$tot attacks left"

    fun warAlertChipPrep(war: String, time: String): String =
        if (isChinese) "$war 准备中·$time" else "$war prep · $time"

    fun warAlertHeadPrep(war: String): String =
        if (isChinese) "$war 准备日" else "$war preparation"

    fun warAlertDetailPrep(time: String, tot: Int): String =
        if (isChinese) "$time 后开启战斗日（共 $tot 刀）" else "Battle starts in $time ($tot attacks)"

    fun raidAlertChip(used: Int, tot: Int, time: String): String = "Raid $used/$tot · $time"

    fun raidAlertHead(): String =
        if (isChinese) "都城突袭周末未打满" else "Raid attacks left"

    fun raidAlertDetail(used: Int, tot: Int, time: String): String =
        if (isChinese) "已打 $used/$tot 刀 · 还剩 $time 结束" else "$used/$tot used · $time left"

    fun wasteAlertChip(wall: String): String =
        if (isChinese) "药水将空转 $wall" else "Boost idle $wall"

    fun wasteAlertHead(): String =
        if (isChinese) "防药水浪费提醒" else "Boost waste alert"

    fun wasteAlertDetail(name: String, wall: String): String =
        if (isChinese) "$name 完工后将空转 $wall 加速" else "$name leaves $wall boost idle"

    fun idleBuildersChip(n: Int): String =
        if (isChinese) "${n}工人空闲" else "$n Builder free"

    fun idleBuildersHead(n: Int): String =
        if (isChinese) "有 $n 名建筑工人空闲" else "$n builder(s) idle"

    fun idleBuildersDetail(): String =
        if (isChinese) "请尽快安排新升级避免浪费时间" else "Start an upgrade to keep builders busy"

    fun idleLabChip(): String = if (isChinese) "实验室空闲" else "$laboratoryName idle"
    fun idleLabHead(): String = if (isChinese) "实验室未安排研究" else "$laboratoryName is idle"
    fun idleLabDetail(): String = if (isChinese) "兵种/法术/攻城研究目前闲置" else "Start a new research"

    fun idlePetChip(): String = if (isChinese) "战宠空闲" else "Pets idle"
    fun idlePetHead(): String = if (isChinese) "战宠小屋空闲" else "$petHouseName is idle"
    fun idlePetDetail(): String = if (isChinese) "可安排战宠升级" else "Start a pet upgrade"

    fun helpersReadyChip(n: Int): String =
        if (isChinese) "帮手就绪($n)" else "Helpers ready ($n)"

    fun helpersReadyHead(n: Int): String =
        if (isChinese) "$n 个村庄帮手已就绪" else "$n helper(s) ready"

    fun collisionChip(gap: String): String =
        if (isChinese) "工人错峰·差$gap" else "Builders close · $gap"

    fun collisionHead(): String =
        if (isChinese) "工人完工时间相近" else "Builders finish close together"

    fun collisionDetail(first: String, second: String, gap: String): String =
        if (isChinese) "$first 与 $second 间隔仅 $gap，注意预留资源" else "$first & $second finish within $gap"

    fun goldPassChip(time: String): String =
        if (isChinese) "月卡余$time" else "Gold Pass · $time"

    fun goldPassHead(): String =
        if (isChinese) "黄金令牌赛季即将结束" else "Gold Pass ending soon"

    fun goldPassDetail(time: String): String =
        if (isChinese) "还剩 $time，记得领取奖励并消耗资源库" else "Ends in $time — claim rewards & spend bank"

    fun traderChip(time: String): String =
        if (isChinese) "商人刷新·$time" else "Trader · $time"

    fun traderHead(): String =
        if (isChinese) "商人每周商店即将刷新" else "Trader resets soon"

    fun traderDetail(time: String): String =
        if (isChinese) "还剩 $time 刷新，可用突袭奖章兑换矿石/药水" else "Resets in $time — spend Raid Medals"

    fun noticeAdvTitle(title: String, dur: String): String =
        if (isChinese) "$title 将于 $dur 后完成" else "$title finishes in $dur"

    fun noticeAdvBody(title: String, isNew: Boolean, targetLevel: Int): String = if (isChinese) {
        if (isNew) "$title 即将建造完成" else "$title 即将升至 $targetLevel 级"
    } else {
        if (isNew) "$title is almost built." else "$title level $targetLevel completes soon."
    }

    fun noticeWasteTitle(title: String): String =
        if (isChinese) "防药水浪费提醒: $title" else "Boost alert: $title"

    fun noticeWasteText(wall: String, saved: String): String =
        if (isChinese) "完成后仍有 $wall 加速将空转（约浪费 $saved 加速时长）"
        else "$wall boost left idle after finish (~$saved saved)"

    fun noticeWarTitle(war: String, rem: Int): String =
        if (isChinese) "$war 催刀：剩余 $rem 刀" else "$war: $rem attack(s) left"

    fun noticeWarText(clanStars: Int, oppStars: Int, time: String): String =
        if (isChinese) "${clanStars}★ vs ${oppStars}★ · 还有 $time 结束"
        else "${clanStars}★ vs ${oppStars}★ · Ends in $time"

    fun noticeRaidTitle(rem: Int): String =
        if (isChinese) "都城突袭提醒：还剩 $rem 刀" else "Raid Weekend: $rem attack(s) left"

    fun noticeRaidText(used: Int, tot: Int, time: String): String =
        if (isChinese) "本周已打 $used/$tot 刀 · 还有 $time 结束"
        else "$used/$tot used · Ends in $time"

    fun noticeGoldPassTitle(): String =
        if (isChinese) "黄金令牌即将结束" else "Gold Pass ending soon"

    fun noticeGoldPassText(time: String): String =
        if (isChinese) "赛季还剩 $time 结束，别忘了领取奖励" else "Season ends in $time"

    fun noticeTraderTitle(): String =
        if (isChinese) "商人商店即将刷新" else "Trader weekly reset soon"

    fun noticeTraderText(time: String): String =
        if (isChinese) "还剩 $time 刷新，记得兑换突袭奖章物品" else "Resets in $time"

    fun shortActionCta(): String = if (isChinese) "出刀 ›" else "GO ›"

    fun buildersLabel(busy: Int, total: Int): String
    fun syncedAgo(agoText: String): String
    fun formatRemaining(seconds: Long): String
    fun formatAgo(seconds: Long): String
    fun formatCooldown(seconds: Long): String
    fun helperShortName(kind: HelperKind): String
    fun helperFullName(kind: HelperKind): String
    fun helperWorking(shortName: String, jobTitle: String, nextClock: String?): String
    fun helperCooldown(shortName: String, cooldownText: String): String
    fun helperReady(shortName: String): String
    fun helperReadyTitle(kind: HelperKind): String
    fun helperReadyText(kind: HelperKind): String
    fun upgradeNotice(job: Job, title: String): Pair<String, String>
    fun fallbackName(kind: ItemKind): String
    fun fallbackModuleName(defenseName: String): String
    fun kindLabel(kind: ItemKind): String
    fun unknownItemWithId(id: Int): String
    fun syncSuccessSummary(export: VillageExport, names: NameMap): String
    fun syncFailureSummary(reason: String): String
    fun actionBoostAdd(type: BoostType, ignored: Boolean): String
    fun actionBoostUndo(type: BoostType, nothingToUndo: Boolean): String
    fun actionHelperChangedNothing(): String
    fun actionHelperUnlinked(helperName: String, jobLabel: String?): String
    fun actionHelperLinked(helperName: String, jobLabel: String, movedFrom: String?): String
    fun actionUnknown(action: String, arg: String): String
}

object EnglishCoreStrings : CoreStrings {
    override val isChinese: Boolean = false
    override val defaultPlayerName: String = "Chief"
    override val goblinPlus: String = " + Goblin"
    override val goblinTag: String = "GOBLIN"
    override val completed: String = "Completed"
    override val idle: String = "Idle"
    override val syncFailed: String = "Sync failed — copy data and tap Sync"
    override val noData: String = "Copy village data in Clash, then tap Sync"
    override val laboratoryName: String = "Laboratory"
    override val petHouseName: String = "Pet House"
    override val buildersSummaryName: String = "Builders"
    override val buildersSection: String = "BUILDERS"
    override val labSection: String = "LAB"
    override val petsSection: String = "PETS"
    override val bitePill: String = "Bite"
    override val soupPill: String = "Soup"
    override val potionAddPill: String = "+1"
    override val finishClockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ENGLISH)

    override fun buildersLabel(busy: Int, total: Int): String = "BUILDERS $busy/$total"
    override fun syncedAgo(agoText: String): String = "synced $agoText"

    override fun formatRemaining(seconds: Long): String {
        val minutes = (seconds + 59) / 60
        val d = minutes / (24 * 60)
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${m}m"
            else -> "${m}m"
        }
    }

    override fun formatAgo(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return when {
            s < 60 -> "just now"
            s < 3600 -> "${s / 60}m ago"
            s < 2 * 86400 -> "${s / 3600}h ago"
            else -> "${s / 86400}d ago"
        }
    }

    override fun formatCooldown(seconds: Long): String {
        val s = seconds.coerceAtLeast(1)
        return if (s > 3600) "${(s + 3599) / 3600}h" else "${(s + 59) / 60}m"
    }

    override fun helperShortName(kind: HelperKind): String = kind.shortName
    override fun helperFullName(kind: HelperKind): String = kind.fullName

    override fun helperWorking(shortName: String, jobTitle: String, nextClock: String?): String =
        if (nextClock != null) "$shortName: $jobTitle · next $nextClock" else "$shortName: $jobTitle"

    override fun helperCooldown(shortName: String, cooldownText: String): String = "$shortName: $cooldownText"
    override fun helperReady(shortName: String): String = "$shortName ready"
    override fun helperReadyTitle(kind: HelperKind): String = "${kind.fullName} is ready"
    override fun helperReadyText(kind: HelperKind): String =
        if (kind == HelperKind.APPRENTICE) "Assign it to an upgrade in Clash." else "Assign it to a research in Clash."

    override fun upgradeNotice(job: Job, title: String): Pair<String, String> {
        val text = if (job.isNewBuilding) "$title is built." else "$title reached level ${job.targetLevel}."
        val heading = when {
            job.category == JobCategory.LAB && job.isGoblin -> "Goblin Researcher done: $title"
            job.category == JobCategory.LAB -> "Lab free"
            job.category == JobCategory.PET -> "Pet house free"
            job.category == JobCategory.BB_LAB -> "Star Lab free"
            job.category == JobCategory.BB_BUILDER -> "Builder Base free: $title"
            job.isGoblin -> "Goblin Builder done: $title"
            else -> "Builder free: $title"
        }
        return heading to text
    }

    override fun fallbackName(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING, ItemKind.MODULE -> "New building"
        ItemKind.TRAP -> "New trap"
        ItemKind.HERO -> "New hero"
        ItemKind.GUARDIAN -> "New guardian"
        ItemKind.TROOP -> "New squad"
        ItemKind.SPELL -> "New spell"
        ItemKind.SIEGE_MACHINE -> "New siege machine"
        ItemKind.PET -> "New pet"
    }

    override fun fallbackModuleName(defenseName: String): String = "$defenseName module"

    override fun kindLabel(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING -> "Building"
        ItemKind.MODULE -> "Crafted defense module"
        ItemKind.TRAP -> "Trap"
        ItemKind.HERO -> "Hero"
        ItemKind.GUARDIAN -> "Guardian"
        ItemKind.TROOP -> "Troop / squad"
        ItemKind.SPELL -> "Spell"
        ItemKind.SIEGE_MACHINE -> "Siege machine"
        ItemKind.PET -> "Pet"
    }

    override fun unknownItemWithId(id: Int): String = "Unknown item (#$id)"

    override fun syncSuccessSummary(export: VillageExport, names: NameMap): String = buildString {
        append("Synced")
        export.townHallLevel?.let { append(" TH$it") }
        val goblin = export.builderJobs.count { it.isGoblin }
        append(" · ${export.regularBuilderJobs.size} builder job")
        if (export.regularBuilderJobs.size != 1) append("s")
        if (goblin > 0) append(" + Goblin")
        append(" · lab: ").append(export.labJob?.let { names.label(it, this@EnglishCoreStrings) } ?: "idle")
        export.goblinLabJob?.let { append(" + Goblin: ").append(names.label(it, this@EnglishCoreStrings)) }
        append(" · pet: ").append(export.petJob?.let { names.label(it, this@EnglishCoreStrings) } ?: "idle")
        export.builderBoostRemaining?.let { append(" · builder potion ${formatRemaining(it)} left") }
        export.labBoostRemaining?.let { append(" · research potion ${formatRemaining(it)} left") }
        export.petBoostRemaining?.let { append(" · pet potion ${formatRemaining(it)} left") }
    }

    override fun syncFailureSummary(reason: String): String = "Sync failed: $reason"

    private fun boostName(type: BoostType) = when (type) {
        BoostType.BUILDER_POTION -> "Builder potion"
        BoostType.BUILDER_BITE -> "Builder Bite"
        BoostType.RESEARCH_POTION -> "Research potion"
        BoostType.PET_POTION -> "Pet potion"
        BoostType.STUDY_SOUP -> "Study Soup"
        BoostType.CLOCK_TOWER -> "Clock Tower"
    }

    override fun actionBoostAdd(type: BoostType, ignored: Boolean): String =
        "${boostName(type)} +1 h" + if (ignored) " (ignored)" else ""

    override fun actionBoostUndo(type: BoostType, nothingToUndo: Boolean): String =
        "${boostName(type)} undo" + if (nothingToUndo) " (nothing to undo)" else ""

    override fun actionHelperChangedNothing(): String = "Helper tap changed nothing"
    override fun actionHelperUnlinked(helperName: String, jobLabel: String?): String =
        "$helperName unlinked from ${jobLabel ?: "?"}"

    override fun actionHelperLinked(helperName: String, jobLabel: String, movedFrom: String?): String =
        "$helperName linked to $jobLabel" + (movedFrom?.let { " (moved from $it)" } ?: "")

    override fun actionUnknown(action: String, arg: String): String = "Unknown tap $action/$arg"
}

object ChineseCoreStrings : CoreStrings {
    override val isChinese: Boolean = true
    override val defaultPlayerName: String = "首领"
    override val goblinPlus: String = " + 哥布林"
    override val goblinTag: String = "哥布林"
    override val completed: String = "已完工"
    override val idle: String = "空闲"
    override val syncFailed: String = "同步失败 — 请在游戏内复制后点同步"
    override val noData: String = "请在游戏内导出复制村庄数据后点同步"
    override val laboratoryName: String = "实验室"
    override val petHouseName: String = "战宠小屋"
    override val buildersSummaryName: String = "建筑工人"
    override val buildersSection: String = "建筑工人"
    override val labSection: String = "实验室"
    override val petsSection: String = "战宠"
    override val bitePill: String = "大餐"
    override val soupPill: String = "浓汤"
    override val potionAddPill: String = "+1"
    override val finishClockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.SIMPLIFIED_CHINESE)

    override fun buildersLabel(busy: Int, total: Int): String = "建筑工人 $busy/$total"
    override fun syncedAgo(agoText: String): String = "同步于$agoText"

    override fun formatRemaining(seconds: Long): String {
        val minutes = (seconds + 59) / 60
        val d = minutes / (24 * 60)
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return when {
            d > 0 -> "${d}天${h}小时"
            h > 0 -> "${h}小时${m}分"
            else -> "${m}分"
        }
    }

    override fun formatAgo(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return when {
            s < 60 -> "刚刚"
            s < 3600 -> "${s / 60}分钟前"
            s < 2 * 86400 -> "${s / 3600}小时前"
            else -> "${s / 86400}天前"
        }
    }

    override fun formatCooldown(seconds: Long): String {
        val s = seconds.coerceAtLeast(1)
        return if (s > 3600) "${(s + 3599) / 3600}小时" else "${(s + 59) / 60}分"
    }

    override fun helperShortName(kind: HelperKind): String = when (kind) {
        HelperKind.APPRENTICE -> "学徒"
        HelperKind.LAB_ASSISTANT -> "实验助手"
    }

    override fun helperFullName(kind: HelperKind): String = when (kind) {
        HelperKind.APPRENTICE -> "建筑工人学徒"
        HelperKind.LAB_ASSISTANT -> "实验室助手"
    }

    override fun helperWorking(shortName: String, jobTitle: String, nextClock: String?): String =
        if (nextClock != null) "$shortName: $jobTitle · 下次 $nextClock" else "$shortName: $jobTitle"

    override fun helperCooldown(shortName: String, cooldownText: String): String = "$shortName: 冷却 $cooldownText"
    override fun helperReady(shortName: String): String = "${shortName}已就绪"
    override fun helperReadyTitle(kind: HelperKind): String = "${helperFullName(kind)}已冷却完毕"
    override fun helperReadyText(kind: HelperKind): String =
        if (kind == HelperKind.APPRENTICE) "请上线将建筑工人学徒指派到升级项目。" else "请上线将实验室助手指派到研究项目。"

    override fun upgradeNotice(job: Job, title: String): Pair<String, String> {
        val text = if (job.isNewBuilding) "$title 已建造完成。" else "$title 已升至 ${job.targetLevel} 级。"
        val heading = when {
            job.category == JobCategory.LAB && job.isGoblin -> "哥布林研究员完工：$title"
            job.category == JobCategory.LAB -> "实验室研究完成"
            job.category == JobCategory.PET -> "战宠小屋升级完成"
            job.category == JobCategory.BB_LAB -> "星空实验室研究完成"
            job.category == JobCategory.BB_BUILDER -> "夜世界建筑大师空闲：$title"
            job.isGoblin -> "哥布林建筑工完工：$title"
            else -> "建筑工人空闲：$title"
        }
        return heading to text
    }

    override fun fallbackName(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING, ItemKind.MODULE -> "新建筑"
        ItemKind.TRAP -> "新陷阱"
        ItemKind.HERO -> "新英雄"
        ItemKind.GUARDIAN -> "新守卫"
        ItemKind.TROOP -> "新兵种"
        ItemKind.SPELL -> "新法术"
        ItemKind.SIEGE_MACHINE -> "新攻城机器"
        ItemKind.PET -> "新战宠"
    }

    override fun fallbackModuleName(defenseName: String): String = "$defenseName 模块"

    override fun kindLabel(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING -> "建筑"
        ItemKind.MODULE -> "定制防御模块"
        ItemKind.TRAP -> "陷阱"
        ItemKind.HERO -> "英雄"
        ItemKind.GUARDIAN -> "守卫"
        ItemKind.TROOP -> "兵种 / 小队"
        ItemKind.SPELL -> "法术"
        ItemKind.SIEGE_MACHINE -> "攻城机器"
        ItemKind.PET -> "战宠"
    }

    override fun unknownItemWithId(id: Int): String = "未知项目 (#$id)"

    override fun syncSuccessSummary(export: VillageExport, names: NameMap): String = buildString {
        append("已同步")
        export.townHallLevel?.let { append(" ${it}本") }
        val goblin = export.builderJobs.count { it.isGoblin }
        append(" · ${export.regularBuilderJobs.size} 项建造")
        if (goblin > 0) append(" + 哥布林")
        append(" · 实验室: ").append(export.labJob?.let { names.label(it, this@ChineseCoreStrings) } ?: "空闲")
        export.goblinLabJob?.let { append(" + 哥布林: ").append(names.label(it, this@ChineseCoreStrings)) }
        append(" · 战宠: ").append(export.petJob?.let { names.label(it, this@ChineseCoreStrings) } ?: "空闲")
        export.builderBoostRemaining?.let { append(" · 工人药水剩 ${formatRemaining(it)}") }
        export.labBoostRemaining?.let { append(" · 研究药水剩 ${formatRemaining(it)}") }
        export.petBoostRemaining?.let { append(" · 战宠药水剩 ${formatRemaining(it)}") }
    }

    override fun syncFailureSummary(reason: String): String = "同步失败: $reason"

    private fun boostName(type: BoostType) = when (type) {
        BoostType.BUILDER_POTION -> "建筑工人药水"
        BoostType.BUILDER_BITE -> "建筑工人大餐"
        BoostType.RESEARCH_POTION -> "研究药水"
        BoostType.PET_POTION -> "战宠药水"
        BoostType.STUDY_SOUP -> "研究浓汤"
        BoostType.CLOCK_TOWER -> "时光钟塔"
    }

    override fun actionBoostAdd(type: BoostType, ignored: Boolean): String =
        "${boostName(type)} +1小时" + if (ignored) " (已忽略)" else ""

    override fun actionBoostUndo(type: BoostType, nothingToUndo: Boolean): String =
        "撤销${boostName(type)}" + if (nothingToUndo) " (无可撤销)" else ""

    override fun actionHelperChangedNothing(): String = "助手状态未变化"
    override fun actionHelperUnlinked(helperName: String, jobLabel: String?): String =
        "已取消指派$helperName：${jobLabel ?: "?"}"

    override fun actionHelperLinked(helperName: String, jobLabel: String, movedFrom: String?): String =
        "已将$helperName 指派给 $jobLabel" + (movedFrom?.let { "（原指派：$it）" } ?: "")

    override fun actionUnknown(action: String, arg: String): String = "未知操作 $action/$arg"
}

enum class SyncFailureCode { EMPTY_CLIPBOARD, NOT_VILLAGE, OLDER_EXPORT, PARSE_ERROR, UNKNOWN }

/** Official per-locale Clash of Clans terms extracted directly from Supercell `translations.json`. */
@Serializable
data class OfficialGameTerms(
    val town_hall: String = "Town Hall",
    val builder_hall: String = "Builder Hall",
    val laboratory: String = "Laboratory",
    val star_laboratory: String = "Star Laboratory",
    val pet_house: String = "Pet House",
    val clock_tower: String = "Clock Tower",
    val goblin: String = "Goblin",
    val helper_apprentice: String = "Builder's Apprentice",
    val helper_lab_assistant: String = "Lab Assistant",
    val helper_alchemist: String = "Alchemist",
    val helper_prospector: String = "Prospector",
    val boost_builder_potion: String = "Builder Potion",
    val boost_builder_bite: String = "Builder Bite",
    val boost_research_potion: String = "Research Potion",
    val boost_study_soup: String = "Study Soup",
    val boost_pet_potion: String = "Pet Potion",
    val boost_clock_tower: String = "Clock Tower",
    val shiny_ore: String = "Shiny Ore",
    val glowy_ore: String = "Glowy Ore",
    val starry_ore: String = "Starry Ore",
    val clan_wars: String = "Clan Wars",
    val clan_war_league: String = "Clan War League",
    val clan_games: String = "Clan Games",
    val clan_capital: String = "Clan Capital",
    val raid_medals: String = "Raid Medals",
    val capital_gold: String = "Capital Gold",
    val book_building: String = "Book of Building",
    val book_fighting: String = "Book of Fighting",
    val book_spells: String = "Book of Spells",
    val book_heroes: String = "Book of Heroes",
    val gold: String = "Gold",
    val elixir: String = "Elixir",
    val dark_elixir: String = "Dark Elixir",
    val gems: String = "Gems",
    val builder_base: String = "Builder Base",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseAll(text: String): Map<String, OfficialGameTerms> =
            runCatching { json.decodeFromString<Map<String, OfficialGameTerms>>(text) }.getOrDefault(emptyMap())
    }
}

/** Per-locale compiled runtime strings loaded from `assets/i18n/core_strings.json`. */
@Serializable
data class CoreStringBundle(
    val defaultPlayerName: String = "Chief",
    val goblinPlus: String = " + Goblin",
    val goblinTag: String = "GOBLIN",
    val completed: String = "Completed",
    val idle: String = "Idle",
    val syncFailed: String = "Copy village data in Clash, then tap Sync",
    val noData: String = "Copy village data in Clash, then tap Sync",
    val buildersSummaryName: String = "Builders",
    val newTag: String = "new",
    val bbBuildersFmt: String = "BB BUILDERS {busy}/{total}",
    val freeBadgeFmt: String = "{count} FREE",
    val updatedAtFmt: String = "Updated {clock}",
    val soonestTop3Fmt: String = "SOONEST 3 · {busy}/{total}",
    val thShortFmt: String = "TH{lvl}",
    val bhShortFmt: String = "BH{lvl}",
    val buildersFmt: String = "BUILDERS {busy}/{total}",
    val syncedAgoFmt: String = "synced {ago}",
    val dayUnit: String = "d",
    val hourUnit: String = "h",
    val minUnit: String = "m",
    val secUnit: String = "s",
    val justNow: String = "just now",
    val minAgoFmt: String = "{n}m ago",
    val hourAgoFmt: String = "{n}h ago",
    val dayAgoFmt: String = "{n}d ago",
    val helperWorkingFmt: String = "{who}: {job}",
    val helperWorkingNextFmt: String = "{who}: {job} · next {clock}",
    val helperCooldownFmt: String = "{who}: {cd}",
    val helperReadyFmt: String = "{who} ready",
    val helperReadyTitleFmt: String = "{full} is ready",
    val helperReadyBuilderText: String = "Assign it to an upgrade in Clash.",
    val helperReadyLabText: String = "Assign it to a research in Clash.",
    val noticeBuiltFmt: String = "{title} is built.",
    val noticeLeveledFmt: String = "{title} reached level {lvl}.",
    val noticeLabGoblinTitle: String = "Goblin Researcher done: {title}",
    val noticeLabTitle: String = "Lab free",
    val noticePetTitle: String = "Pet house free",
    val noticeStarLabTitle: String = "Star Lab free",
    val noticeBbBuilderTitle: String = "Builder Base free: {title}",
    val noticeGoblinBuilderTitle: String = "Goblin Builder done: {title}",
    val noticeBuilderTitle: String = "Builder free: {title}",
    val fallbackBuilding: String = "New building",
    val fallbackTrap: String = "New trap",
    val fallbackHero: String = "New hero",
    val fallbackGuardian: String = "New guardian",
    val fallbackTroop: String = "New troop",
    val fallbackSpell: String = "New spell",
    val fallbackSiege: String = "New siege machine",
    val fallbackPet: String = "New pet",
    val fallbackModuleFmt: String = "{def} module",
    val kindBuilding: String = "Building",
    val kindModule: String = "Crafted defense",
    val kindTrap: String = "Trap",
    val kindHero: String = "Hero",
    val kindGuardian: String = "Guardian",
    val kindTroop: String = "Troop",
    val kindSpell: String = "Spell",
    val kindSiege: String = "Siege machine",
    val kindPet: String = "Pet",
    val unknownItemFmt: String = "New item (#{id})",
    val syncSummaryBase: String = "Synced{th} · {jobs} · Laboratory: {lab}{goblinLab} · Pet House: {pet}",
    val syncSummaryBuilderJob: String = "{n} builder job",
    val syncSummaryBuilderJobs: String = "{n} builder jobs",
    val syncSummaryGoblinLab: String = " + Goblin: {lab}",
    val syncSummaryBoostLeft: String = " · {boost} {rem} left",
    val syncFailEmpty: String = "Clipboard is empty — copy village data in Clash first.",
    val syncFailNotVillage: String = "Clipboard does not contain Clash village data.",
    val syncFailOlder: String = "Copied data is older than your current village.",
    val syncFailParse: String = "Could not read copied village data — copy again in Clash.",
    val syncFailUnknown: String = "Could not import village data — please try again.",
    val syncUpToDate: String = "Already up to date",
    val syncUpToDateLabel: String = "{label} is already up to date",
    val syncToastAdded: String = "Added village",
    val syncToastAddedLabel: String = "Added {label}",
    val syncToastSynced: String = "Synced",
    val syncToastSyncedLabel: String = "Synced {label}",
    val syncToastBusy: String = " · {busy}/{total} busy",
    val syncToastNextDone: String = " · next done {rem}",
    val syncAccountSaved: String = " · {count} villages saved",
    val villageNumberedFmt: String = "Village {n}",
    val actionBoostAdd: String = "{boost} +1h",
    val actionBoostAddIgnored: String = "{boost} +1h (ignored)",
    val actionBoostUndo: String = "Undo {boost}",
    val actionBoostUndoEmpty: String = "Undo {boost} (empty)",
    val actionHelperUnchanged: String = "Helper unchanged",
    val actionHelperUnlinked: String = "{helper} unlinked from {job}",
    val actionHelperLinked: String = "{helper} linked to {job}",
    val actionHelperMovedFrom: String = "{helper} linked to {job} (from {prev})",
    val actionUnknown: String = "{action}/{arg}",
    val warTypeCwl: String = "CWL",
    val warTypeCwlRound: String = "CWL R{r}",
    val warTypeRegular: String = "War",
    val warAlertChipRem: String = "{war} {rem}/{tot}",
    val warAlertChipRemTime: String = "{war} {rem}/{tot} · {time}",
    val warAlertHeadPending: String = "{war} attacks pending",
    val warAlertDetailRem: String = "{clanStars}★ vs {oppStars}★ · {rem}/{tot} attacks left",
    val warAlertChipPrep: String = "{war} prep · {time}",
    val warAlertHeadPrep: String = "{war} preparation",
    val warAlertDetailPrep: String = "Battle starts in {time} ({tot} attacks)",
    val raidAlertChip: String = "Raid {used}/{tot} · {time}",
    val raidAlertHead: String = "Raid attacks left",
    val raidAlertDetail: String = "{used}/{tot} used · {time} left",
    val wasteAlertChip: String = "Boost idle {wall}",
    val wasteAlertHead: String = "Boost waste alert",
    val wasteAlertDetail: String = "{name} leaves {wall} boost idle",
    val idleBuildersChip: String = "{n} Builder free",
    val idleBuildersHead: String = "{n} builder(s) idle",
    val idleBuildersDetail: String = "Start an upgrade to keep builders busy",
    val idleLabChip: String = "Laboratory idle",
    val idleLabHead: String = "Laboratory is idle",
    val idleLabDetail: String = "Start a new research",
    val idlePetChip: String = "Pets idle",
    val idlePetHead: String = "Pet House is idle",
    val idlePetDetail: String = "Start a pet upgrade",
    val helpersReadyChip: String = "Helpers ready ({n})",
    val helpersReadyHead: String = "{n} helper(s) ready",
    val collisionChip: String = "Builders close · {gap}",
    val collisionHead: String = "Builders finish close together",
    val collisionDetail: String = "{first} & {second} finish within {gap}",
    val goldPassChip: String = "Gold Pass · {time}",
    val goldPassHead: String = "Gold Pass ending soon",
    val goldPassDetail: String = "Ends in {time} — claim rewards & spend bank",
    val traderChip: String = "Trader · {time}",
    val traderHead: String = "Trader resets soon",
    val traderDetail: String = "Resets in {time} — spend Raid Medals",
    val noticeAdvTitle: String = "{title} finishes in {dur}",
    val noticeAdvBuilt: String = "{title} is almost built.",
    val noticeAdvLevel: String = "{title} level {lvl} completes soon.",
    val noticeWasteTitle: String = "Boost alert: {title}",
    val noticeWasteText: String = "{wall} boost left idle after finish (~{saved} saved)",
    val noticeWarTitle: String = "{war}: {rem} attack(s) left",
    val noticeWarText: String = "{clanStars}★ vs {oppStars}★ · Ends in {time}",
    val noticeRaidTitle: String = "Raid Weekend: {rem} attack(s) left",
    val noticeRaidText: String = "{used}/{tot} used · Ends in {time}",
    val noticeGoldPassTitle: String = "Gold Pass ending soon",
    val noticeGoldPassText: String = "Season ends in {time}",
    val noticeTraderTitle: String = "Trader resets soon",
    val noticeTraderText: String = "Resets in {time}",
    val roleLeader: String = "Leader",
    val roleCoLeader: String = "Co-Leader",
    val roleElder: String = "Elder",
    val roleMember: String = "Member",
    val clockExact: String = "0m (exact)",
    val datePattern: String = "MMM d HH:mm",
    val finishPattern: String = "EEE d MMM HH:mm:ss",
) {
    fun fmt(template: String, vararg pairs: Pair<String, Any>): String {
        var out = template
        for ((k, v) in pairs) {
            out = out.replace("{$k}", v.toString())
        }
        return out
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseAll(text: String): Map<String, CoreStringBundle> =
            runCatching { json.decodeFromString<Map<String, CoreStringBundle>>(text) }.getOrDefault(emptyMap())
    }
}

/**
 * Core strings implementation supporting all 22 official Clash of Clans languages using exact
 * Supercell official names from [OfficialGameTerms] and compiled [CoreStringBundle] templates.
 */
class LocalizedCoreStrings(
    val language: AppLanguage,
    val locale: Locale,
    val terms: OfficialGameTerms,
    val bundle: CoreStringBundle = CoreStringBundle(),
) : CoreStrings {
    private val code = language.cocCode ?: "EN"

    override val isChinese: Boolean = language == AppLanguage.ZH_CN || language == AppLanguage.ZH_TW
    override val defaultPlayerName: String = bundle.defaultPlayerName
    override val goblinPlus: String = bundle.goblinPlus
    override val goblinTag: String = bundle.goblinTag
    override val completed: String = bundle.completed
    override val idle: String = bundle.idle
    override val syncFailed: String = bundle.syncFailed
    override val noData: String = bundle.noData
    override val laboratoryName: String = terms.laboratory
    override val petHouseName: String = terms.pet_house
    override val starLabSection: String = terms.star_laboratory
    override val buildersSummaryName: String = bundle.buildersSummaryName
    override val buildersSection: String = buildersSummaryName.uppercase(locale)
    override val labSection: String = terms.laboratory.uppercase(locale)
    override val petsSection: String = terms.pet_house.uppercase(locale)
    override val bitePill: String = terms.boost_builder_bite
    override val soupPill: String = terms.boost_study_soup
    override val potionAddPill: String = "+1"
    override val finishClockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE HH:mm", locale)
    override val newTag: String = bundle.newTag

    override fun thShort(level: Int): String = bundle.fmt(bundle.thShortFmt, "lvl" to level)
    override fun bhShort(level: Int): String = bundle.fmt(bundle.bhShortFmt, "lvl" to level)
    override fun buildersLabel(busy: Int, total: Int): String =
        bundle.fmt(bundle.buildersFmt, "busy" to busy, "total" to total)

    override fun bbBuildersLabel(busy: Int, total: Int): String =
        bundle.fmt(bundle.bbBuildersFmt, "busy" to busy, "total" to total)

    override fun freeBadge(count: Int): String = bundle.fmt(bundle.freeBadgeFmt, "count" to count)
    override fun updatedAtLabel(clock: String): String = bundle.fmt(bundle.updatedAtFmt, "clock" to clock)
    override fun soonestTop3(busy: Int, total: Int): String =
        bundle.fmt(bundle.soonestTop3Fmt, "busy" to busy, "total" to total)

    override fun syncedAgo(agoText: String): String = bundle.fmt(bundle.syncedAgoFmt, "ago" to agoText)

    override fun formatRemaining(seconds: Long): String {
        val minutes = (seconds + 59) / 60
        val d = minutes / (24 * 60)
        val h = (minutes / 60) % 24
        val m = minutes % 60
        return when {
            d > 0 -> "$d${bundle.dayUnit} $h${bundle.hourUnit}"
            h > 0 -> "$h${bundle.hourUnit} $m${bundle.minUnit}"
            else -> "$m${bundle.minUnit}"
        }
    }

    override fun formatDurationShort(seconds: Long): String {
        val totalMin = ((seconds.coerceAtLeast(1) + 59) / 60)
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "$h${bundle.hourUnit} $m${bundle.minUnit}"
            h > 0 -> "$h${bundle.hourUnit}"
            else -> "$m${bundle.minUnit}"
        }
    }

    override fun formatShortTimeLeft(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(1L)
        val totalMin = (clamped + 59L) / 60L
        val d = totalMin / (24 * 60)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        return when {
            d > 0 -> "$d${bundle.dayUnit}$h${bundle.hourUnit}"
            h > 0 && m > 0 -> "$h${bundle.hourUnit}$m${bundle.minUnit}"
            h > 0 -> "$h${bundle.hourUnit}"
            else -> "$m${bundle.minUnit}"
        }
    }

    override fun formatAgo(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return when {
            s < 60 -> bundle.justNow
            s < 3600 -> bundle.fmt(bundle.minAgoFmt, "n" to (s / 60))
            s < 2 * 86400 -> bundle.fmt(bundle.hourAgoFmt, "n" to (s / 3600))
            else -> bundle.fmt(bundle.dayAgoFmt, "n" to (s / 86400))
        }
    }

    override fun formatCooldown(seconds: Long): String {
        val s = seconds.coerceAtLeast(1)
        return if (s > 3600) "${(s + 3599) / 3600}${bundle.hourUnit}" else "${(s + 59) / 60}${bundle.minUnit}"
    }

    override fun formatCompactNumber(value: Long): String {
        val abs = abs(value)
        val sign = if (value < 0) "-" else ""
        return when (code) {
            "CN", "CNT" -> when {
                abs >= 100_000_000L -> String.format(locale, "%s%.1f億", sign, abs / 100_000_000.0)
                abs >= 10_000L -> String.format(locale, "%s%.1f萬", sign, abs / 10_000.0)
                else -> value.toString()
            }
            "JP" -> when {
                abs >= 100_000_000L -> String.format(locale, "%s%.1f億", sign, abs / 100_000_000.0)
                abs >= 10_000L -> String.format(locale, "%s%.1f万", sign, abs / 10_000.0)
                else -> value.toString()
            }
            "KR" -> when {
                abs >= 100_000_000L -> String.format(locale, "%s%.1f억", sign, abs / 100_000_000.0)
                abs >= 10_000L -> String.format(locale, "%s%.1f만", sign, abs / 10_000.0)
                else -> value.toString()
            }
            else -> when {
                abs >= 1_000_000_000L -> String.format(Locale.US, "%s%.1fB", sign, abs / 1_000_000_000.0)
                abs >= 1_000_000L -> String.format(Locale.US, "%s%.1fM", sign, abs / 1_000_000.0)
                abs >= 1_000L -> String.format(Locale.US, "%s%.1fK", sign, abs / 1_000.0)
                else -> value.toString()
            }
        }
    }

    override fun formatDateShort(epochSec: Long, zone: ZoneId): String = runCatching {
        DateTimeFormatter.ofPattern(bundle.datePattern, locale).format(Instant.ofEpochSecond(epochSec).atZone(zone))
    }.getOrElse {
        DateTimeFormatter.ofPattern("MM-dd HH:mm", locale).format(Instant.ofEpochSecond(epochSec).atZone(zone))
    }

    override fun roleLabel(role: String?): String = when (role) {
        "leader" -> bundle.roleLeader
        "coLeader" -> bundle.roleCoLeader
        "admin" -> bundle.roleElder
        "member" -> bundle.roleMember
        else -> role.orEmpty()
    }

    override fun minUnitShort(): String = bundle.minUnit
    override fun secUnitShort(): String = bundle.secUnit
    override fun clockExactLabel(): String = bundle.clockExact

    override fun helperShortName(kind: HelperKind): String = helperFullName(kind)

    override fun helperFullName(kind: HelperKind): String = when (kind) {
        HelperKind.APPRENTICE -> terms.helper_apprentice
        HelperKind.LAB_ASSISTANT -> terms.helper_lab_assistant
    }

    override fun helperName(kind: VillageHelperKind): String = when (kind) {
        VillageHelperKind.APPRENTICE -> terms.helper_apprentice
        VillageHelperKind.LAB_ASSISTANT -> terms.helper_lab_assistant
        VillageHelperKind.PROSPECTOR -> terms.helper_prospector
        VillageHelperKind.ALCHEMIST -> terms.helper_alchemist
    }

    override fun boostLabel(type: BoostType): String = when (type) {
        BoostType.BUILDER_POTION -> terms.boost_builder_potion
        BoostType.BUILDER_BITE -> terms.boost_builder_bite
        BoostType.RESEARCH_POTION -> terms.boost_research_potion
        BoostType.PET_POTION -> terms.boost_pet_potion
        BoostType.STUDY_SOUP -> terms.boost_study_soup
        BoostType.CLOCK_TOWER -> terms.boost_clock_tower
    }

    override fun boostPill(type: BoostType): String = when (type) {
        BoostType.BUILDER_BITE -> bitePill
        BoostType.STUDY_SOUP -> soupPill
        BoostType.CLOCK_TOWER -> terms.boost_clock_tower
        else -> potionAddPill
    }

    override fun helperWorking(shortName: String, jobTitle: String, nextClock: String?): String =
        if (nextClock != null) {
            bundle.fmt(bundle.helperWorkingNextFmt, "who" to shortName, "job" to jobTitle, "clock" to nextClock)
        } else {
            bundle.fmt(bundle.helperWorkingFmt, "who" to shortName, "job" to jobTitle)
        }

    override fun helperCooldown(shortName: String, cooldownText: String): String =
        bundle.fmt(bundle.helperCooldownFmt, "who" to shortName, "cd" to cooldownText)

    override fun helperReady(shortName: String): String =
        bundle.fmt(bundle.helperReadyFmt, "who" to shortName)

    override fun helperReadyTitle(kind: HelperKind): String =
        bundle.fmt(bundle.helperReadyTitleFmt, "full" to helperFullName(kind))

    override fun helperReadyText(kind: HelperKind): String =
        if (kind == HelperKind.APPRENTICE) bundle.helperReadyBuilderText else bundle.helperReadyLabText

    override fun upgradeNotice(job: Job, title: String): Pair<String, String> {
        val text = if (job.isNewBuilding) {
            bundle.fmt(bundle.noticeBuiltFmt, "title" to title)
        } else {
            bundle.fmt(bundle.noticeLeveledFmt, "title" to title, "lvl" to job.targetLevel)
        }
        val heading = when {
            job.category == JobCategory.LAB && job.isGoblin -> bundle.fmt(bundle.noticeLabGoblinTitle, "title" to title)
            job.category == JobCategory.LAB -> bundle.noticeLabTitle
            job.category == JobCategory.PET -> bundle.noticePetTitle
            job.category == JobCategory.BB_LAB -> bundle.noticeStarLabTitle
            job.category == JobCategory.BB_BUILDER -> bundle.fmt(bundle.noticeBbBuilderTitle, "title" to title)
            job.isGoblin -> bundle.fmt(bundle.noticeGoblinBuilderTitle, "title" to title)
            else -> bundle.fmt(bundle.noticeBuilderTitle, "title" to title)
        }
        return heading to text
    }

    override fun fallbackName(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING, ItemKind.MODULE -> bundle.fallbackBuilding
        ItemKind.TRAP -> bundle.fallbackTrap
        ItemKind.HERO -> bundle.fallbackHero
        ItemKind.GUARDIAN -> bundle.fallbackGuardian
        ItemKind.TROOP -> bundle.fallbackTroop
        ItemKind.SPELL -> bundle.fallbackSpell
        ItemKind.SIEGE_MACHINE -> bundle.fallbackSiege
        ItemKind.PET -> bundle.fallbackPet
    }

    override fun fallbackModuleName(defenseName: String): String =
        bundle.fmt(bundle.fallbackModuleFmt, "def" to defenseName)

    override fun kindLabel(kind: ItemKind): String = when (kind) {
        ItemKind.BUILDING -> bundle.kindBuilding
        ItemKind.MODULE -> bundle.kindModule
        ItemKind.TRAP -> bundle.kindTrap
        ItemKind.HERO -> bundle.kindHero
        ItemKind.GUARDIAN -> bundle.kindGuardian
        ItemKind.TROOP -> bundle.kindTroop
        ItemKind.SPELL -> bundle.kindSpell
        ItemKind.SIEGE_MACHINE -> bundle.kindSiege
        ItemKind.PET -> bundle.kindPet
    }

    override fun unknownItemWithId(id: Int): String = bundle.fmt(bundle.unknownItemFmt, "id" to id)

    override fun syncSuccessSummary(export: VillageExport, names: NameMap): String {
        val thPart = export.townHallLevel?.let { " ${thShort(it)}" }.orEmpty()
        val regularCount = export.regularBuilderJobs.size
        val jobsTpl = if (regularCount == 1) bundle.syncSummaryBuilderJob else bundle.syncSummaryBuilderJobs
        val jobsPart = bundle.fmt(jobsTpl, "n" to regularCount) +
            if (export.builderJobs.any { it.isGoblin }) goblinPlus else ""
        val labPart = export.labJob?.let { names.label(it, this) } ?: idle
        val goblinLabPart = export.goblinLabJob?.let {
            bundle.fmt(bundle.syncSummaryGoblinLab, "lab" to names.label(it, this))
        }.orEmpty()
        val petPart = export.petJob?.let { names.label(it, this) } ?: idle
        val base = bundle.fmt(
            bundle.syncSummaryBase,
            "th" to thPart,
            "jobs" to jobsPart,
            "lab" to labPart,
            "goblinLab" to goblinLabPart,
            "pet" to petPart,
        )
        return buildString {
            append(base)
            export.builderBoostRemaining?.let {
                append(bundle.fmt(bundle.syncSummaryBoostLeft, "boost" to terms.boost_builder_potion, "rem" to formatRemaining(it)))
            }
            export.labBoostRemaining?.let {
                append(bundle.fmt(bundle.syncSummaryBoostLeft, "boost" to terms.boost_research_potion, "rem" to formatRemaining(it)))
            }
            export.petBoostRemaining?.let {
                append(bundle.fmt(bundle.syncSummaryBoostLeft, "boost" to terms.boost_pet_potion, "rem" to formatRemaining(it)))
            }
        }
    }

    override fun syncFailureSummary(reason: String): String = noData

    override fun syncFailureCodeMessage(code: SyncFailureCode): String = when (code) {
        SyncFailureCode.EMPTY_CLIPBOARD -> bundle.syncFailEmpty
        SyncFailureCode.NOT_VILLAGE -> bundle.syncFailNotVillage
        SyncFailureCode.OLDER_EXPORT -> bundle.syncFailOlder
        SyncFailureCode.PARSE_ERROR -> bundle.syncFailParse
        SyncFailureCode.UNKNOWN -> bundle.syncFailUnknown
    }

    override fun syncUpToDateDescribe(tag: String): String = bundle.syncUpToDate
    override fun syncUpToDateToast(label: String?): String =
        if (label != null) bundle.fmt(bundle.syncUpToDateLabel, "label" to label) else bundle.syncUpToDate

    override fun syncToastHeader(label: String?, isNewAccount: Boolean): String = when {
        isNewAccount && label != null -> bundle.fmt(bundle.syncToastAddedLabel, "label" to label)
        isNewAccount -> bundle.syncToastAdded
        label != null -> bundle.fmt(bundle.syncToastSyncedLabel, "label" to label)
        else -> bundle.syncToastSynced
    }

    override fun syncToastBusyNext(busy: Int, total: Int, nextRem: String?): String = buildString {
        append(bundle.fmt(bundle.syncToastBusy, "busy" to busy, "total" to total))
        if (nextRem != null) {
            append(bundle.fmt(bundle.syncToastNextDone, "rem" to nextRem))
        }
    }

    override fun syncAccountSavedExtra(count: Int): String =
        bundle.fmt(bundle.syncAccountSaved, "count" to count)

    override fun villageNumbered(n: Int): String = bundle.fmt(bundle.villageNumberedFmt, "n" to n)

    override fun actionBoostAdd(type: BoostType, ignored: Boolean): String = bundle.fmt(
        if (ignored) bundle.actionBoostAddIgnored else bundle.actionBoostAdd,
        "boost" to boostLabel(type),
    )

    override fun actionBoostUndo(type: BoostType, nothingToUndo: Boolean): String = bundle.fmt(
        if (nothingToUndo) bundle.actionBoostUndoEmpty else bundle.actionBoostUndo,
        "boost" to boostLabel(type),
    )

    override fun actionHelperChangedNothing(): String = bundle.actionHelperUnchanged
    override fun actionHelperUnlinked(helperName: String, jobLabel: String?): String =
        bundle.fmt(bundle.actionHelperUnlinked, "helper" to helperName, "job" to (jobLabel ?: "?"))

    override fun actionHelperLinked(helperName: String, jobLabel: String, movedFrom: String?): String =
        if (movedFrom != null) {
            bundle.fmt(bundle.actionHelperMovedFrom, "helper" to helperName, "job" to jobLabel, "prev" to movedFrom)
        } else {
            bundle.fmt(bundle.actionHelperLinked, "helper" to helperName, "job" to jobLabel)
        }

    override fun actionUnknown(action: String, arg: String): String =
        bundle.fmt(bundle.actionUnknown, "action" to action, "arg" to arg)

    override fun warTypeShort(isCwl: Boolean, round: Int?): String = when {
        isCwl && round != null -> bundle.fmt(bundle.warTypeCwlRound, "r" to round)
        isCwl -> bundle.warTypeCwl
        else -> bundle.warTypeRegular
    }

    override fun warAlertChip(war: String, rem: Int, tot: Int, time: String?): String = if (time != null) {
        bundle.fmt(bundle.warAlertChipRemTime, "war" to war, "rem" to rem, "tot" to tot, "time" to time)
    } else {
        bundle.fmt(bundle.warAlertChipRem, "war" to war, "rem" to rem, "tot" to tot)
    }

    override fun warAlertHeadPending(war: String): String = bundle.fmt(bundle.warAlertHeadPending, "war" to war)
    override fun warAlertDetailRem(clanStars: Int, oppStars: Int, rem: Int, tot: Int): String =
        bundle.fmt(bundle.warAlertDetailRem, "clanStars" to clanStars, "oppStars" to oppStars, "rem" to rem, "tot" to tot)

    override fun warAlertChipPrep(war: String, time: String): String =
        bundle.fmt(bundle.warAlertChipPrep, "war" to war, "time" to time)

    override fun warAlertHeadPrep(war: String): String = bundle.fmt(bundle.warAlertHeadPrep, "war" to war)
    override fun warAlertDetailPrep(time: String, tot: Int): String =
        bundle.fmt(bundle.warAlertDetailPrep, "time" to time, "tot" to tot)

    override fun raidAlertChip(used: Int, tot: Int, time: String): String =
        bundle.fmt(bundle.raidAlertChip, "used" to used, "tot" to tot, "time" to time)

    override fun raidAlertHead(): String = bundle.raidAlertHead
    override fun raidAlertDetail(used: Int, tot: Int, time: String): String =
        bundle.fmt(bundle.raidAlertDetail, "used" to used, "tot" to tot, "time" to time)

    override fun wasteAlertChip(wall: String): String = bundle.fmt(bundle.wasteAlertChip, "wall" to wall)
    override fun wasteAlertHead(): String = bundle.wasteAlertHead
    override fun wasteAlertDetail(name: String, wall: String): String =
        bundle.fmt(bundle.wasteAlertDetail, "name" to name, "wall" to wall)

    override fun idleBuildersChip(n: Int): String = bundle.fmt(bundle.idleBuildersChip, "n" to n)
    override fun idleBuildersHead(n: Int): String = bundle.fmt(bundle.idleBuildersHead, "n" to n)
    override fun idleBuildersDetail(): String = bundle.idleBuildersDetail
    override fun idleLabChip(): String = bundle.idleLabChip
    override fun idleLabHead(): String = bundle.idleLabHead
    override fun idleLabDetail(): String = bundle.idleLabDetail
    override fun idlePetChip(): String = bundle.idlePetChip
    override fun idlePetHead(): String = bundle.idlePetHead
    override fun idlePetDetail(): String = bundle.idlePetDetail
    override fun helpersReadyChip(n: Int): String = bundle.fmt(bundle.helpersReadyChip, "n" to n)
    override fun helpersReadyHead(n: Int): String = bundle.fmt(bundle.helpersReadyHead, "n" to n)
    override fun collisionChip(gap: String): String = bundle.fmt(bundle.collisionChip, "gap" to gap)
    override fun collisionHead(): String = bundle.collisionHead
    override fun collisionDetail(first: String, second: String, gap: String): String =
        bundle.fmt(bundle.collisionDetail, "first" to first, "second" to second, "gap" to gap)

    override fun goldPassChip(time: String): String = bundle.fmt(bundle.goldPassChip, "time" to time)
    override fun goldPassHead(): String = bundle.goldPassHead
    override fun goldPassDetail(time: String): String = bundle.fmt(bundle.goldPassDetail, "time" to time)
    override fun traderChip(time: String): String = bundle.fmt(bundle.traderChip, "time" to time)
    override fun traderHead(): String = bundle.traderHead
    override fun traderDetail(time: String): String = bundle.fmt(bundle.traderDetail, "time" to time)

    override fun noticeAdvTitle(title: String, dur: String): String =
        bundle.fmt(bundle.noticeAdvTitle, "title" to title, "dur" to dur)

    override fun noticeAdvBody(title: String, isNew: Boolean, targetLevel: Int): String = if (isNew) {
        bundle.fmt(bundle.noticeAdvBuilt, "title" to title)
    } else {
        bundle.fmt(bundle.noticeAdvLevel, "title" to title, "lvl" to targetLevel)
    }

    override fun noticeWasteTitle(title: String): String = bundle.fmt(bundle.noticeWasteTitle, "title" to title)
    override fun noticeWasteText(wall: String, saved: String): String =
        bundle.fmt(bundle.noticeWasteText, "wall" to wall, "saved" to saved)

    override fun noticeWarTitle(war: String, rem: Int): String =
        bundle.fmt(bundle.noticeWarTitle, "war" to war, "rem" to rem)

    override fun noticeWarText(clanStars: Int, oppStars: Int, time: String): String =
        bundle.fmt(bundle.noticeWarText, "clanStars" to clanStars, "oppStars" to oppStars, "time" to time)

    override fun noticeRaidTitle(rem: Int): String = bundle.fmt(bundle.noticeRaidTitle, "rem" to rem)
    override fun noticeRaidText(used: Int, tot: Int, time: String): String =
        bundle.fmt(bundle.noticeRaidText, "used" to used, "tot" to tot, "time" to time)

    override fun noticeGoldPassTitle(): String = bundle.noticeGoldPassTitle
    override fun noticeGoldPassText(time: String): String = bundle.fmt(bundle.noticeGoldPassText, "time" to time)
    override fun noticeTraderTitle(): String = bundle.noticeTraderTitle
    override fun noticeTraderText(time: String): String = bundle.fmt(bundle.noticeTraderText, "time" to time)
    override fun shortActionCta(): String = "›"
}
