package com.kuswa.clashtimer.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/**
 * When a job counts as finished. The widget rows, the notifications and the alarms all use this.
 *
 * A job with [GRACE_SEC] seconds or less left is already finished. So a redraw that lands just
 * before the finish (an alarm delivered early, or `now` truncated to whole seconds) draws
 * "Completed ✓", not a chronometer that would tick past zero into negative numbers.
 */
object Finish {
    const val GRACE_SEC = 2L

    fun isDone(finishAt: Long, now: Long): Boolean = finishAt - now <= GRACE_SEC
}

/**
 * Everything the widget shows. Built without Android so it
 * can be unit tested; the RemoteViews renderer only maps it onto views.
 */
data class WidgetModel(
    val hasData: Boolean,
    val playerName: String,
    val townHall: Int?,
    /** Running regular builder jobs (the Goblin is not counted). */
    val buildersBusy: Int,
    val buildersTotal: Int,
    /** The event Goblin Builder's job is still running: header shows `+ Goblin`. */
    val goblinWorking: Boolean,
    val bite: BoostPill,
    val builderPotion: BoostPill,
    val researchPotion: BoostPill,
    val petPotion: BoostPill,
    /** Study Soup: one button on the LAB line; its window speeds up the lab, the Goblin Researcher and the pets. */
    val studySoup: BoostPill,
    /** One row per builder job (finished ones say Completed); free builders get no rows. */
    val builderRows: List<WidgetRow>,
    /** The laboratory's own research (or `Idle`). */
    val labRow: WidgetRow,
    val petRow: WidgetRow,
    /** Footer lines on the left: one per helper (or the sync-failed message). */
    val footerLeft: List<FooterPart>,
    /** `synced 14m ago`, right side of the footer. */
    val footerRight: String,
    val syncFailed: Boolean,
    /**
     * Next time (epoch s) something other than a countdown's own ticking changes: a job finishing,
     * a potion/helper window edge (progress bars), a pill's minutes, the footer's sync age.
     */
    val nextChangeAt: Long?,
    /** The event Goblin Researcher's research while it runs (GOBLIN row under the lab row); null when done. */
    val labGoblinRow: WidgetRow? = null,
    val strings: CoreStrings = EnglishCoreStrings,
    /** Full status for all 4 village helpers (Apprentice, Lab Assistant, Prospector, Alchemist). */
    val allHelperStatuses: List<AllHelperStatus> = emptyList(),
    val villageScope: VillageScope = VillageScope.MIXED,
    val builderHall: Int? = null,
    val bbBuildersBusy: Int = 0,
    val bbBuildersTotal: Int = 1,
    val clockTower: BoostPill = BoostPill(BoostType.CLOCK_TOWER, null),
    val clockTowerCooldownLeft: Long? = null,
    val bbBuilderRows: List<WidgetRow> = emptyList(),
    val bbLabRow: WidgetRow = WidgetModelBuilder.idleRow("Star Laboratory", WidgetModelBuilder.STAR_LABORATORY),
    val timeOffsetSec: Long = 0L,
    val exportedAt: Long? = null,
    val accountTag: String? = null,
    val hasLaboratory: Boolean = true,
    val hasPetHouse: Boolean = true,
    val hasBuilderBase: Boolean = false,
    val hasStarLaboratory: Boolean = true,
    val hasClockTower: Boolean = false,
) {
    val buildersLabel: String get() = strings.buildersLabel(buildersBusy, buildersTotal)
    val idleBuildersCount: Int get() = (buildersTotal - buildersBusy).coerceAtLeast(0)
    val bbBuildersLabel: String get() = strings.bbBuildersLabel(bbBuildersBusy, bbBuildersTotal)
    val title: String
        get() = when {
            villageScope == VillageScope.BUILDER_BASE && builderHall != null -> "$playerName BH$builderHall"
            else -> townHall?.let { "$playerName TH$it" } ?: playerName
        }
    /** The LAB section: own research first, then the Goblin Researcher's. */
    val labRows: List<WidgetRow> get() = listOfNotNull(labRow, labGoblinRow)
    val allRows: List<WidgetRow>
        get() {
            val home = buildList {
                addAll(builderRows)
                if (hasLaboratory) addAll(labRows)
                if (hasPetHouse) add(petRow)
            }
            val bb = if (hasBuilderBase) buildList {
                addAll(bbBuilderRows)
                if (hasStarLaboratory) add(bbLabRow)
            } else emptyList()
            return when (villageScope) {
                VillageScope.HOME -> home
                VillageScope.BUILDER_BASE -> bb
                VillageScope.MIXED -> home + bb
            }
        }
    /** Soonest up to 3 running upgrades (used by Compact Top 3 widget theme). */
    val top3Rows: List<WidgetRow>
        get() = allRows.filter { it.kind == RowKind.RUNNING }
            .sortedBy { it.finishAt ?: Long.MAX_VALUE }
            .take(3)
            .ifEmpty { listOf(summaryRows.first) }

    /**
     * The one-line-per-section layout for very small widgets: the next builder job to finish (or, if
     * none runs, the first finished one / "Builders idle"), the next lab job to finish, and the pet row.
     */
    val summaryRows: Triple<WidgetRow, WidgetRow, WidgetRow>
        get() = Triple(
            builderRows.firstOrNull { it.kind == RowKind.RUNNING } ?: builderRows.firstOrNull()
                ?: WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings),
            labRows.filter { it.kind == RowKind.RUNNING }.minByOrNull { it.finishAt ?: Long.MAX_VALUE } ?: labRow,
            petRow,
        )
}

