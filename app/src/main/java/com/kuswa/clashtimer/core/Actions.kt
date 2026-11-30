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
            JobCategory.PET -> return state
        }
        return state.copy(links = newLinks)
    }

    /** Potion / Bite button: one more hour of [type] from [now], or right after the running one. */
    fun addBoost(state: AppState, type: BoostType, now: Long, settings: BoostSettings): AppState {
        if (state.export == null) return state
        // Windows that ended before the export are already in its timers; drop them while we're here.
        val kept = state.boosts.filter { it.end > (state.export?.timestamp ?: 0) }
        return state.copy(boosts = BoostStacking.add(kept, type, now, settings.boostDurationSec))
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

/** A "something finished" notification. */
data class FinishNotice(val jobKey: String, val title: String, val text: String)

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
        val finished = export.jobs
            .map { it to engine.finishTime(it, export, state.links, state.boosts) }
            .filter { (_, at) -> Finish.isDone(at, now) }
        val notices = finished
            .filter { (job, at) -> job.key !in state.notified && at > now - MAX_AGE_SEC }
            .sortedBy { it.second }
            .map { (job, _) -> notice(job, names, strings) }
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
            .map(AllHelpers::utilityReadyNotice)
        return Result(
            notices + readyNotices + utilityReadyNotices,
            finished.map { it.first.key }.toSet() +
                ready.map(::readyKey) +
                utilityReady.map { AllHelpers.utilityReadyKey(it.kind, it.readyAt) },
        )
    }

    /** Next finish time (epoch s) of a job that isn't [Finish.isDone] at [now], or a helper's cooldown end. */
    fun nextFinish(
        state: AppState,
        settings: AppSettings,
        now: Long,
        includeAllHelpers: Boolean = false,
    ): Long? {
        val export = state.export ?: return null
        val engine = TimerEngine(settings.boosts)
        val jobs = export.jobs.map { engine.finishTime(it, export, state.links, state.boosts) }
            .filter { !Finish.isDone(it, now) }
        val helpers = HelperStatuses.of(state, settings.boosts, now).filterIsInstance<HelperStatus.Cooldown>().map { it.readyAt }
        val utilityHelpers = if (includeAllHelpers) {
            AllHelpers.of(state, settings.boosts, now)
                .filterIsInstance<AllHelperStatus.Cooldown>()
                .filter { it.kind.isUtilityHelper }
                .map { it.readyAt }
        } else {
            emptyList()
        }
        return (jobs + helpers + utilityHelpers).minOrNull()
    }

    fun readyKey(status: HelperStatus.Ready): String = "helper:${status.kind.name}:${status.readyAt}"

    fun readyNotice(status: HelperStatus.Ready, strings: CoreStrings = EnglishCoreStrings): FinishNotice = FinishNotice(
        jobKey = readyKey(status),
        title = strings.helperReadyTitle(status.kind),
        text = strings.helperReadyText(status.kind),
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

    fun notice(job: Job, names: NameMap, strings: CoreStrings = EnglishCoreStrings): FinishNotice {
        val title = names.title(job, strings)
        val (heading, text) = strings.upgradeNotice(job, title)
        return FinishNotice(job.key, heading, text)
    }
}
