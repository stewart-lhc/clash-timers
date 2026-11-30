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
    /** Explicit village tag bound to this widget, or null to follow [Accounts.current]. */
    val accountTag: String? = null,
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.CLASSIC_WOOD,
    val listMode: WidgetListMode = WidgetListMode.FIXED,
    /** Explicit village scope override for this widget, or null to follow [AppSettings.villageScope]. */
    val villageScope: VillageScope? = null,
)

@Serializable
data class WidgetConfigs(val byWidgetId: Map<Int, WidgetConfig> = emptyMap()) {

    fun configFor(widgetId: Int): WidgetConfig = byWidgetId[widgetId] ?: WidgetConfig(widgetId)

    fun withConfig(config: WidgetConfig): WidgetConfigs =
        copy(byWidgetId = byWidgetId + (config.widgetId to config))

    fun removeWidgets(widgetIds: Iterable<Int>): WidgetConfigs =
        copy(byWidgetId = byWidgetId - widgetIds.toSet())

    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        fun decode(text: String?): WidgetConfigs =
            text?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }
                ?: WidgetConfigs()
    }
}