/** A potion/snack button on a section line: `Bite` / `+1` when idle, minutes left when running. */
data class BoostPill(
    val type: BoostType,
    val secondsLeft: Long?,
    /** A boost of this type is running or queued, so the small `−` (undo) is shown. */
    val canUndo: Boolean = secondsLeft != null,
    val strings: CoreStrings = EnglishCoreStrings,
) {
    val active: Boolean get() = secondsLeft != null
    val text: String
        get() = secondsLeft?.let(WidgetModelBuilder::formatPill) ?: when (type) {
            BoostType.BUILDER_BITE -> strings.bitePill
            BoostType.STUDY_SOUP -> strings.soupPill
            BoostType.CLOCK_TOWER -> if (strings.isChinese) "钟塔" else strings.boostLabel(BoostType.CLOCK_TOWER)
            else -> strings.potionAddPill
        }
}

enum class FooterTone { NORMAL, IDLE, ERROR }

/** One footer line. [check] = draw a ✓ after the text (the widget font has no ✓ glyph, so it's a drawable). */
data class FooterPart(val text: String, val tone: FooterTone = FooterTone.NORMAL, val check: Boolean = false)

enum class RowKind { RUNNING, COMPLETED, IDLE }

/** How a running row shows when it finishes (setting; plan 1.1 §5.2). */
enum class CountdownStyle {
    /** `10:57:12` ticking (or `1d 20h` without the live countdown). Default. */
    TIME_LEFT,
    /** `Thu 18:36`. */
    FINISH_TIME,
    /** `1d 4h · Thu 18:36`, no seconds. */
    BOTH,
}

/** The small button at the right of a row. */
enum class RowButton {
    /** Space kept, nothing drawn (pets, finished rows). */
    NONE,
    /** Green `+`: link the helper here. */
    LINK,
    /** Gold badge: the Builder's Apprentice works on this job. */
    APPRENTICE,
    /** Gold badge: the Lab Assistant works on this job. */
    LAB_ASSISTANT,
}

