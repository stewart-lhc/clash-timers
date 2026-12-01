package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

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
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseAll(text: String): Map<String, OfficialGameTerms> =
            runCatching { json.decodeFromString<Map<String, OfficialGameTerms>>(text) }.getOrDefault(emptyMap())
    }
}

/**
 * Core strings implementation supporting all 22 official Clash of Clans languages using exact
 * Supercell official names from [OfficialGameTerms] and concise locale formatting.
 */
class LocalizedCoreStrings(
    val language: AppLanguage,
    val locale: Locale,
    val terms: OfficialGameTerms,
) : CoreStrings {
    private val code = language.cocCode ?: "EN"

    override val isChinese: Boolean = language == AppLanguage.ZH_CN || language == AppLanguage.ZH_TW
    override val defaultPlayerName: String = when (code) {
        "CN" -> "首领"
        "CNT" -> "首領"
        "JP" -> "チーフ"
        "KR" -> "대장님"
        "DE" -> "Anführer"
        "FR" -> "Chef"
        "ES" -> "Jefe"
        "IT" -> "Capo"
        "PT" -> "Chefe"
        "RU" -> "Вождь"
        "TR" -> "Şef"
        else -> "Chief"
    }
    override val goblinPlus: String = " + ${terms.goblin}"
    override val goblinTag: String = terms.goblin.uppercase(locale)
    override val completed: String = when (code) {
        "CNT" -> "已完成"
        "JP" -> "完了"
        "KR" -> "완료"
        "DE" -> "Fertig"
        "FR" -> "Terminé"
        "ES" -> "Completado"
        "IT" -> "Completato"
        "PT" -> "Concluído"
        "RU" -> "Готово"
        "TR" -> "Tamamlandı"
        "AR" -> "مكتمل"
        "VI" -> "Xong"
        "TH" -> "เสร็จแล้ว"
        else -> "Completed"
    }
    override val idle: String = when (code) {
        "CNT" -> "閒置"
        "JP" -> "空き"
        "KR" -> "대기"
        "DE" -> "Frei"
        "FR" -> "Libre"
        "ES" -> "Libre"
        "IT" -> "Libero"
        "PT" -> "Livre"
        "RU" -> "Свободно"
        "TR" -> "Boşta"
        "AR" -> "متاح"
        "VI" -> "Rảnh"
        "TH" -> "ว่าง"
        else -> "Idle"
    }
    override val syncFailed: String = when (code) {
        "CNT" -> "同步失敗 — 請在遊戲內複製後點同步"
        "JP" -> "同期失敗 — ゲーム内でコピーして同期をタップ"
        "KR" -> "동기화 실패 — 복사 후 동기화를 탭하세요"
        else -> "Sync failed — copy in Clash and tap Sync"
    }
    override val noData: String = when (code) {
        "CNT" -> "請在遊戲內匯出複製村莊資料後點同步"
        "JP" -> "クラクラで村データをコピーして同期をタップ"
        "KR" -> "클래시에서 마을 데이터 복사 후 동기화를 탭하세요"
        else -> "Copy village data in Clash, then tap Sync"
    }
    override val laboratoryName: String = terms.laboratory
    override val petHouseName: String = terms.pet_house
    override val starLabSection: String = terms.star_laboratory
    override val buildersSummaryName: String = when (code) {
        "CNT" -> "建築工人"
        "JP" -> "大工"
        "KR" -> "장인"
        "DE" -> "Bauarbeiter"
        "FR" -> "Ouvriers"
        "ES" -> "Constructores"
        "IT" -> "Costruttori"
        "PT" -> "Construtores"
        "RU" -> "Строители"
        "TR" -> "İnşaatçılar"
        else -> "Builders"
    }
    override val buildersSection: String = buildersSummaryName.uppercase(locale)
    override val labSection: String = terms.laboratory.uppercase(locale)
    override val petsSection: String = terms.pet_house.uppercase(locale)
    override val bitePill: String = terms.boost_builder_bite
    override val soupPill: String = terms.boost_study_soup
    override val potionAddPill: String = "+1"
    override val finishClockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE HH:mm", locale)

    override val newTag: String = when (code) {
        "CNT", "CN" -> "新"
        "JP" -> "新"
        "KR" -> "신규"
        "DE" -> "Neu"
        "FR" -> "Nouveau"
        "ES" -> "Nuevo"
        "RU" -> "Новое"
        else -> "new"
    }

    override fun thShort(level: Int): String = if (isChinese) "${level}本" else "TH$level"
    override fun bhShort(level: Int): String = if (isChinese) "${level}夜" else "BH$level"
    override fun buildersLabel(busy: Int, total: Int): String = "$buildersSection $busy/$total"
    override fun bbBuildersLabel(busy: Int, total: Int): String =
        if (code == "CNT") "建築大師工人 $busy/$total" else "${terms.builder_hall} $busy/$total"

    override fun freeBadge(count: Int): String = "$count ${idle.uppercase(locale)}"
    override fun updatedAtLabel(clock: String): String = when (code) {
        "CNT" -> "更新於 $clock"
        "JP" -> "更新 $clock"
        "KR" -> "업데이트 $clock"
        "DE" -> "Aktualisiert $clock"
        "FR" -> "Mis à jour $clock"
        "ES" -> "Actualizado $clock"
        "RU" -> "Обновлено $clock"
        else -> "Updated $clock"
    }

    override fun soonestTop3(busy: Int, total: Int): String = when (code) {
        "CNT" -> "即將完成 Top3 · $busy/$total"
        "JP" -> "間もなく完了 Top3 · $busy/$total"
        "KR" -> "완료 임박 Top3 · $busy/$total"
        else -> "TOP 3 · $busy/$total"
    }

    override fun syncedAgo(agoText: String): String = when (code) {
        "CNT" -> "同步於$agoText"
        "JP" -> "$agoText に同期"
        "KR" -> "동기화: $agoText"
        else -> "synced $agoText"
    }

    override fun formatRemaining(seconds: Long): String {
        val minutes = (seconds + 59) / 60
        val d = minutes / (24 * 60)
        val h = (minutes / 60) % 24
        val m = minutes % 60
        if (code == "CNT") {
            return when {
                d > 0 -> "${d}天${h}小時"
                h > 0 -> "${h}小時${m}分"
                else -> "${m}分"
            }
        }
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${m}m"
            else -> "${m}m"
        }
    }

    override fun formatAgo(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        if (code == "CNT") {
            return when {
                s < 60 -> "剛剛"
                s < 3600 -> "${s / 60}分鐘前"
                s < 2 * 86400 -> "${s / 3600}小時前"
                else -> "${s / 86400}天前"
            }
        }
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

    override fun helperWorking(shortName: String, jobTitle: String, nextClock: String?): String =
        if (nextClock != null) "$shortName: $jobTitle · $nextClock" else "$shortName: $jobTitle"

    override fun helperCooldown(shortName: String, cooldownText: String): String = "$shortName: $cooldownText"
    override fun helperReady(shortName: String): String = "$shortName ($idle)"
    override fun helperReadyTitle(kind: HelperKind): String = "${helperFullName(kind)} · $idle"
    override fun helperReadyText(kind: HelperKind): String = terms.town_hall

    override fun upgradeNotice(job: Job, title: String): Pair<String, String> {
        val heading = when {
            job.category == JobCategory.LAB -> "${terms.laboratory}: $title"
            job.category == JobCategory.PET -> "${terms.pet_house}: $title"
            job.category == JobCategory.BB_LAB -> "${terms.star_laboratory}: $title"
            job.category == JobCategory.BB_BUILDER -> "${terms.builder_hall}: $title"
            else -> "${buildersSummaryName}: $title"
        }
        val text = if (job.isNewBuilding) "$title · $completed" else "$title → Lv.${job.targetLevel} · $completed"
        return heading to text
    }

    override fun fallbackName(kind: ItemKind): String = EnglishCoreStrings.fallbackName(kind)
    override fun fallbackModuleName(defenseName: String): String = "$defenseName (+)"
    override fun kindLabel(kind: ItemKind): String = EnglishCoreStrings.kindLabel(kind)
    override fun unknownItemWithId(id: Int): String = "#$id"

    override fun syncSuccessSummary(export: VillageExport, names: NameMap): String =
        EnglishCoreStrings.syncSuccessSummary(export, names)

    override fun syncFailureSummary(reason: String): String = "$syncFailed: $reason"

    override fun actionBoostAdd(type: BoostType, ignored: Boolean): String =
        "${boostLabel(type)} +1h" + if (ignored) " (ignored)" else ""

    override fun actionBoostUndo(type: BoostType, nothingToUndo: Boolean): String =
        "${boostLabel(type)} undo" + if (nothingToUndo) " (empty)" else ""

    override fun actionHelperChangedNothing(): String = "Helper unchanged"
    override fun actionHelperUnlinked(helperName: String, jobLabel: String?): String =
        "$helperName - ${jobLabel ?: "?"}"

    override fun actionHelperLinked(helperName: String, jobLabel: String, movedFrom: String?): String =
        "$helperName -> $jobLabel"

    override fun actionUnknown(action: String, arg: String): String = "$action/$arg"
}
