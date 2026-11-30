package com.kuswa.clashtimer.core

/** What a widget button does. Pure state changes; the receiver saves and redraws. */
object WidgetActions {

    /** Tap action names, also used in the tap intents' URIs. */
    const val HELPER = "helper"
    const val ADD_BOOST = "add"
    const val UNDO_BOOST = "undo"

    /**
     * Green `+` / gold `H` on a row. `+` links the category's helper to [jobKey], moving it off any
     * other row (one link per helper); tapping the row the helper is on unlinks it. Pets have no helper.
     */
    fun toggleHelper(state: AppState, jobKey: String): AppState {
        val job = state.export?.jobs?.firstOrNull { it.key == jobKey } ?: return state
        val links = state.links
        val newLinks = when (job.category) {
            JobCategory.BUILDER ->
                links.copy(apprenticeJobKey = if (links.apprenticeJobKey == jobKey) null else jobKey)
            JobCategory.LAB -> if (job.isGoblin) return state else // no Lab Assistant on Goblin research
                links.copy(labAssistantJobKey = if (links.labAssistantJobKey == jobKey) null else jobKey)
            JobCategory.PET, JobCategory.BB_BUILDER, JobCategory.BB_LAB -> return state
        }
        return state.copy(links = newLinks)
    }

    /** Potion / Bite / Clock Tower button: adds one window of [type] from [now], or right after the running one. */
    fun addBoost(state: AppState, type: BoostType, now: Long, settings: BoostSettings): AppState {
        if (state.export == null) return state
        // Windows that ended before the export are already in its timers; drop them while we're here.
        val kept = state.boosts.filter { it.end > (state.export?.timestamp ?: 0) }
        val duration = if (type == BoostType.CLOCK_TOWER) {
            ClockTower.durationSec(state.export?.clockTowerLevel)
        } else {
            settings.boostDurationSec
        }
        return state.copy(boosts = BoostStacking.add(kept, type, now, duration))
    }

    /** Small `−` next to a running boost: undo the last hour of [type]. */
    fun undoBoost(state: AppState, type: BoostType, now: Long): AppState =
        state.copy(boosts = BoostStacking.undoLast(state.boosts, type, now))

    /** Dispatches a tap by its action name and argument (job key or [BoostType] name); unknown taps change nothing. */
    fun apply(state: AppState, action: String, arg: String, now: Long, settings: BoostSettings): AppState {
        val type = BoostType.entries.firstOrNull { it.name == arg }
        return when (action) {
            HELPER -> toggleHelper(state, arg)
            ADD_BOOST -> type?.let { addBoost(state, it, now, settings) } ?: state
            UNDO_BOOST -> type?.let { undoBoost(state, it, now) } ?: state
            else -> state
        }
    }

    /** One line for the on-screen log, e.g. `Apprentice → Logger → 5` or `Builder potion +1 h (until 23:44)`. */
    fun describe(
        before: AppState,
        after: AppState,
        action: String,
        arg: String,
        names: NameMap,
        strings: CoreStrings = EnglishCoreStrings,
    ): String {
        fun jobName(key: String?) = key?.let { k -> after.export?.jobs?.firstOrNull { it.key == k } }?.let { names.label(it, strings) }
        return when (action) {
            HELPER -> {
                val (kind, old, new) = if (after.links.apprenticeJobKey != before.links.apprenticeJobKey) {
                    Triple(HelperKind.APPRENTICE, before.links.apprenticeJobKey, after.links.apprenticeJobKey)
                } else {
                    Triple(HelperKind.LAB_ASSISTANT, before.links.labAssistantJobKey, after.links.labAssistantJobKey)
                }
                val helper = strings.helperShortName(kind)
                when {
                    old == new -> strings.actionHelperChangedNothing()
                    new == null -> strings.actionHelperUnlinked(helper, jobName(old))
                    else -> strings.actionHelperLinked(helper, jobName(new) ?: "?", jobName(old))
                }
            }
            ADD_BOOST -> BoostType.entries.firstOrNull { it.name == arg }
                ?.let { strings.actionBoostAdd(it, after.boosts.size == before.boosts.size) }
                ?: strings.actionUnknown(action, arg)
            UNDO_BOOST -> BoostType.entries.firstOrNull { it.name == arg }
                ?.let { strings.actionBoostUndo(it, after.boosts == before.boosts) }
                ?: strings.actionUnknown(action, arg)
            else -> strings.actionUnknown(action, arg)
        }
    }
}

