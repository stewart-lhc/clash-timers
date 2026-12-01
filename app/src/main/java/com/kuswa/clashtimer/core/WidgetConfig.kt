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

/** Per-widget-instance configuration, stored in [WidgetConfigs] keyed by Android appWidgetId. */
@Serializable
data class WidgetConfig(
    val widgetId: Int,
    /** Legacy single-account tag binding kept for backward-compatible DataStore deserialization. */
    val accountTag: String? = null,
    /** Multi-account tags bound to this widget; empty (when [accountTag] is null) means all saved accounts. */
    val accountTags: List<String> = emptyList(),
    /** Currently active account displayed by this widget (picked via the widget top dropdown). */
    val activeAccountTag: String? = null,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.CLASSIC_WOOD,
    val listMode: WidgetListMode = WidgetListMode.SCROLLABLE,
    /** Explicit village scope override for this widget, or null to follow unified dual-village mode. */
    val villageScope: VillageScope? = null,
) {
    /** True when this widget automatically includes all saved accounts. */
    val isAllAccounts: Boolean get() = accountTags.isEmpty() && accountTag == null

    /** Ordered list of account tags selectable in this widget's dropdown. */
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

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        fun decode(text: String?): WidgetConfigs =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }
                ?: WidgetConfigs()
    }
}
