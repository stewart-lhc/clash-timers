package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.AlertTarget
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.PriorityAlert
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import kotlinx.coroutines.runBlocking

/**
 * Shared row entry model used by both API 31+ [RemoteViews.RemoteCollectionItems]
 * and the API 26–30 [ClashWidgetListService] fallback.
 */
sealed interface WidgetListEntry {
    val idKey: String

    data class Section(
        override val idKey: String,
        val title: String,
    ) : WidgetListEntry

    data class Item(
        override val idKey: String,
        val row: WidgetRow,
        val accountTag: String?,
        val timeOffsetSec: Long,
    ) : WidgetListEntry

    data class AlertBanner(
        override val idKey: String,
        val alert: PriorityAlert,
    ) : WidgetListEntry
}

object WidgetListEntries {
    private const val FNV_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325L
    private const val FNV_PRIME = 1099511628211L

    fun build(
        model: WidgetModel,
        config: WidgetConfig,
        activeTag: String?,
        state: AppState,
        now: Long,
        strings: CoreStrings,
    ): List<WidgetListEntry> {
        if (!model.hasData) return emptyList()

        val online = state.online
        val urgentBanner = if (online != null && (online.isWarActionNeeded(now) || online.isRaidActionNeeded(now))) {
            PriorityAlerts.evaluate(model, online, now, strings)
                .firstOrNull { it.target == AlertTarget.WAR || it.target == AlertTarget.RAID }
        } else {
            null
        }

        return buildList {
            if (config.themeStyle == WidgetThemeStyle.COMPACT_TOP3) {
                urgentBanner?.let { add(WidgetListEntry.AlertBanner("alert:${it.id}", it)) }
                add(WidgetListEntry.Section("sec:top3", strings.soonestTop3(model.buildersBusy, model.buildersTotal)))
                val topRows = model.top3Rows
                topRows.forEach { add(WidgetListEntry.Item("item:${it.jobKey ?: it.name}", it, activeTag, state.timeOffsetSec)) }
                if (model.hasLaboratory && model.labRow.kind == RowKind.IDLE &&
                    topRows.none { it.name == model.labRow.name }
                ) {
                    add(WidgetListEntry.Item("item:${model.labRow.jobKey ?: model.labRow.name}", model.labRow, activeTag, state.timeOffsetSec))
                }
                if (model.hasPetHouse && model.petRow.kind == RowKind.IDLE &&
                    topRows.none { it.name == model.petRow.name }
                ) {
                    add(WidgetListEntry.Item("item:${model.petRow.jobKey ?: model.petRow.name}", model.petRow, activeTag, state.timeOffsetSec))
                }
            } else {
                urgentBanner?.let { add(WidgetListEntry.AlertBanner("alert:${it.id}", it)) }
                val goblin = if (model.goblinWorking) strings.goblinPlus else ""
                add(WidgetListEntry.Section("sec:builders", model.buildersLabel + goblin))
                val builderRows = model.builderRows.ifEmpty {
                    listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings))
                }
                builderRows.forEach { add(WidgetListEntry.Item("item:${it.jobKey ?: it.name}", it, activeTag, state.timeOffsetSec)) }

                if (model.hasLaboratory) {
                    add(WidgetListEntry.Section("sec:lab", strings.labSection))
                    model.labRows.forEach { add(WidgetListEntry.Item("item:${it.jobKey ?: it.name}", it, activeTag, state.timeOffsetSec)) }
                }

                if (model.hasPetHouse) {
                    add(WidgetListEntry.Section("sec:pets", strings.petsSection))
                    add(WidgetListEntry.Item("item:${model.petRow.jobKey ?: model.petRow.name}", model.petRow, activeTag, state.timeOffsetSec))
                }

                if (model.hasBuilderBase) {
                    add(WidgetListEntry.Section("sec:bb_builders", model.bbBuildersLabel))
                    val bbRows = model.bbBuilderRows.ifEmpty {
                        listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDER_HALL, strings))
                    }
                    bbRows.forEach { add(WidgetListEntry.Item("item:${it.jobKey ?: it.name}", it, activeTag, state.timeOffsetSec)) }

                    if (model.hasStarLaboratory) {
                        add(WidgetListEntry.Section("sec:star_lab", strings.starLabSection))
                        add(WidgetListEntry.Item("item:${model.bbLabRow.jobKey ?: model.bbLabRow.name}", model.bbLabRow, activeTag, state.timeOffsetSec))
                    }
                }
            }
        }
    }

    /** Deterministic 64-bit FNV-1a ID avoiding `Long.MIN_VALUE` and `-1L` (`AdapterView.INVALID_ROW_ID`). */
    fun stableItemId(accountTag: String?, entry: WidgetListEntry, position: Int): Long {
        val raw = "${accountTag.orEmpty()}|${entry.idKey}|$position"
        var hash = FNV_OFFSET_BASIS
        for (ch in raw) {
            hash = hash xor ch.code.toLong()
            hash *= FNV_PRIME
        }
        return if (hash == Long.MIN_VALUE || hash == -1L) hash xor 0x5A5A5A5AL else hash
    }
}

/**
 * Legacy API 26–30 RemoteViewsService fallback for scrollable dual-village rows.
 * On API 31+, [WidgetRenderer] pushes [RemoteViews.RemoteCollectionItems] directly
 * to avoid `ServiceCollectionCache` bitmap leaks and double-push races.
 */
class ClashWidgetListService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        return Factory(applicationContext, widgetId)
    }

    private class Factory(
        private val context: Context,
        private val widgetId: Int,
    ) : RemoteViewsFactory {

        private var entries: List<WidgetListEntry> = emptyList()
        private var activeTag: String? = null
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
            val tag = config.resolvedActiveTag(accounts)
            activeTag = tag
            val state = tag?.let(accounts.byTag::get) ?: accounts.unsynced
            val effectiveSettings = settings.copy(
                playerName = if (tag != null) accounts.displayLabel(tag, settings.displayName(strings), strings)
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

            entries = WidgetListEntries.build(model, config, tag, state, now, strings)
        }

        override fun onDestroy() {
            entries = emptyList()
        }

        override fun getCount(): Int = entries.size

        override fun getViewAt(position: Int): RemoteViews {
            val entry = entries.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_list_section)
            return when (entry) {
                is WidgetListEntry.Section -> RemoteViews(context.packageName, R.layout.widget_list_section).apply {
                    setTextViewText(R.id.section_title, entry.title)
                }
                is WidgetListEntry.Item -> renderer.renderRow(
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
                is WidgetListEntry.AlertBanner -> renderer.renderAlertBannerRow(
                    alert = entry.alert,
                    widgetId = widgetId,
                    useFillInIntent = true,
                )
            }
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 3
        override fun getItemId(position: Int): Long {
            val entry = entries.getOrNull(position) ?: return position.toLong()
            return WidgetListEntries.stableItemId(activeTag, entry, position)
        }
        override fun hasStableIds(): Boolean = true
    }

    companion object {
        fun serviceIntent(context: Context, widgetId: Int): Intent =
            Intent(context, ClashWidgetListService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .setData(Uri.parse("clashtimer://widgetlist/$widgetId"))
    }
}
