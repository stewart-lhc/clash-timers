package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import kotlinx.coroutines.runBlocking

/**
 * Provides scrollable rows for widgets configured in [com.kuswa.clashtimer.core.WidgetListMode.SCROLLABLE].
 * Shares row rendering through [WidgetRenderer.renderRow] to avoid duplicating layout logic.
 */
class ClashWidgetListService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        return Factory(applicationContext, widgetId)
    }

    private sealed interface ListEntry {
        data class Section(val title: String) : ListEntry
        data class Item(val row: WidgetRow) : ListEntry
    }

    private class Factory(
        private val context: Context,
        private val widgetId: Int,
    ) : RemoteViewsFactory {

        private var entries: List<ListEntry> = emptyList()
        private var liveCountdown: Boolean = true
        private var countdownStyle: CountdownStyle = CountdownStyle.TIME_LEFT
        private var timeOffsetSec: Long = 0L
        private val renderer by lazy { WidgetRenderer(context) }

        override fun onCreate() = Unit

        override fun onDataSetChanged() = runBlocking {
            val repo = StateRepository(context)
            val accounts = repo.currentAccounts()
            val settings = repo.currentSettings()
            val config = repo.currentWidgetConfigs().configFor(widgetId)
            val locCtx = LocaleController.wrap(context)
            val strings = LocaleController.coreStrings(locCtx)
            val targetTag = config.accountTag ?: accounts.current
            val state = targetTag?.let(accounts.byTag::get) ?: accounts.unsynced
            val effectiveSettings = settings.copy(
                playerName = accounts.displayNameFor(targetTag, settings.displayName(strings)),
                villageScope = config.villageScope ?: settings.villageScope,
            )
            liveCountdown = effectiveSettings.liveCountdown
            countdownStyle = effectiveSettings.countdownStyle
            timeOffsetSec = state.timeOffsetSec

            val model = WidgetModelBuilder.build(
                state = state,
                settings = effectiveSettings,
                names = Names.load(locCtx),
                times = Times.get(context),
                now = System.currentTimeMillis() / 1000,
                strings = strings,
            )
            if (!model.hasData) {
                entries = emptyList()
                return@runBlocking
            }
            entries = buildList {
                if (effectiveSettings.villageScope != VillageScope.BUILDER_BASE) {
                    val goblin = if (model.goblinWorking) strings.goblinPlus else ""
                    add(ListEntry.Section(model.buildersLabel + goblin))
                    model.builderRows.forEach { add(ListEntry.Item(it)) }
                    add(ListEntry.Section(strings.labSection))
                    model.labRows.forEach { add(ListEntry.Item(it)) }
                    add(ListEntry.Section(strings.petsSection))
                    add(ListEntry.Item(model.petRow))
                }
                if (effectiveSettings.villageScope != VillageScope.HOME) {
                    add(ListEntry.Section(model.bbBuildersLabel))
                    model.bbBuilderRows.forEach { add(ListEntry.Item(it)) }
                    add(ListEntry.Section(if (strings.isChinese) "星空实验室" else "STAR LAB"))
                    add(ListEntry.Item(model.bbLabRow))
                }
            }
        }

        override fun onDestroy() {
            entries = emptyList()
        }

        override fun getCount(): Int = entries.size

        override fun getViewAt(position: Int): RemoteViews {
            val entry = entries.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_list_section)
            return when (entry) {
                is ListEntry.Section -> RemoteViews(context.packageName, R.layout.widget_list_section).apply {
                    setTextViewText(R.id.section_title, entry.title)
                }
                is ListEntry.Item -> renderer.renderRow(
                    model = entry.row,
                    compact = true,
                    live = liveCountdown,
                    style = countdownStyle,
                    nowMs = com.kuswa.clashtimer.core.TimeCalibration.effectiveNowMs(System.currentTimeMillis(), timeOffsetSec),
                    elapsed = SystemClock.elapsedRealtime(),
                    widgetId = widgetId,
                    useFillInIntent = true,
                )
            }
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 2
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }

    companion object {
        fun serviceIntent(context: Context, widgetId: Int): Intent =
            Intent(context, ClashWidgetListService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("clashtimer://widgetlist/$widgetId"))
    }
}