/** A "something finished" or pre-finish / boost-waste notification. */
data class FinishNotice(
    val jobKey: String,
    val title: String,
    val text: String,
    val channel: NoticeChannel = NoticeChannel.UPGRADE_DONE,
)

object FinishNotices {
    /** Jobs that finished longer ago than this are marked as notified without a notification. */
    const val MAX_AGE_SEC = 12 * 3600L

    data class Result(val notices: List<FinishNotice>, val notified: Set<String>)

    /**
     * Jobs finished at [now] that haven't been announced yet, and the new [AppState.notified] set
     * (only keys that are still finished, so a job that is "un-finished" by an undo can be announced again).
     */
    fun check(
        state: AppState,
        settings: AppSettings,
        names: NameMap,
        now: Long,
        strings: CoreStrings = EnglishCoreStrings,
        includeAllHelpers: Boolean = false,
    ): Result {
        val export = state.export ?: return Result(emptyList(), emptySet())
        val engine = TimerEngine(settings.boosts)
        val trackedJobs = export.jobs + if (settings.villageScope != VillageScope.HOME) export.bbJobs else emptyList()
        val timings = trackedJobs.map { it to engine.finishTime(it, export, state.links, state.boosts) }
        val finished = timings.filter { (_, at) -> Finish.isDone(at, now) }
        val notices = finished
            .filter { (job, at) -> job.key !in state.notified && at > now - MAX_AGE_SEC }
            .sortedBy { it.second }
            .map { (job, _) -> notice(job, names, strings) }

        val advanceNotices = mutableListOf<FinishNotice>()
        val activeAdvanceKeys = mutableSetOf<String>()
        val wasteNotices = mutableListOf<FinishNotice>()
        val activeWasteKeys = mutableSetOf<String>()
        val wasteLeadSec = settings.notifications.boostWasteLeadMin.coerceAtLeast(1) * 60L

        for ((job, finishAt) in timings) {
            if (Finish.isDone(finishAt, now)) continue

            val leadSec = settings.notifications.leadSecondsFor(job.category)
            if (leadSec > 0L) {
                val triggerAt = maxOf(export.timestamp, finishAt - leadSec)
                if (now >= triggerAt && finishAt - now <= leadSec) {
                    val advKey = "advance:${job.key}:$finishAt"
                    activeAdvanceKeys += advKey
                    if (advKey !in state.notified) {
                        val title = names.title(job, strings)
                        val dur = BoostWaste.formatDurationShort(finishAt - now)
                        advanceNotices += FinishNotice(
                            jobKey = advKey,
                            title = if (strings.isChinese) "$title 将于 $dur 后完成" else "$title finishes in $dur",
                            text = if (strings.isChinese) {
                                if (job.isNewBuilding) "$title 即将建造完成" else "$title 即将升至 ${job.targetLevel} 级"
                            } else {
                                if (job.isNewBuilding) "$title is almost built." else "$title level ${job.targetLevel} completes soon."
                            },
                            channel = NoticeChannel.UPGRADE_DONE,
                        )
                    }
                }
            }

            if (settings.notifications.boostWasteWarningEnabled) {
                val waste = BoostWaste.analyzeJob(job, finishAt, timings, state.boosts, settings.boosts, now)
                if (waste != null) {
                    val triggerAt = maxOf(export.timestamp, finishAt - wasteLeadSec)
                    if (now >= triggerAt) {
                        val wasteKey = "waste:${job.key}:$finishAt"
                        activeWasteKeys += wasteKey
                        if (wasteKey !in state.notified) {
                            val title = names.title(job, strings)
                            val wallStr = BoostWaste.formatDurationShort(waste.wastedWallSec)
                            val savedStr = BoostWaste.formatDurationShort(waste.wastedSavedSec)
                            wasteNotices += FinishNotice(
                                jobKey = wasteKey,
                                title = if (strings.isChinese) "防药水浪费提醒: $title" else "Boost waste warning: $title",
                                text = if (strings.isChinese) {
                                    "完成后仍有 $wallStr 加速将空转（约浪费 $savedStr 加速时长）"
                                } else {
                                    "$wallStr boost left idle after finish (~$savedStr saved time)"
                                },
                                channel = NoticeChannel.BOOST_WARNING,
                            )
                        }
                    }
                }
            }
        }

        // "Builder's Apprentice is ready": only for a cooldown that ended after the export. One that was
        // already over at T0 was visible in the game when the data was copied, so a sync never re-announces it.
        val ready = HelperStatuses.of(state, settings.boosts, now)
            .filterIsInstance<HelperStatus.Ready>()
            .filter { it.readyAt > export.timestamp }
        val readyNotices = ready
            .filter { readyKey(it) !in state.notified && it.readyAt > now - MAX_AGE_SEC }
            .map { readyNotice(it, strings) }
        val utilityReady = if (includeAllHelpers) {
            AllHelpers.of(state, settings.boosts, now)
                .filterIsInstance<AllHelperStatus.Ready>()
                .filter { it.kind.isUtilityHelper && it.hasExplicitCooldown && it.readyAt > export.timestamp }
        } else {
            emptyList()
        }
        val utilityReadyNotices = utilityReady
            .filter { AllHelpers.utilityReadyKey(it.kind, it.readyAt) !in state.notified && it.readyAt > now - MAX_AGE_SEC }
            .map { AllHelpers.utilityReadyNotice(it).copy(channel = NoticeChannel.HELPER_READY) }
        return Result(
            notices + advanceNotices + wasteNotices + readyNotices + utilityReadyNotices,
            finished.map { it.first.key }.toSet() +
                activeAdvanceKeys +
                activeWasteKeys +
                ready.map(::readyKey) +
                utilityReady.map { AllHelpers.utilityReadyKey(it.kind, it.readyAt) },
        )
    }