data class WidgetRow(
    val kind: RowKind,
    /** `Inferno Tower`, `Cake-A-Pult Damage`, `Laboratory`. */
    val name: String,
    /** Shown after the arrow, e.g. `12`; `(new)` without an arrow for a building under construction. */
    val levelText: String?,
    val showArrow: Boolean,
    /** Icon files to try in order: `assets/icons/<id>.webp` (or `.png`). */
    val iconIds: List<Int>,
    /** Placeholder when no icon file exists, e.g. `IT`. */
    val initials: String,
    val finishAt: Long?,
    /** Wall-clock seconds until [finishAt] at build time. */
    val remaining: Long,
    /** 0..1, how much of the full upgrade is done. */
    val progress: Float,
    val button: RowButton,
    val goblin: Boolean = false,
    val jobKey: String? = null,
    /** Drawn when none of [iconIds] has an icon file (bundled or added by the player). */
    val fallbackIcon: FallbackIcon = FallbackIcon.BUILDING,
    /** The item's `data` ID when it has no real name; shown in the app's diagnostics, never on the widget. */
    val unknownId: Int? = null,
    /** Local finish day and time, `Thu 18:36`, for the "Finish time" display setting. */
    val finishClock: String? = null,
    val strings: CoreStrings = EnglishCoreStrings,
    /** True when export marks this upgrade with `helper_recurrent: true`. */
    val helperRecurrent: Boolean = false,
    /** Non-null when an active/queued potion or snack extends past this job's completion. */
    val wasteWarning: BoostWasteInfo? = null,
) {
    /** `Inferno Tower → 12`, `Super Wizard Tower (new)`. */
    val label: String
        get() = when {
            levelText == null -> name
            showArrow -> "$name → $levelText"
            else -> "$name $levelText"
        }

    /** Text when the per-second countdown is off (or for previews): `1d 20h`, `Completed`, `Idle`. */
    val staticStatus: String
        get() = when (kind) {
            RowKind.RUNNING -> strings.formatRemaining(remaining)
            RowKind.COMPLETED -> strings.completed
            RowKind.IDLE -> strings.idle
        }

    /**
     * Static status in a [style]: `1d 4h` (time left), `Thu 18:36` (finish time) or
     * `1d 4h · Thu 18:36` (both, no seconds). Finished and idle rows always say `Completed` / `Idle`.
     */
    fun statusText(style: CountdownStyle): String {
        if (kind != RowKind.RUNNING || finishClock == null) return staticStatus
        return when (style) {
            CountdownStyle.TIME_LEFT -> staticStatus
            CountdownStyle.FINISH_TIME -> finishClock
            CountdownStyle.BOTH -> "$staticStatus · $finishClock"
        }
    }
}

object WidgetModelBuilder {
    const val COMPLETED = "Completed"
    const val IDLE = "Idle"
    const val SYNC_FAILED = "Sync failed — copy data and tap Sync"
    const val NO_DATA = "Copy village data in Clash, then tap Sync"

