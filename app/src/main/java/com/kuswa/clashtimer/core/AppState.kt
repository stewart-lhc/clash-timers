package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything the widget needs, persisted as one JSON string in DataStore.
 * The export is kept as its raw text and re-parsed on load, so parser improvements in a later
 * app version apply to already-synced data.
 */
@Serializable
data class AppState(
    val exportJson: String? = null,
    val links: HelperLinks = HelperLinks(),
    val boosts: List<BoostUse> = emptyList(),
    /** True after a failed sync, until the next good one. */
    val syncFailed: Boolean = false,
    /**
     * Job key → the job's remaining time when a sync first saw it. Used as the progress bar's full
     * length when the bundled game data has no time for that upgrade.
     */
    val firstRemaining: Map<String, Long> = emptyMap(),
    /** Keys of finished jobs that already got a "… free" notification (reset by every sync). */
    val notified: Set<String> = emptySet(),
    /** Optional per-account clock calibration in seconds (-1800..+1800). */
    val timeOffsetSec: Long = 0L,
    /** Cached Supercell public API enrichment snapshot (nickname, clan, war/CWL, raid weekend, army/maxing). */
    val online: OnlineAccountSnapshot? = null,
    /** Last online sync failure reason (cleared on next online sync success). */
    val onlineSyncError: String? = null,
) {
    /** The parsed export, or null if nothing has been synced yet. */
    val export: VillageExport? by lazy {
        exportJson?.let { (ExportParser.parse(it) as? ParseResult.Success)?.export }
    }

    fun encode(): String = JSON.encodeToString(serializer(), this)

    companion object {
        internal val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        fun decode(text: String?): AppState =
            text?.let { runCatching { JSON.decodeFromString(serializer(), it) }.getOrNull() } ?: AppState()
    }
}

/** User settings (edited on the settings screen; defaults are used until then). */
@Serializable
data class AppSettings(
    /** null = derive from the export (Builder's Huts + B.O.B), falling back to [DEFAULT_TOTAL_BUILDERS]. */
    val totalBuildersOverride: Int? = null,
    val boosts: BoostSettings = BoostSettings(),
    val notificationsEnabled: Boolean = true,
    /**
     * Per-second countdowns drawn by a RemoteViews Chronometer. Off = the static `1d 20h` text,
     * a fallback in case a launcher (HiOS) doesn't render chronometers; toggled on the launcher screen.
     */
    val liveCountdown: Boolean = true,
    /**
     * Name on the widget header. The export has no player name, so the app asks on first launch.
     * null = never asked (the prompt shows); blank = asked and left empty ([DEFAULT_PLAYER_NAME]).
     */
    val playerName: String? = null,
    /** Time left (default), finish time (`Thu 18:36`) or both (`1d 4h · Thu 18:36`) on running rows. */
    val countdownStyle: CountdownStyle = CountdownStyle.TIME_LEFT,
    /** In-app language override: SYSTEM / ZH_CN / EN. */
    val language: AppLanguage = AppLanguage.SYSTEM,
    val notifications: NotificationPrefs = NotificationPrefs(),
    /** Which village(s) to display: unified dual-village by default. */
    val villageScope: VillageScope = VillageScope.MIXED,
    /** Supercell public API Cloudflare Worker enrichment settings. */
    val online: OnlineSettings = OnlineSettings(),
    /** Gold Pass builder/research/cost boost percentage (0, 10, 15, or 20). */
    val goldPassBoostPct: Int = 0,
    /** Additional pinned clan tags for inspecting CWL/War when fighting in another clan. */
    val extraWarClans: List<PinnedWarClan> = emptyList(),
) {
    /** The name the widget shows: [playerName], or [DEFAULT_PLAYER_NAME] if it is missing or blank. */
    val displayName: String get() = displayName(EnglishCoreStrings)

    fun displayName(strings: CoreStrings): String =
        playerName?.trim()?.takeIf { it.isNotEmpty() } ?: strings.defaultPlayerName

    /** True until the first-launch name prompt has been answered (or dismissed). */
    val needsPlayerName: Boolean get() = playerName == null


    fun totalBuilders(export: VillageExport?): Int {
        val base = totalBuildersOverride ?: export?.derivedTotalBuilders ?: DEFAULT_TOTAL_BUILDERS
        // Never show fewer builders than there are running regular builder jobs (the Goblin is extra).
        return maxOf(base, export?.regularBuilderJobs?.size ?: 0)
    }

    fun totalBbBuilders(export: VillageExport?): Int {
        val base = export?.derivedBbBuilders ?: 1
        return maxOf(base, export?.bbBuilderJobs?.size ?: 0)
    }

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        const val DEFAULT_TOTAL_BUILDERS = 6
        const val DEFAULT_PLAYER_NAME = "Chief"
        /** Longest name accepted by the prompt, so the header fits beside the Sync button. */
        const val MAX_PLAYER_NAME = 16

        /** What the prompt stores: trimmed and cut to [MAX_PLAYER_NAME]; empty means "use Chief". */
        fun cleanName(input: String): String = input.trim().take(MAX_PLAYER_NAME).trim()

        fun decode(text: String?): AppSettings =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }
                ?: AppSettings()
    }
}

@Serializable
data class PinnedWarClan(
    val tag: String,
    val name: String = "",
)

/**
 * Recent sync attempts and breadcrumbs, newest first, shown on the launcher screen because most
 * players can't read logcat on their phone. [ok] is null for breadcrumbs (e.g. "Sync screen opened").
 */
@Serializable
data class SyncLogEntry(val at: Long, val source: String, val ok: Boolean?, val message: String)

@Serializable
data class SyncLog(val entries: List<SyncLogEntry> = emptyList()) {
    fun add(entry: SyncLogEntry): SyncLog = SyncLog((listOf(entry) + entries).take(MAX_ENTRIES))

    /** The latest real result (success or failure), skipping breadcrumbs. */
    val lastResult: SyncLogEntry? get() = entries.firstOrNull { it.ok != null }

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        const val MAX_ENTRIES = 40

        fun decode(text: String?): SyncLog =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() } ?: SyncLog()
    }
}
