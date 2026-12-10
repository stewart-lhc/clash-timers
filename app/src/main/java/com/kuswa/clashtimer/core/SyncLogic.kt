package com.kuswa.clashtimer.core

/** What happens to the stored state when the player syncs. */
object SyncLogic {

    sealed interface Outcome {
        val state: AppState

        data class Synced(override val state: AppState, val export: VillageExport) : Outcome
        data class UpToDate(override val state: AppState, val export: VillageExport) : Outcome
        data class Failed(
            override val state: AppState,
            val reason: String,
            val code: SyncFailureCode = SyncFailureCode.UNKNOWN,
        ) : Outcome
    }

    fun apply(old: AppState, clipboard: String?): Outcome {
        fun fail(reason: String, code: SyncFailureCode) = Outcome.Failed(old.copy(syncFailed = true), reason, code)

        if (clipboard.isNullOrBlank()) return fail("Clipboard is empty", SyncFailureCode.EMPTY_CLIPBOARD)
        if (!SyncPrecheck.looksLikeVillageExport(clipboard)) {
            return fail("Not village data: Missing tag or timestamp", SyncFailureCode.NOT_VILLAGE)
        }
        val export = when (val r = ExportParser.parse(clipboard)) {
            is ParseResult.Invalid -> return fail("Not village data: ${r.reason}", SyncFailureCode.PARSE_ERROR)
            is ParseResult.Success -> r.export
        }
        val previous = old.export
        if (previous != null) {
            if (export.timestamp < previous.timestamp) {
                return fail("Clipboard export is older than the last sync", SyncFailureCode.OLDER_EXPORT)
            }
            if (export.timestamp == previous.timestamp) {
                // Identical export timestamp: preserve manual potions/snacks, helper links, and notification marks.
                val nextState = if (old.syncFailed) old.copy(syncFailed = false) else old
                return Outcome.UpToDate(nextState, export)
            }
        }

        val links = HelperLinks(
            apprenticeJobKey = linkFor(JobCategory.BUILDER, export, previous, old.links.apprenticeJobKey),
            labAssistantJobKey = linkFor(JobCategory.LAB, export, previous, old.links.labAssistantJobKey),
        )
        var boosts = old.boosts.filter { it.end > export.timestamp }
        // `boosts.builder_boost` / `lab_boost` / `pet_boost` are the game's own remaining potion time (stacked
        // potions included), so each replaces the widget-tapped windows of that potion instead of adding to them.
        // Snacks (Builder Bite, Study Soup) are assumed not to appear there: tapped ones are kept as they are,
        // so nothing is counted twice.
        fun fromExport(type: BoostType, left: Long?) {
            if (left == null) return // absent is no proof that nothing runs (exports 1-2): keep tapped windows
            boosts = boosts.filterNot { it.type == type } + BoostUse(type, export.timestamp, export.timestamp + left)
        }
        fromExport(BoostType.BUILDER_POTION, export.builderBoostRemaining)
        fromExport(BoostType.RESEARCH_POTION, export.labBoostRemaining)
        fromExport(BoostType.PET_POTION, export.petBoostRemaining)
        fromExport(BoostType.CLOCK_TOWER, export.clockTowerBoostRemaining)

        return Outcome.Synced(
            AppState(
                exportJson = clipboard.trim(),
                links = links,
                boosts = boosts,
                syncFailed = false,
                firstRemaining = (export.jobs + export.bbJobs).associate { job ->
                    // max(): a key can be reused by a different instance (e.g. the second of two
                    // identical upgrades after the first finished); never shrink the bar's length.
                    job.key to maxOf(old.firstRemaining[job.key] ?: 0L, job.remainingAtT0)
                },
                timeOffsetSec = old.timeOffsetSec,
                online = old.online,
                onlineSyncError = old.onlineSyncError,
            ),
            export,
        )
    }

    /**
     * `helper_recurrent: true` on a running job sets the link. On a finished item (no `timer`) the helper
     * is idle → no link. Otherwise a manual link from the widget is carried over if its job still runs.
     */
    private fun linkFor(category: JobCategory, export: VillageExport, previous: VillageExport?, oldKey: String?): String? {
        // The Lab Assistant works only on the laboratory's own research, never the Goblin Researcher's.
        val candidates = export.jobs.filter { it.category == category && !(category == JobCategory.LAB && it.isGoblin) }
        candidates.firstOrNull { it.helperLinked }?.let { return it.key }
        if (category in export.helperOnFinishedItem) return null
        // An active one-time session (`helper_timer > 0` without `helper_recurrent: true`) is tracked
        // by TimerEngine for its active window only; do not keep a stale manual link elsewhere.
        if (candidates.any { it.helperTimer > 0L }) return null
        return carryOver(oldKey, previous, candidates)
    }

    /**
     * Keeps a manual link only if the same job (category + data + target level) still exists.
     * Prefers the exact same occurrence (e.g. the second of two identical Wizard Towers).
     */
    private fun carryOver(key: String?, previous: VillageExport?, candidates: List<Job>): String? {
        if (key == null) return null
        candidates.firstOrNull { it.key == key }?.let { return it.key }
        val old = previous?.jobs?.firstOrNull { it.key == key } ?: return null
        return candidates.firstOrNull {
            it.category == old.category && it.dataId == old.dataId && it.targetLevel == old.targetLevel
        }?.key
    }
}

/** Plain-text summary of a sync outcome for the launcher screen & diagnostics log. */
fun SyncLogic.Outcome.describe(names: NameMap, strings: CoreStrings = EnglishCoreStrings): String = when (this) {
    is SyncLogic.Outcome.Failed -> strings.syncFailureCodeMessage(code)
    is SyncLogic.Outcome.UpToDate -> strings.syncUpToDateDescribe(export.tag)
    is SyncLogic.Outcome.Synced -> strings.syncSuccessSummary(export, names)
}

/** Concise toast feedback for instant overlay syncs (tile / widget / share / auto-sync). */
fun SyncLogic.Outcome.describeToast(
    settings: AppSettings = AppSettings(),
    now: Long? = null,
    strings: CoreStrings = EnglishCoreStrings,
    accountLabel: String? = null,
    isNewAccount: Boolean = false,
): String = when (this) {
    is SyncLogic.Outcome.Failed -> strings.syncFailureCodeMessage(code)
    is SyncLogic.Outcome.UpToDate -> {
        val label = accountLabel?.takeIf { it.isNotBlank() }
        strings.syncUpToDateToast(label)
    }
    is SyncLogic.Outcome.Synced -> {
        val e = export
        val checkAt = maxOf(now ?: e.timestamp, e.timestamp)
        val engine = TimerEngine(settings.boosts)
        val finishes = e.jobs.map { engine.finishTime(it, e, state.links, state.boosts) }
        val busy = e.regularBuilderJobs.count {
            val f = engine.finishTime(it, e, state.links, state.boosts)
            !Finish.isDone(f, checkAt)
        }
        val total = settings.totalBuilders(e)
        val nextLeft = finishes.filter { !Finish.isDone(it, checkAt) }.minOrNull()?.let { (it - checkAt).coerceAtLeast(1) }
        val label = accountLabel?.takeIf { it.isNotBlank() }
        buildString {
            append(strings.syncToastHeader(label, isNewAccount))
            e.townHallLevel?.let { append(" ").append(strings.thShort(it)) }
            append(strings.syncToastBusyNext(busy, total, nextLeft?.let { strings.formatRemaining(it) }))
        }
    }
}