    /** Next finish time (epoch s) of a job, advance reminder, waste alert, or helper cooldown end. */
    fun nextFinish(
        state: AppState,
        settings: AppSettings,
        now: Long,
        includeAllHelpers: Boolean = false,
    ): Long? {
        val export = state.export ?: return null
        val engine = TimerEngine(settings.boosts)
        val trackedJobs = export.jobs + if (settings.villageScope != VillageScope.HOME) export.bbJobs else emptyList()
        val timings = trackedJobs.map { it to engine.finishTime(it, export, state.links, state.boosts) }
        val jobs = timings.map { it.second }.filter { !Finish.isDone(it, now) }
        val helpers = HelperStatuses.of(state, settings.boosts, now).filterIsInstance<HelperStatus.Cooldown>().map { it.readyAt }
        val utilityHelpers = if (includeAllHelpers) {
            AllHelpers.of(state, settings.boosts, now)
                .filterIsInstance<AllHelperStatus.Cooldown>()
                .filter { it.kind.isUtilityHelper }
                .map { it.readyAt }
        } else {
            emptyList()
        }
        val wasteLeadSec = settings.notifications.boostWasteLeadMin.coerceAtLeast(1) * 60L
        val extraTriggers = buildList {
            for ((job, finishAt) in timings) {
                if (Finish.isDone(finishAt, now)) continue
                val advLead = settings.notifications.leadSecondsFor(job.category)
                if (advLead > 0L) {
                    val t = finishAt - advLead
                    if (t > now) add(t)
                }
                if (settings.notifications.boostWasteWarningEnabled &&
                    BoostWaste.analyzeJob(job, finishAt, timings, state.boosts, settings.boosts, now) != null
                ) {
                    val t = finishAt - wasteLeadSec
                    if (t > now) add(t)
                }
            }
        }
        return (jobs + helpers + utilityHelpers + extraTriggers).minOrNull()
    }

    fun readyKey(status: HelperStatus.Ready): String = "helper:${status.kind.name}:${status.readyAt}"

    fun readyNotice(status: HelperStatus.Ready, strings: CoreStrings = EnglishCoreStrings): FinishNotice = FinishNotice(
        jobKey = readyKey(status),
        title = strings.helperReadyTitle(status.kind),
        text = strings.helperReadyText(status.kind),
        channel = NoticeChannel.HELPER_READY,
    )

    /**
     * Epoch s for the wakeup finish alarm: [Finish.GRACE_SEC] after the next finish, so the redraw it
     * triggers is certain to see the job as done.
     */
    fun alarmAt(
        state: AppState,
        settings: AppSettings,
        now: Long,
        includeAllHelpers: Boolean = false,
    ): Long? = nextFinish(state, settings, now, includeAllHelpers)?.plus(Finish.GRACE_SEC)

<<<<<<< HEAD
    fun notice(job: Job, names: NameMap, strings: CoreStrings = EnglishCoreStrings): FinishNotice {
        val title = names.title(job, strings)
        val (heading, text) = strings.upgradeNotice(job, title)
=======
    fun notice(job: Job, names: NameMap): FinishNotice {
        val title = names.title(job)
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
>>>>>>> feat/builder-base
        return FinishNotice(job.key, heading, text)
    }
}