    fun build(
        state: AppState,
        settings: AppSettings,
        names: NameMap,
        times: UpgradeTimes,
        now: Long,
        /** For clock times on the widget (helper `next 20:49`, finish times). */
        zone: ZoneId = ZoneId.systemDefault(),
        strings: CoreStrings = EnglishCoreStrings,
    ): WidgetModel {
        val calNow = TimeCalibration.effectiveNow(now, state.timeOffsetSec)
        val export = state.export
        val pills = { type: BoostType ->
            BoostPill(type, boostLeft(state.boosts, type, calNow), state.boosts.any { it.type == type && it.end > calNow }, strings)
        }
        if (export == null) {
            return WidgetModel(
                hasData = false, playerName = settings.displayName(strings), townHall = null,
                buildersBusy = 0, buildersTotal = settings.totalBuilders(null), goblinWorking = false,
                bite = pills(BoostType.BUILDER_BITE), builderPotion = pills(BoostType.BUILDER_POTION),
                researchPotion = pills(BoostType.RESEARCH_POTION), petPotion = pills(BoostType.PET_POTION),
                studySoup = pills(BoostType.STUDY_SOUP),
                builderRows = emptyList(),
                labRow = idleRow(strings.laboratoryName, LABORATORY, strings),
                petRow = idleRow(strings.petHouseName, PET_HOUSE, strings),
                footerLeft = if (state.syncFailed) listOf(FooterPart(strings.syncFailed, FooterTone.ERROR)) else emptyList(),
                footerRight = "", syncFailed = state.syncFailed, nextChangeAt = null,
                strings = strings,
                villageScope = settings.villageScope,
                timeOffsetSec = state.timeOffsetSec,
                hasLaboratory = false,
                hasPetHouse = false,
                hasBuilderBase = false,
                hasStarLaboratory = false,
                hasClockTower = false,
            )
        }

        val engine = TimerEngine(settings.boosts)
        val at = maxOf(calNow, export.timestamp) // the engine starts at T0
        val allExportJobs = export.jobs + export.bbJobs
        val timings = allExportJobs.map { it to engine.finishTime(it, export, state.links, state.boosts) }
        val finish = timings.toMap().mapKeys { it.key.key }
        fun running(job: Job) = !Finish.isDone(finish.getValue(job.key), calNow)
        val canLinkApprentice = VillageUnlocks.canLinkApprentice(export)
        val canLinkLabAssistant = VillageUnlocks.canLinkLabAssistant(export)

        fun row(job: Job): WidgetRow {
            val finishAt = finish.getValue(job.key)
            val done = Finish.isDone(finishAt, calNow)
            val workLeft = if (done) 0L else engine.remainingAt(job, export, state.links, state.boosts, at)
            val full = times.fullTime(job)?.takeIf { it >= job.remainingAtT0 }
                ?: maxOf(state.firstRemaining[job.key] ?: 0L, job.remainingAtT0)
            val title = names.title(job, strings)
            val activeHelperSession = !done && job.isHelperSessionActiveAt(export.timestamp, calNow)
            val button = when {
                done -> RowButton.NONE
                job.category == JobCategory.BUILDER && (job.key == state.links.apprenticeJobKey || activeHelperSession) ->
                    RowButton.APPRENTICE
                job.category == JobCategory.LAB && !job.isGoblin && (job.key == state.links.labAssistantJobKey || activeHelperSession) ->
                    RowButton.LAB_ASSISTANT
                job.category == JobCategory.PET || job.category == JobCategory.BB_BUILDER || job.category == JobCategory.BB_LAB ->
                    RowButton.NONE
                job.category == JobCategory.BUILDER -> if (canLinkApprentice) RowButton.LINK else RowButton.NONE
                // The Lab Assistant can't work for the Goblin Researcher.
                job.category == JobCategory.LAB -> if (!job.isGoblin && canLinkLabAssistant) RowButton.LINK else RowButton.NONE
                else -> RowButton.NONE
            }
            return WidgetRow(
                kind = if (done) RowKind.COMPLETED else RowKind.RUNNING,
                name = title,
                levelText = if (job.isNewBuilding) (if (strings.isChinese) "(新)" else "(new)") else job.targetLevel.toString(),
                showArrow = !job.isNewBuilding,
                iconIds = listOfNotNull(job.dataId, job.typeDataId, job.parentDataId).distinct(),
                initials = initials(title),
                finishAt = finishAt,
                remaining = if (done) 0 else finishAt - calNow,
                progress = if (done || full <= 0) 1f else (1.0 - workLeft.toDouble() / full).coerceIn(0.0, 1.0).toFloat(),
                button = button,
                goblin = job.isGoblin,
                jobKey = job.key,
                fallbackIcon = Fallbacks.icon(job.source.itemKind, names.isKnown(job)),
                unknownId = job.dataId.takeUnless { names.isKnown(job) },
                finishClock = strings.formatFinishClock(finishAt, calNow, zone),
                strings = strings,
                helperRecurrent = job.helperLinked,
                wasteWarning = if (done) null else BoostWaste.analyzeJob(job, finishAt, timings, state.boosts, settings.boosts, calNow),
            )
        }

        fun sorted(jobs: List<Job>) = jobs.sortedBy { finish.getValue(it.key) }

        // Free builders get no rows; finished jobs stay as "Completed" until the next sync.
        // The Goblin's row disappears once it is done (it is not one of the player's builders).
        val builderRows = sorted(export.builderJobs).filter { !it.isGoblin || running(it) }.map(::row)
        // The lab can run two researches at once during the Goblin Researcher event (issues #2, #4).
        val labRow = sorted(export.labJobs.filter { !it.isGoblin }).firstOrNull()?.let(::row)
            ?: idleRow(strings.laboratoryName, LABORATORY, strings)
        val labGoblinRow = sorted(export.labJobs.filter { it.isGoblin && running(it) }).firstOrNull()?.let(::row)
        val petRow = sorted(export.petJobs).firstOrNull()?.let(::row) ?: idleRow(strings.petHouseName, PET_HOUSE, strings)

        val bbBuilderRows = sorted(export.bbBuilderJobs).map(::row)
        val bbLabRow = sorted(export.bbLabJobs).firstOrNull()?.let(::row)
            ?: idleRow(if (strings.isChinese) "星空实验室" else strings.starLabSection, STAR_LABORATORY, strings)
        val ctCooldownLeft = export.clockTowerCooldownRemaining
            ?.let { (export.timestamp + it - calNow).takeIf { rem -> rem > 0 } }

        val helpers = HelperStatuses.of(state, settings.boosts, calNow)
        val allHelpers = AllHelpers.of(state, settings.boosts, calNow)
        val footerLeft = if (state.syncFailed) {
            listOf(FooterPart(strings.syncFailed, FooterTone.ERROR))
        } else {
            helpers.map { helperLine(it, names, calNow, zone, strings) }
        }

        // Edges after which the model itself changes (countdown text edges are added by WidgetSchedule).
        val todayDate = Instant.ofEpochSecond(calNow).atZone(zone).toLocalDate()
        val edges = buildList {
            // A row turns Completed GRACE_SEC before its finish; redraw again GRACE_SEC after it as a safety net.
            finish.values.forEach { add(it - Finish.GRACE_SEC); add(it + Finish.GRACE_SEC) }
            val runningJobs = allExportJobs.filter(::running)
            if (runningJobs.any { Instant.ofEpochSecond(finish.getValue(it.key)).atZone(zone).toLocalDate().isAfter(todayDate) }) {
                add(todayDate.plusDays(1).atStartOfDay(zone).toEpochSecond())
            }
            runningJobs.forEach { job ->
                engine.boostsFor(job, export, state.links, state.boosts).mapNotNull { it.nextEdgeAfter(at) }.forEach(::add)
                if (job.helperTimer > 0L) add(export.timestamp + job.helperTimer)
            }
            state.boosts.filter { it.end > calNow }.forEach { add(if (it.start > calNow) it.start else it.end) }
            BoostType.entries.forEach { type -> boostLeft(state.boosts, type, calNow)?.let { add(calNow + pillEdgeIn(it)) } }
            add(export.timestamp + agoEdge(calNow - export.timestamp))
            // Helper lines count forward by themselves: next session passes, cooldown text, ready.
            helpers.forEach { h ->
                when (h) {
                    is HelperStatus.Working -> h.nextSession?.let(::add)
                    is HelperStatus.Cooldown -> { add(h.readyAt); HelperStatuses.cooldownTextEdge(h.readyAt, calNow)?.let(::add) }
                    is HelperStatus.Ready -> Unit
                }
            }
            allHelpers.filterIsInstance<AllHelperStatus.Cooldown>()
                .filter { it.kind.isUtilityHelper }
                .forEach { c -> add(c.readyAt); HelperStatuses.cooldownTextEdge(c.readyAt, calNow)?.let(::add) }
        }

        return WidgetModel(
            hasData = true,
            playerName = settings.displayName(strings),
            townHall = export.townHallLevel,
            buildersBusy = export.regularBuilderJobs.count(::running),
            buildersTotal = settings.totalBuilders(export),
            goblinWorking = export.builderJobs.any { it.isGoblin && running(it) },
            bite = pills(BoostType.BUILDER_BITE),
            builderPotion = pills(BoostType.BUILDER_POTION),
            researchPotion = pills(BoostType.RESEARCH_POTION),
            petPotion = pills(BoostType.PET_POTION),
            studySoup = pills(BoostType.STUDY_SOUP),
            builderRows = builderRows,
            labRow = labRow,
            labGoblinRow = labGoblinRow,
            petRow = petRow,
            footerLeft = footerLeft,
            footerRight = strings.syncedAgo(formatAgo(calNow - export.timestamp, strings)),
            syncFailed = state.syncFailed,
            nextChangeAt = edges.filter { it > calNow }.minOrNull()?.minus(state.timeOffsetSec),
            strings = strings,
            allHelperStatuses = allHelpers,
            villageScope = settings.villageScope,
            builderHall = export.builderHallLevel,
            bbBuildersBusy = export.regularBbBuilderJobs.count(::running),
            bbBuildersTotal = settings.totalBbBuilders(export),
            clockTower = pills(BoostType.CLOCK_TOWER),
            clockTowerCooldownLeft = ctCooldownLeft,
            bbBuilderRows = bbBuilderRows,
            bbLabRow = bbLabRow,
            timeOffsetSec = state.timeOffsetSec,
            exportedAt = export.timestamp,
            accountTag = export.tag,
            hasLaboratory = VillageUnlocks.hasLaboratory(export),
            hasPetHouse = VillageUnlocks.hasPetHouse(export),
            hasBuilderBase = VillageUnlocks.hasBuilderBase(export),
            hasStarLaboratory = VillageUnlocks.hasStarLaboratory(export),
            hasClockTower = VillageUnlocks.hasClockTower(export),
        )
    }

