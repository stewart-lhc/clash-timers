package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AlertTarget
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.PriorityAlert
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import kotlinx.coroutines.runBlocking

/**
 * Provides scrollable dual-village rows for the widget's single active account.
 * Shares row rendering through [WidgetRenderer.renderRow].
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
        data class Item(val row: WidgetRow, val accountTag: String?, val timeOffsetSec: Long) : ListEntry
        data class AlertBanner(val alert: PriorityAlert) : ListEntry
    }

    private class Factory(
        private val context: Context,
        private val widgetId: Int,
    ) : RemoteViewsFactory {

        private var entries: List<ListEntry> = emptyList()
        private var countdownStyle: CountdownStyle = CountdownStyle.TIME_LEFT
        private val renderer by lazy { WidgetRenderer(context) }

        override fun onCreate() = Unit

        override fun onDataSetChanged() = runBlocking {
            val repo = StateRepository(context)
            val accounts = repo.currentAccounts()
            val settings = repo.currentSettings()
            val config = repo.currentWidgetConfigs().configFor(widgetId)
            val locCtx = LocaleController.wrap(context)
            val strings = LocaleController.coreStrings(locCtx)
            val names = Names.load(locCtx)
            val times = Times.get(context)
            val now = System.currentTimeMillis() / 1000

            countdownStyle = settings.countdownStyle
            val activeTag = config.resolvedActiveTag(accounts)
            val state = activeTag?.let(accounts.byTag::get) ?: accounts.unsynced
            val effectiveSettings = settings.copy(
                playerName = if (activeTag != null) accounts.displayLabel(activeTag, settings.displayName(strings), strings)
                else settings.displayName(strings),
                villageScope = VillageScope.MIXED,
                liveCountdown = true,
            )
            val model = WidgetModelBuilder.build(
                state = state,
                settings = effectiveSettings,
                names = names,
                times = times,
                now = now,
                strings = strings,
            )

            if (!model.hasData) {
                entries = emptyList()
                return@runBlocking
            }

            val online = state.online
            val urgentBanner = if (online != null && (online.isWarActionNeeded(now) || online.isRaidActionNeeded(now))) {
                PriorityAlerts.evaluate(model, online, now, strings)
                    .firstOrNull { it.target == AlertTarget.WAR || it.target == AlertTarget.RAID }
            } else {
                null
            }

            entries = buildList {
                if (config.themeStyle == WidgetThemeStyle.COMPACT_TOP3) {
                    urgentBanner?.let { add(ListEntry.AlertBanner(it)) }
                    add(ListEntry.Section(strings.soonestTop3(model.buildersBusy, model.buildersTotal)))
                    val topRows = model.top3Rows
                    topRows.forEach { add(ListEntry.Item(it, activeTag, state.timeOffsetSec)) }
                    if (model.hasLaboratory && model.labRow.kind == RowKind.IDLE &&
                        topRows.none { it.name == model.labRow.name }
                    ) {
                        add(ListEntry.Item(model.labRow, activeTag, state.timeOffsetSec))
                    }
                    if (model.hasPetHouse && model.petRow.kind == RowKind.IDLE &&
                        topRows.none { it.name == model.petRow.name }
                    ) {
                        add(ListEntry.Item(model.petRow, activeTag, state.timeOffsetSec))
                    }
                } else {
                    urgentBanner?.let { add(ListEntry.AlertBanner(it)) }
                    val goblin = if (model.goblinWorking) strings.goblinPlus else ""
                    add(ListEntry.Section(model.buildersLabel + goblin))
                    val builderRows = model.builderRows.ifEmpty {
                        listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings))
                    }
                    builderRows.forEach { add(ListEntry.Item(it, activeTag, state.timeOffsetSec)) }

                    if (model.hasLaboratory) {
                        add(ListEntry.Section(strings.labSection))
                        model.labRows.forEach { add(ListEntry.Item(it, activeTag, state.timeOffsetSec)) }
                    }

                    if (model.hasPetHouse) {
                        add(ListEntry.Section(strings.petsSection))
                        add(ListEntry.Item(model.petRow, activeTag, state.timeOffsetSec))
                    }

                    if (model.hasBuilderBase) {
                        add(ListEntry.Section(model.bbBuildersLabel))
                        val bbRows = model.bbBuilderRows.ifEmpty {
                            listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDER_HALL, strings))
                        }
                        bbRows.forEach { add(ListEntry.Item(it, activeTag, state.timeOffsetSec)) }

                        if (model.hasStarLaboratory) {
                            add(ListEntry.Section(strings.starLabSection))
                            add(ListEntry.Item(model.bbLabRow, activeTag, state.timeOffsetSec))
                        }
                    }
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
                    live = true,
                    style = countdownStyle,
                    nowMs = TimeCalibration.effectiveNowMs(System.currentTimeMillis(), entry.timeOffsetSec),
                    elapsed = SystemClock.elapsedRealtime(),
                    widgetId = widgetId,
                    useFillInIntent = true,
                    accountTag = entry.accountTag,
                )
                is ListEntry.AlertBanner -> renderer.renderAlertBannerRow(
                    alert = entry.alert,
                    widgetId = widgetId,
                    useFillInIntent = true,
                )
            }
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 3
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
