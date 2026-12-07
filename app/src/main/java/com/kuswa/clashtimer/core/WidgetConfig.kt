package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

@Serializable
enum class WidgetThemeStyle {
    CLASSIC_WOOD,
    DARK_SLATE,
    COMPACT_TOP3,
}

@Serializable
enum class WidgetListMode {
    FIXED,
    SCROLLABLE,
}

data class WidgetTabWindow(
    val tags: List<String>,
    val needsPaging: Boolean,
    val startIndex: Int,
    val totalCount: Int,
)

/** Per-widget-instance configuration, stored in [WidgetConfigs] keyed by Android appWidgetId. */
@Serializable
data class WidgetConfig(
    val widgetId: Int,
    /** Legacy single-account tag binding kept for backward-compatible DataStore deserialization. */
    val accountTag: String? = null,
    /** Multi-account tags bound to this widget; empty (when [accountTag] is null) means all saved accounts. */
    val accountTags: List<String> = emptyList(),
    /** Currently active account displayed by this widget (picked via the widget bottom tabs or picker). */
    val activeAccountTag: String? = null,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.CLASSIC_WOOD,
    val listMode: WidgetListMode = WidgetListMode.SCROLLABLE,
    /** Explicit village scope override for this widget, or null to follow unified dual-village mode. */
    val villageScope: VillageScope? = null,
    /** First visible tab index in the bottom account tab strip when accounts exceed [maxDirectTabs]. */
    val tabWindowStart: Int = 0,
) {
    /** True when this widget automatically includes all saved accounts. */
    val isAllAccounts: Boolean get() = accountTags.isEmpty() && accountTag == null

    /** Ordered list of account tags selectable in this widget's tab bar or dropdown. */
    fun resolvedTags(accounts: Accounts): List<String> = when {
        accountTags.isNotEmpty() -> accountTags.filter { it in accounts.byTag }.ifEmpty { accounts.orderedTags }
        accountTag != null -> listOf(accountTag).filter { it in accounts.byTag }.ifEmpty { accounts.orderedTags }
        else -> accounts.orderedTags
    }

    /** Single account currently rendered by this widget. */
    fun resolvedActiveTag(accounts: Accounts): String? {
        val pool = resolvedTags(accounts)
        return activeAccountTag?.takeIf { it in pool }
            ?: accounts.current?.takeIf { it in pool }
            ?: pool.firstOrNull()
    }

    /**
     * Computes the visible bottom account tab slice for RemoteViews widgets (where HorizontalScrollView
     * is forbidden). Up to [maxDirectTabs] accounts fit directly; more accounts show [pagedTabs]
     * consecutive wrapping tabs plus `‹`/`›` paging arrows.
     */
    fun visibleTabWindow(
        pool: List<String>,
        maxDirectTabs: Int = 4,
        pagedTabs: Int = 3,
    ): WidgetTabWindow {
        if (pool.isEmpty()) return WidgetTabWindow(emptyList(), needsPaging = false, startIndex = 0, totalCount = 0)
        if (pool.size <= maxDirectTabs) {
            return WidgetTabWindow(pool, needsPaging = false, startIndex = 0, totalCount = pool.size)
        }
        val count = pagedTabs.coerceIn(1, pool.size)
        val start = Math.floorMod(tabWindowStart, pool.size)
        val visible = (0 until count).map { offset -> pool[(start + offset) % pool.size] }
        return WidgetTabWindow(visible, needsPaging = true, startIndex = start, totalCount = pool.size)
    }

    /** Shifts [tabWindowStart] by [delta] slots around [pool]. */
    fun shiftTabWindow(pool: List<String>, delta: Int): WidgetConfig {
        if (pool.isEmpty()) return copy(tabWindowStart = 0)
        val nextStart = Math.floorMod(tabWindowStart + delta, pool.size)
        return copy(tabWindowStart = nextStart)
    }

    /** Selects [tag] as active and keeps it visible in the bottom tab window when paged. */
    fun withActiveAccount(
        tag: String,
        pool: List<String>,
        maxDirectTabs: Int = 4,
        pagedTabs: Int = 3,
    ): WidgetConfig {
        if (pool.isEmpty() || tag !in pool) return copy(activeAccountTag = tag)
        val window = visibleTabWindow(pool, maxDirectTabs = maxDirectTabs, pagedTabs = pagedTabs)
        val nextStart = if (window.needsPaging && tag !in window.tags) {
            pool.indexOf(tag).coerceAtLeast(0)
        } else {
            tabWindowStart
        }
        return copy(activeAccountTag = tag, tabWindowStart = nextStart)
    }
}

@Serializable
data class WidgetConfigs(val byWidgetId: Map<Int, WidgetConfig> = emptyMap()) {

    fun configFor(widgetId: Int): WidgetConfig = byWidgetId[widgetId] ?: WidgetConfig(widgetId)

    fun withConfig(config: WidgetConfig): WidgetConfigs =
        copy(byWidgetId = byWidgetId + (config.widgetId to config))

    fun removeWidgets(widgetIds: Iterable<Int>): WidgetConfigs =
        copy(byWidgetId = byWidgetId - widgetIds.toSet())

    fun pruneAccount(tag: String): WidgetConfigs = copy(
        byWidgetId = byWidgetId.mapValues { (_, cfg) ->
            cfg.copy(
                accountTag = cfg.accountTag?.takeIf { it != tag },
                accountTags = cfg.accountTags.filterNot { it == tag },
                activeAccountTag = cfg.activeAccountTag?.takeIf { it != tag },
            )
        },
    )

    fun onAccountSynced(
        syncedTag: String,
        beforeAccounts: Accounts,
        afterAccounts: Accounts,
        isNewAccount: Boolean,
        placedWidgetIds: Collection<Int> = byWidgetId.keys,
    ): WidgetConfigs {
        val allIds = (byWidgetId.keys + placedWidgetIds).toSet()
        if (allIds.isEmpty()) return this
        val priorTags = beforeAccounts.byTag.keys
        val nextMap = byWidgetId.toMutableMap()
        for (wid in allIds) {
            val cfg = nextMap[wid] ?: WidgetConfig(wid)
            val coveredAllPrior = cfg.isAllAccounts ||
                (priorTags.isNotEmpty() && cfg.resolvedTags(beforeAccounts).toSet() == priorTags)
            val legacySingleOnlyWidget = allIds.size == 1 && cfg.accountTag != null && cfg.accountTags.isEmpty()
            val expanded = if ((isNewAccount && coveredAllPrior && !cfg.isAllAccounts) || legacySingleOnlyWidget) {
                cfg.copy(accountTag = null, accountTags = emptyList())
            } else {
                cfg
            }
            val pool = expanded.resolvedTags(afterAccounts)
            val updated = if (syncedTag in pool) {
                expanded.copy(activeAccountTag = syncedTag)
            } else {
                expanded
            }
            if (updated != cfg || wid in byWidgetId) {
                nextMap[wid] = updated
            }
        }
        return copy(byWidgetId = nextMap)
    }

    fun followAppAccount(tag: String, accounts: Accounts): WidgetConfigs = copy(
        byWidgetId = byWidgetId.mapValues { (_, cfg) ->
            val pool = cfg.resolvedTags(accounts)
            if (cfg.isAllAccounts && tag in pool) cfg.copy(activeAccountTag = tag) else cfg
        },
    )

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        fun decode(text: String?): WidgetConfigs =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }
                ?: WidgetConfigs()
    }
}