    const val LABORATORY = GameIds.LABORATORY
    const val PET_HOUSE = GameIds.PET_HOUSE
    const val STAR_LABORATORY = GameIds.STAR_LABORATORY

    internal fun idleRow(name: String, iconId: Int, strings: CoreStrings = EnglishCoreStrings) = WidgetRow(
        kind = RowKind.IDLE, name = name, levelText = null, showArrow = false, iconIds = listOf(iconId),
        initials = initials(name), finishAt = null, remaining = 0, progress = 1f, button = RowButton.NONE,
        strings = strings,
    )

    /** Heroes by their title (`King`, `Champion`), everything else by its full name. */
    private fun shortName(job: Job, names: NameMap, strings: CoreStrings): String {
        val title = names.title(job, strings)
        return if (!strings.isChinese && job.source == JobSource.HERO && names.isKnown(job)) {
            title.substringAfterLast(' ')
        } else title
    }

    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    fun helperLine(
        status: HelperStatus,
        names: NameMap,
        now: Long,
        zone: ZoneId,
        strings: CoreStrings = EnglishCoreStrings,
    ): FooterPart {
        val who = strings.helperShortName(status.kind)
        return when (status) {
            is HelperStatus.Working -> {
                val next = status.nextSession?.let { CLOCK.format(Instant.ofEpochSecond(it).atZone(zone)) }
                FooterPart(strings.helperWorking(who, shortName(status.job, names, strings), next))
            }
            is HelperStatus.Cooldown -> FooterPart(strings.helperCooldown(who, HelperStatuses.formatCooldown(status.readyAt - now, strings)))
            is HelperStatus.Ready -> FooterPart(strings.helperReady(who), FooterTone.IDLE, check = true)
        }
    }

