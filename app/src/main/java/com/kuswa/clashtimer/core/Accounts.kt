package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/**
 * Per-account storage (plan 1.1 §5.4): one [AppState] per village `tag`, so syncing a second account
 * never overwrites the first one's export, helper links, potions or notification marks. The widget shows
 * [current], the most recently synced account (an account picker comes in 1.2). Settings stay global.
 */
@Serializable
data class Accounts(
    val byTag: Map<String, AppState> = emptyMap(),
    /** Tag of the account the widget shows; null before the first good sync. */
    val current: String? = null,
    /** State before any account exists (only "sync failed" can be in it). */
    val unsynced: AppState = AppState(),
    /** Optional per-account custom display names keyed by village tag. */
    val displayNames: Map<String, String> = emptyMap(),
) {
    /** What the widget shows. */
    val currentState: AppState get() = current?.let(byTag::get) ?: unsynced

    fun displayNameFor(tag: String?, fallback: String): String =
        tag?.let { displayNames[it]?.trim()?.takeIf(String::isNotEmpty) } ?: fallback

    fun withDisplayName(tag: String, name: String): Accounts {
        val cleaned = AppSettings.cleanName(name)
        val next = if (cleaned.isEmpty()) displayNames - tag else displayNames + (tag to cleaned)
        return copy(displayNames = next)
    }

    /** Every stored account, the current one first. */
    val all: List<Pair<String, AppState>>
        get() = byTag.entries.sortedBy { if (it.key == current) 0 else 1 }.map { it.key to it.value }

    /** Stable insertion-ordered tags so multi-account widgets never reorder unexpectedly. */
    val orderedTags: List<String>
        get() = byTag.keys.toList()

    /**
     * Label for [tag] in UI and multi-account widgets: explicit custom name wins; otherwise
     * show the village tag when multiple accounts exist, or [singleFallback] for a single account.
     */
    fun displayLabel(tag: String, singleFallback: String): String =
        displayNames[tag]?.trim()?.takeIf(String::isNotEmpty)
            ?: if (byTag.size > 1) tag else singleFallback

    /** Removes [tag] without disturbing other saved accounts, advancing [current] if needed. */
    fun remove(tag: String): Accounts {
        val nextMap = byTag - tag
        val nextNames = displayNames - tag
        val nextCurrent = if (current == tag) nextMap.keys.firstOrNull() else current
        return copy(byTag = nextMap, current = nextCurrent, displayNames = nextNames)
    }

    /** Applies [f] to the account the widget shows (widget taps, notification marks). */
    fun updateCurrent(f: (AppState) -> AppState): Accounts {
        val tag = current
        return if (tag != null && tag in byTag) copy(byTag = byTag + (tag to f(byTag.getValue(tag))))
        else copy(unsynced = f(unsynced))
    }

    fun update(tag: String, f: (AppState) -> AppState): Accounts =
        byTag[tag]?.let { copy(byTag = byTag + (tag to f(it))) } ?: this

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        fun decode(text: String?): Accounts? =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }

        /**
         * Stored accounts, or — first start after updating from 1.0.x — the old single state moved into the
         * account of its export's tag. Without an export the old state (e.g. "sync failed") stays unsynced.
         */
        fun load(accountsJson: String?, legacyStateJson: String?): Accounts {
            decode(accountsJson)?.let { return it }
            val old = AppState.decode(legacyStateJson)
            val tag = old.export?.tag ?: return Accounts(unsynced = old)
            return Accounts(byTag = mapOf(tag to old), current = tag)
        }
    }
}

/** Finish / helper-ready notifications for every saved account. */
object AccountNotices {
    /**
     * New notices over all accounts, and [accounts] with each account's `notified` marks updated.
     * With more than one account each title says which village (`· TH16`), and the notification keys
     * carry the tag so two accounts' identical upgrades don't replace each other's notification.
     */
    fun check(
        accounts: Accounts,
        settings: AppSettings,
        names: NameMap,
        now: Long,
        strings: CoreStrings = EnglishCoreStrings,
        includeAllHelpers: Boolean = false,
    ): Pair<Accounts, List<FinishNotice>> {
        var next = accounts
        val notices = mutableListOf<FinishNotice>()
        val several = accounts.byTag.size > 1
        for ((tag, state) in accounts.all) {
            val r = FinishNotices.check(state, settings, names, now, strings, includeAllHelpers)
            val fresh = r.notices.filter { it.jobKey !in state.notified }
            next = next.update(tag) { it.copy(notified = r.notified) }
            val th = state.export?.townHallLevel?.let { if (strings.isChinese) " · ${it}本" else " · TH$it" } ?: " · $tag"
            notices += fresh.map { n ->
                n.copy(jobKey = "$tag/${n.jobKey}", title = if (several) n.title + th else n.title)
            }
        }
        return next to notices
    }

    /** Earliest wake-up over all accounts (finish or helper ready, + [Finish.GRACE_SEC]). */
    fun alarmAt(
        accounts: Accounts,
        settings: AppSettings,
        now: Long,
        includeAllHelpers: Boolean = false,
    ): Long? = accounts.byTag.values.mapNotNull { FinishNotices.alarmAt(it, settings, now, includeAllHelpers) }.minOrNull()
}

/** Sync for several accounts: the export's tag picks the account it goes into. */
object AccountSync {
    fun apply(accounts: Accounts, clipboard: String?, silent: Boolean = false): Pair<Accounts, SyncLogic.Outcome> {
        val tag = if (SyncPrecheck.looksLikeVillageExport(clipboard)) {
            (clipboard?.let(ExportParser::parse) as? ParseResult.Success)?.export?.tag
        } else null
        if (tag == null) {
            // Not village data: nothing to file it under. Silent syncs leave existing UI state untouched.
            val o = SyncLogic.apply(accounts.currentState, clipboard)
            return if (silent) accounts to o else accounts.updateCurrent { o.state } to o
        }
        // The stale-export check compares with this tag's own last export only.
        val o = SyncLogic.apply(accounts.byTag[tag] ?: AppState(), clipboard)
        return when (o) {
            is SyncLogic.Outcome.Synced ->
                accounts.copy(byTag = accounts.byTag + (tag to o.state), current = tag, unsynced = AppState()) to o
            is SyncLogic.Outcome.UpToDate -> {
                val nextMap = if (tag in accounts.byTag) accounts.byTag + (tag to o.state) else accounts.byTag
                val nextCurrent = if (silent) accounts.current else tag
                accounts.copy(byTag = nextMap, current = nextCurrent, unsynced = AppState()) to o
            }
            // Older than this account's last sync: its data stays; non-silent sync marks shown account failed.
            is SyncLogic.Outcome.Failed ->
                if (silent) accounts to o else accounts.updateCurrent { it.copy(syncFailed = true) } to o
        }
    }
}