    /** `IT` for Inferno Tower, `S` for Scattershot (first letters of the first two words). */
    fun initials(name: String): String =
        name.split(' ').mapNotNull { w -> w.firstOrNull { it.isLetterOrDigit() } }
            .take(2).joinToString("").uppercase()

    /**
     * Seconds left on the running chain of [type] boosts at [now] (back-to-back windows count as one
     * run up to the end of the last one), or null if none is running.
     */
    fun boostLeft(boosts: List<BoostUse>, type: BoostType, now: Long): Long? {
        val windows = boosts.filter { it.type == type }.sortedBy { it.start }
        val current = windows.firstOrNull { now >= it.start && now < it.end } ?: return null
        var end = current.end
        for (w in windows) if (w.start <= end && w.end > end) end = w.end
        return end - now
    }

    /** Pill text: `42m`, `1h 50m`, `2h`. Minutes are rounded up so a running boost never shows `0m`. */
    fun formatPill(seconds: Long): String {
        val minutes = ceil(seconds / 60.0).toLong().coerceAtLeast(1)
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    /** Seconds until [formatPill] of a boost with [left] seconds changes. */
    private fun pillEdgeIn(left: Long): Long = left - 60 * ((left - 1) / 60)

    /** Seconds after T0 when [formatAgo] next changes, given [elapsed] seconds since T0. */
    private fun agoEdge(elapsed: Long): Long {
        val s = elapsed.coerceAtLeast(0)
        val unit = when {
            s < 3600 -> 60L
            s < 2 * 86400 -> 3600L
            else -> 86400L
        }
        return (s / unit + 1) * unit
    }

    /** `1d 20h`, `5h 12m`, `12m`. Minutes are rounded up so a running job never shows `0m`. */
    fun formatRemaining(seconds: Long, strings: CoreStrings = EnglishCoreStrings): String =
        strings.formatRemaining(seconds)

    /** `just now`, `12m ago`, `4h ago`, `3d ago`. */
    fun formatAgo(seconds: Long, strings: CoreStrings = EnglishCoreStrings): String =
        strings.formatAgo(seconds)
}

/** Row sizes by widget height (plan 1.1 §5.5, issue #1). Nothing ever scrolls. */
enum class LayoutMode {
    /** 30 dp rows. */
    NORMAL,
    /** 25 dp rows. */
    COMPACT,
    /** One 25 dp row per section (next finish only), no section lines or footer. */
    SUMMARY,
}

object WidgetLayout {
    /**
     * Estimated panel height in dp with 30 dp rows (see widget_root.xml / widget_row.xml): padding 20,
     * header 26, three section lines with 40 dp buttons, two footer lines 34.
     */
    fun normalHeightDp(rows: Int): Int = 200 + 33 * rows

    /** The same with 25 dp rows (2 dp apart). */
    fun compactHeightDp(rows: Int): Int = 200 + 27 * rows

    /** [heightDp] = what the launcher reports; null (unknown) keeps the normal layout. */
    fun mode(heightDp: Int?, rows: Int): LayoutMode = when {
        heightDp == null || heightDp >= normalHeightDp(rows) -> LayoutMode.NORMAL
        heightDp >= compactHeightDp(rows) -> LayoutMode.COMPACT
        else -> LayoutMode.SUMMARY
    }
}

/** When the widget must be re-rendered next. */
object WidgetSchedule {
    /**
     * Epoch ms of the next re-render: the model's own next change, or the next countdown format edge
     * ([Countdown.segment]) with [liveCountdown], or the next change of the `1d 20h` text without it.
     */
    fun nextUpdateMs(
        model: WidgetModel,
        nowMs: Long,
        liveCountdown: Boolean,
        style: CountdownStyle = CountdownStyle.TIME_LEFT,
    ): Long? {
        val candidates = buildList {
            model.nextChangeAt?.let { add(it * 1000) }
            model.allRows.filter { it.kind == RowKind.RUNNING && it.finishAt != null }.forEach { row ->
                val finishAt = row.finishAt!!
                // The row turns Completed GRACE_SEC before the finish, so the chronometer never reaches zero.
                add((finishAt - Finish.GRACE_SEC) * 1000)
                when {
                    // `Thu 18:36` only changes when the finish itself moves (boost edges are in nextChangeAt).
                    style == CountdownStyle.FINISH_TIME -> Unit
                    style == CountdownStyle.TIME_LEFT && liveCountdown ->
                        Countdown.segment(finishAt, nowMs)?.let { add(it.nextEdgeMs) }
                    // `1d 20h` alone or in `1d 4h · Thu 18:36`.
                    else -> staticTextEdge(finishAt, nowMs / 1000)?.let { add(it * 1000) }
                }
            }
        }
        return candidates.filter { it > nowMs }.minOrNull()
    }

    /** Epoch s when [WidgetModelBuilder.formatRemaining] of a job finishing at [finishAt] next changes. */
    fun staticTextEdge(finishAt: Long, now: Long): Long? {
        val left = finishAt - now
        if (left <= 0) return null
        val minutes = (left + 59) / 60
        // Under a day the text shows minutes; from a day up it only shows whole hours.
        val nextMinutes = if (minutes > 24 * 60) 60 * (minutes / 60) - 1 else minutes - 1
        val edge = finishAt - nextMinutes * 60
        return if (edge > now) edge else null
    }
}
