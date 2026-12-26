package com.kuswa.clashtimer.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.util.LruCache
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import com.kuswa.clashtimer.MainActivity
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AlertSeverity
import com.kuswa.clashtimer.core.AlertTarget
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.Finish
import com.kuswa.clashtimer.core.OnlineAccountSnapshot
import com.kuswa.clashtimer.core.PriorityAlert
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.sync.SyncActivity
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class WidgetAccountTab(
    val tag: String,
    val nickname: String,
    val shortSub: String,
    val active: Boolean,
    val hasUrgent: Boolean = false,
    val urgencyCrit: Boolean = false,
)

enum class WidgetRowLayoutKind {
    FAST_STATIC,
    DONE,
    RICH,
    WARN,
}

/** Maps one or more [WidgetModel]s onto the unified scrollable layout `widget_root_scrollable.xml`. */
class WidgetRenderer(private val context: Context) {

    private val pkg = context.packageName
    private val icons = WidgetIcons.get(context)
    private val density = context.resources.displayMetrics.density

    fun render(
        model: WidgetModel,
        @Suppress("UNUSED_PARAMETER") liveCountdown: Boolean,
        @Suppress("UNUSED_PARAMETER") options: Bundle?,
        @Suppress("UNUSED_PARAMETER") style: CountdownStyle = CountdownStyle.TIME_LEFT,
        config: WidgetConfig = WidgetConfig(0),
    ): RemoteViews = renderSingleWithSwitcher(model, config, availableCount = 1)

    fun renderSingleWithSwitcher(
        model: WidgetModel,
        config: WidgetConfig = WidgetConfig(0),
        availableCount: Int = 1,
        accountTabs: List<WidgetAccountTab> = emptyList(),
        needsPaging: Boolean = false,
        online: OnlineAccountSnapshot? = null,
        listEntries: List<WidgetListEntry> = emptyList(),
        countdownStyle: CountdownStyle = CountdownStyle.TIME_LEFT,
        nowMs: Long = System.currentTimeMillis(),
        activeAccountTag: String? = model.accountTag,
    ): RemoteViews {
        val wid = config.widgetId
        val strings = model.strings
        val panelBg = when (config.themeStyle) {
            WidgetThemeStyle.DARK_SLATE -> R.drawable.widget_panel_dark
            WidgetThemeStyle.COMPACT_TOP3 -> R.drawable.widget_panel_compact
            WidgetThemeStyle.CLASSIC_WOOD -> R.drawable.widget_panel
        }
        val rv = RemoteViews(pkg, R.layout.widget_root_scrollable)
        rv.setInt(R.id.panel, "setBackgroundResource", panelBg)
        val sync = syncIntent()
        val openDashboard = openAppIntent(wid, startTab = "DASHBOARD")
        val openSettings = openAppIntent(wid, startTab = "SETTINGS")
        rv.setOnClickPendingIntent(R.id.header_title_group, openDashboard)
        rv.setOnClickPendingIntent(R.id.open_app_button, openSettings)
        rv.setOnClickPendingIntent(R.id.sync_button, sync)
        rv.setTextViewText(R.id.open_app_text, context.getString(R.string.widget_open_app_btn))
        rv.setTextViewText(R.id.sync_text, context.getString(R.string.widget_sync_btn))
        rv.setTextViewText(R.id.empty_hint, context.getString(R.string.widget_empty_hint))
        rv.setTextViewText(R.id.who, title(model))

        renderAccountTabs(rv, wid, accountTabs, needsPaging, availableCount)

        if (!model.hasData) {
            rv.setViewVisibility(R.id.header_sub, View.GONE)
            rv.setViewVisibility(R.id.idle_badge, View.GONE)
            rv.setViewVisibility(R.id.priority_strip, View.GONE)
            rv.setViewVisibility(R.id.widget_list, View.GONE)
            rv.setViewVisibility(R.id.footer, View.GONE)
            rv.setViewVisibility(R.id.empty, View.VISIBLE)
            rv.setOnClickPendingIntent(R.id.empty, sync)
            rv.setTextViewText(R.id.empty_text, if (model.syncFailed) strings.syncFailed else strings.noData)
            return rv
        }

        rv.setViewVisibility(R.id.empty, View.GONE)
        rv.setViewVisibility(R.id.widget_list, View.VISIBLE)
        rv.setViewVisibility(R.id.footer, View.VISIBLE)

        val updateLabel = model.exportedAt?.let { formatUpdateLabel(it, multi = false, strings = strings) }
        val subText = listOfNotNull(
            model.accountTag?.takeIf { it.isNotBlank() },
            online?.player?.clan?.name?.takeIf { it.isNotBlank() },
            updateLabel,
        ).joinToString(" · ")
        if (subText.isNotEmpty()) {
            rv.setViewVisibility(R.id.header_sub, View.VISIBLE)
            rv.setTextViewText(R.id.header_sub, subText)
        } else {
            rv.setViewVisibility(R.id.header_sub, View.GONE)
        }

        val hasAlerts = renderPriorityStrip(rv, wid, model, online, strings)

        val idleCount = model.idleBuildersCount
        rv.setViewVisibility(R.id.idle_badge, if (!hasAlerts && idleCount > 0) View.VISIBLE else View.GONE)
        if (!hasAlerts && idleCount > 0) {
            rv.setTextViewText(R.id.idle_badge, strings.freeBadge(idleCount))
        }

        rv.setTextViewText(R.id.foot_line1, model.footerLeft.firstOrNull()?.text ?: "")
        rv.setTextViewText(R.id.foot_right, model.footerRight)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setRemoteAdapter(
                R.id.widget_list,
                buildCollectionItems(
                    entries = listEntries,
                    widgetId = wid,
                    activeAccountTag = activeAccountTag,
                    countdownStyle = countdownStyle,
                    nowMs = nowMs,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            rv.setRemoteAdapter(R.id.widget_list, ClashWidgetListService.serviceIntent(context, wid))
        }
        rv.setPendingIntentTemplate(R.id.widget_list, tapTemplateIntent(wid))
        return rv
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun buildCollectionItems(
        entries: List<WidgetListEntry>,
        widgetId: Int,
        activeAccountTag: String?,
        countdownStyle: CountdownStyle,
        nowMs: Long,
    ): RemoteViews.RemoteCollectionItems {
        val builder = RemoteViews.RemoteCollectionItems.Builder()
            .setHasStableIds(true)
            .setViewTypeCount(6)
        val elapsed = SystemClock.elapsedRealtime()
        entries.forEachIndexed { position, entry ->
            val view = when (entry) {
                is WidgetListEntry.Section -> RemoteViews(pkg, R.layout.widget_list_section).apply {
                    setTextViewText(R.id.section_title, entry.title)
                }
                is WidgetListEntry.Item -> renderRow(
                    model = entry.row,
                    compact = true,
                    live = true,
                    style = countdownStyle,
                    nowMs = TimeCalibration.effectiveNowMs(nowMs, entry.timeOffsetSec),
                    elapsed = elapsed,
                    widgetId = widgetId,
                    useFillInIntent = true,
                    attachEmptyFillIn = false,
                    accountTag = entry.accountTag,
                )
                is WidgetListEntry.AlertBanner -> renderAlertBannerRow(
                    alert = entry.alert,
                    widgetId = widgetId,
                    useFillInIntent = true,
                )
            }
            builder.addItem(WidgetListEntries.stableItemId(activeAccountTag, entry, position), view)
        }
        return builder.build()
    }

    private fun renderPriorityStrip(
        rv: RemoteViews,
        widgetId: Int,
        model: WidgetModel,
        online: OnlineAccountSnapshot?,
        strings: CoreStrings,
    ): Boolean {
        val alerts = PriorityAlerts.evaluate(model, online, System.currentTimeMillis() / 1000, strings).take(3)
        val chipIds = listOf(R.id.alert_chip_0, R.id.alert_chip_1, R.id.alert_chip_2)
        if (alerts.isEmpty()) {
            rv.setViewVisibility(R.id.priority_strip, View.GONE)
            for (id in chipIds) rv.setViewVisibility(id, View.GONE)
            return false
        }
        rv.setViewVisibility(R.id.priority_strip, View.VISIBLE)
        for (i in chipIds.indices) {
            val chipId = chipIds[i]
            val alert = alerts.getOrNull(i)
            if (alert == null) {
                rv.setViewVisibility(chipId, View.GONE)
            } else {
                rv.setViewVisibility(chipId, View.VISIBLE)
                rv.setTextViewText(chipId, alert.shortChipText)
                val (bgRes, textColor) = alertStyle(alert.severity)
                rv.setInt(chipId, "setBackgroundResource", bgRes)
                rv.setTextColor(chipId, textColor)
                val startTab = if (alert.target == AlertTarget.WAR || alert.target == AlertTarget.RAID) "WAR" else "DASHBOARD"
                rv.setOnClickPendingIntent(
                    chipId,
                    openAppIntent(widgetId, startTab = startTab, codeKey = "chip_$i"),
                )
            }
        }
        return true
    }

    private fun alertStyle(severity: AlertSeverity): Pair<Int, Int> = when (severity) {
        AlertSeverity.CRITICAL -> R.drawable.widget_alert_crit to COLOR_WHITE
        AlertSeverity.WARNING -> R.drawable.widget_alert_warn to COLOR_TAB_ACTIVE_NAME
        AlertSeverity.READY -> R.drawable.widget_alert_ok to COLOR_WHITE
        AlertSeverity.INFO -> R.drawable.widget_alert_info to COLOR_WHITE
    }

    /** Renders a compact War/CWL or Capital Raid banner row for [ClashWidgetListService]. */
    fun renderAlertBannerRow(
        alert: PriorityAlert,
        widgetId: Int = 0,
        useFillInIntent: Boolean = true,
    ): RemoteViews {
        val v = RemoteViews(pkg, R.layout.widget_list_alert_row)
        val (bgRes, textColor) = alertStyle(alert.severity)
        val subColor = if (alert.severity == AlertSeverity.WARNING) COLOR_SYNC_TEXT else COLOR_ALERT_SUB_LIGHT
        v.setInt(R.id.alert_row_root, "setBackgroundResource", bgRes)
        v.setTextViewText(R.id.alert_row_title, alert.headline)
        v.setTextColor(R.id.alert_row_title, textColor)
        v.setTextViewText(R.id.alert_row_sub, alert.detail)
        v.setTextColor(R.id.alert_row_sub, subColor)
        v.setTextViewText(R.id.alert_row_cta, LocaleController.coreStrings(context).shortActionCta())
        v.setTextColor(R.id.alert_row_cta, textColor)
        val startTab = if (alert.target == AlertTarget.WAR || alert.target == AlertTarget.RAID) "WAR" else "DASHBOARD"
        if (useFillInIntent) {
            v.setOnClickFillInIntent(R.id.alert_row_root, tapFillInIntent(ClashWidgetReceiver.ACTION_OPEN_TAB, startTab, widgetId))
        } else {
            v.setOnClickPendingIntent(R.id.alert_row_root, openAppIntent(widgetId, startTab = startTab, codeKey = "banner_${alert.id}"))
        }
        return v
    }

    private fun renderAccountTabs(
        rv: RemoteViews,
        widgetId: Int,
        accountTabs: List<WidgetAccountTab>,
        needsPaging: Boolean,
        availableCount: Int,
    ) {
        if (availableCount <= 1 || accountTabs.size <= 1) {
            rv.setViewVisibility(R.id.account_tabs_bar, View.GONE)
            return
        }
        rv.setViewVisibility(R.id.account_tabs_bar, View.VISIBLE)
        if (needsPaging) {
            rv.setViewVisibility(R.id.account_tab_prev, View.VISIBLE)
            rv.setViewVisibility(R.id.account_tab_next, View.VISIBLE)
            rv.setOnClickPendingIntent(R.id.account_tab_prev, tapIntent(WidgetActions.TAB_PAGE, "prev", widgetId))
            rv.setOnClickPendingIntent(R.id.account_tab_next, tapIntent(WidgetActions.TAB_PAGE, "next", widgetId))
        } else {
            rv.setViewVisibility(R.id.account_tab_prev, View.GONE)
            rv.setViewVisibility(R.id.account_tab_next, View.GONE)
        }
        val slots = listOf(
            Triple(R.id.account_tab_0, R.id.account_tab_name_0, R.id.account_tab_sub_0),
            Triple(R.id.account_tab_1, R.id.account_tab_name_1, R.id.account_tab_sub_1),
            Triple(R.id.account_tab_2, R.id.account_tab_name_2, R.id.account_tab_sub_2),
            Triple(R.id.account_tab_3, R.id.account_tab_name_3, R.id.account_tab_sub_3),
        )
        for (i in slots.indices) {
            val (containerId, nameId, subId) = slots[i]
            val tab = accountTabs.getOrNull(i)
            if (tab == null) {
                rv.setViewVisibility(containerId, View.GONE)
            } else {
                rv.setViewVisibility(containerId, View.VISIBLE)
                rv.setInt(
                    containerId,
                    "setBackgroundResource",
                    if (tab.active) R.drawable.widget_tab_active else R.drawable.widget_tab_inactive,
                )
                val nameText: CharSequence = if (tab.hasUrgent) {
                    val dotColor = when {
                        tab.active && tab.urgencyCrit -> COLOR_DOT_ACTIVE_CRIT
                        tab.active -> COLOR_DOT_ACTIVE_WARN
                        tab.urgencyCrit -> COLOR_DOT_INACTIVE_CRIT
                        else -> COLOR_GOLD
                    }
                    SpannableStringBuilder("● ").apply {
                        setSpan(ForegroundColorSpan(dotColor), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        append(tab.nickname)
                    }
                } else {
                    tab.nickname
                }
                rv.setTextViewText(nameId, nameText)
                rv.setTextColor(nameId, if (tab.active) COLOR_TAB_ACTIVE_NAME else COLOR_TAB_INACTIVE_NAME)
                rv.setTextViewText(subId, tab.shortSub)
                rv.setTextColor(subId, if (tab.active) COLOR_TAB_ACTIVE_SUB else COLOR_TAB_INACTIVE_SUB)
                rv.setOnClickPendingIntent(
                    containerId,
                    tapIntent(WidgetActions.SWITCH_ACCOUNT, "slot$i", widgetId, accountTag = tab.tag),
                )
            }
        }
    }

    fun renderRow(
        model: WidgetRow,
        compact: Boolean,
        live: Boolean,
        style: CountdownStyle,
        nowMs: Long,
        elapsed: Long,
        widgetId: Int = 0,
        useFillInIntent: Boolean = false,
        accountTag: String? = null,
        attachEmptyFillIn: Boolean = true,
    ): RemoteViews {
        // The model already marks a row done Finish.GRACE_SEC early. This also covers a model built a
        // moment before this render, so a chronometer is never started at or past its finish.
        val row = if (model.kind == RowKind.RUNNING && model.finishAt != null && Finish.isDone(model.finishAt, nowMs / 1000)) {
            model.copy(kind = RowKind.COMPLETED, button = RowButton.NONE, remaining = 0, progress = 1f)
        } else {
            model
        }
        val iconPx = ((if (compact) 20 else 24) * density).roundToInt()
        val ticking = live && style == CountdownStyle.TIME_LEFT && row.kind == RowKind.RUNNING
        val segment = if (ticking) row.finishAt?.let { Countdown.segment(it, nowMs) } else null

        if (compact) {
            return when (classifyCompactRow(row, hasTickingSegment = segment != null)) {
                WidgetRowLayoutKind.DONE -> renderCompactDoneRow(row, iconPx)
                WidgetRowLayoutKind.FAST_STATIC -> renderCompactFastStaticRow(
                    row = row,
                    iconPx = iconPx,
                    style = style,
                    widgetId = widgetId,
                    useFillInIntent = useFillInIntent,
                    accountTag = accountTag,
                    attachEmptyFillIn = attachEmptyFillIn,
                )
                WidgetRowLayoutKind.RICH -> renderCompactRichOrWarnRow(
                    layoutRes = R.layout.widget_row_compact,
                    isWarn = false,
                    row = row,
                    iconPx = iconPx,
                    style = style,
                    segment = segment,
                    elapsed = elapsed,
                    widgetId = widgetId,
                    useFillInIntent = useFillInIntent,
                    accountTag = accountTag,
                    attachEmptyFillIn = attachEmptyFillIn,
                )
                WidgetRowLayoutKind.WARN -> renderCompactRichOrWarnRow(
                    layoutRes = R.layout.widget_row_compact_warn,
                    isWarn = true,
                    row = row,
                    iconPx = iconPx,
                    style = style,
                    segment = segment,
                    elapsed = elapsed,
                    widgetId = widgetId,
                    useFillInIntent = useFillInIntent,
                    accountTag = accountTag,
                    attachEmptyFillIn = attachEmptyFillIn,
                )
            }
        }

        val v = RemoteViews(pkg, R.layout.widget_row)
        bindRowIcon(v, row, iconPx)
        if (row.goblin) {
            v.setViewVisibility(R.id.row_goblin, View.VISIBLE)
            v.setTextViewText(R.id.row_goblin_text, row.strings.goblinTag)
            val goblinResId = icons.drawableResId("goblin")
            if (goblinResId != 0) {
                v.setImageViewResource(R.id.row_goblin_icon, goblinResId)
                v.setViewVisibility(R.id.row_goblin_icon, View.VISIBLE)
            } else {
                val goblinBmp = icons.bitmap("goblin", (11 * density).roundToInt())
                if (goblinBmp != null) {
                    v.setImageViewBitmap(R.id.row_goblin_icon, goblinBmp)
                    v.setViewVisibility(R.id.row_goblin_icon, View.VISIBLE)
                } else {
                    v.setViewVisibility(R.id.row_goblin_icon, View.GONE)
                }
            }
        } else {
            v.setViewVisibility(R.id.row_goblin, View.GONE)
        }
        v.setTextViewText(R.id.row_name, row.name)
        val level = row.levelText?.takeIf { row.kind == RowKind.RUNNING }
        v.setViewVisibility(R.id.row_arrow, if (level != null && row.showArrow) View.VISIBLE else View.GONE)
        if (level != null) {
            v.setViewVisibility(R.id.row_level, View.VISIBLE)
            v.setTextViewText(R.id.row_level, level)
        } else {
            v.setViewVisibility(R.id.row_level, View.GONE)
        }

        when (row.kind) {
            RowKind.RUNNING -> {
                val pct = (row.progress * 1000).roundToInt()
                val waste = row.wasteWarning
                v.setViewVisibility(R.id.row_check, View.GONE)
                if (waste != null) {
                    v.setInt(R.id.row, "setBackgroundResource", R.drawable.row_slot_warn)
                    v.setViewVisibility(R.id.row_fill, View.GONE)
                    v.setViewVisibility(R.id.row_fill_warn, View.VISIBLE)
                    v.setProgressBar(R.id.row_fill_warn, 1000, pct, false)
                    v.setViewVisibility(R.id.row_waste_badge, View.VISIBLE)
                    v.setTextViewText(R.id.row_waste_badge, waste.badgeText)
                } else {
                    v.setViewVisibility(R.id.row_fill, View.VISIBLE)
                    v.setProgressBar(R.id.row_fill, 1000, pct, false)
                    v.setViewVisibility(R.id.row_fill_warn, View.GONE)
                    v.setViewVisibility(R.id.row_waste_badge, View.GONE)
                }
                v.setViewVisibility(R.id.row_clock, View.VISIBLE)
                if (segment != null) {
                    v.setViewVisibility(R.id.row_chrono, View.VISIBLE)
                    v.setViewVisibility(R.id.row_text, View.GONE)
                    v.setChronometer(R.id.row_chrono, elapsed + segment.chronometerMs, segment.format, true)
                    v.setChronometerCountDown(R.id.row_chrono, true)
                } else {
                    v.setChronometer(R.id.row_chrono, elapsed, null, false)
                    v.setViewVisibility(R.id.row_chrono, View.GONE)
                    v.setViewVisibility(R.id.row_text, View.VISIBLE)
                    v.setTextViewText(R.id.row_text, row.statusText(style))
                }
            }
            RowKind.COMPLETED, RowKind.IDLE -> {
                v.setViewVisibility(R.id.row_fill, View.GONE)
                v.setViewVisibility(R.id.row_fill_warn, View.GONE)
                v.setViewVisibility(R.id.row_waste_badge, View.GONE)
                v.setInt(R.id.row, "setBackgroundResource", R.drawable.row_done)
                v.setViewVisibility(R.id.row_clock, View.GONE)
                v.setChronometer(R.id.row_chrono, elapsed, null, false)
                v.setViewVisibility(R.id.row_chrono, View.GONE)
                v.setViewVisibility(R.id.row_text, View.VISIBLE)
                v.setTextViewText(R.id.row_text, row.staticStatus)
                v.setViewVisibility(R.id.row_check, if (row.kind == RowKind.COMPLETED) View.VISIBLE else View.GONE)
            }
        }

        bindHelperButton(v, row, compact = false, widgetId = widgetId, useFillInIntent = useFillInIntent, accountTag = accountTag, attachEmptyFillIn = attachEmptyFillIn)
        return v
    }

    private fun renderCompactDoneRow(row: WidgetRow, iconPx: Int): RemoteViews {
        val v = RemoteViews(pkg, R.layout.widget_row_compact_done)
        bindRowIcon(v, row, iconPx)
        v.setTextViewText(R.id.row_name, row.name)
        v.setTextViewText(R.id.row_text, row.staticStatus)
        if (row.kind == RowKind.COMPLETED) {
            v.setViewVisibility(R.id.row_check, View.VISIBLE)
        }
        return v
    }

    private fun renderCompactFastStaticRow(
        row: WidgetRow,
        iconPx: Int,
        style: CountdownStyle,
        widgetId: Int,
        useFillInIntent: Boolean,
        accountTag: String?,
        attachEmptyFillIn: Boolean,
    ): RemoteViews {
        val v = RemoteViews(pkg, R.layout.widget_row_compact_fast)
        bindRowIcon(v, row, iconPx)
        v.setTextViewText(R.id.row_name, buildStyledName(row))
        v.setProgressBar(R.id.row_fill, 1000, (row.progress * 1000).roundToInt(), false)
        v.setTextViewText(R.id.row_text, row.statusText(style))
        if (row.button == RowButton.LINK && row.jobKey != null) {
            if (useFillInIntent) {
                v.setOnClickFillInIntent(R.id.row_btn, tapFillInIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            } else {
                v.setOnClickPendingIntent(R.id.row_btn, tapIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            }
        } else {
            v.setViewVisibility(R.id.row_btn, View.INVISIBLE)
            if (useFillInIntent && attachEmptyFillIn) {
                v.setOnClickFillInIntent(R.id.row_btn, Intent())
            }
        }
        return v
    }

    private fun renderCompactRichOrWarnRow(
        layoutRes: Int,
        isWarn: Boolean,
        row: WidgetRow,
        iconPx: Int,
        style: CountdownStyle,
        segment: Countdown.Segment?,
        elapsed: Long,
        widgetId: Int,
        useFillInIntent: Boolean,
        accountTag: String?,
        attachEmptyFillIn: Boolean,
    ): RemoteViews {
        val v = RemoteViews(pkg, layoutRes)
        bindRowIcon(v, row, iconPx)
        if (row.goblin) {
            v.setViewVisibility(R.id.row_goblin, View.VISIBLE)
            v.setTextViewText(R.id.row_goblin_text, row.strings.goblinTag)
            val goblinResId = icons.drawableResId("goblin")
            if (goblinResId != 0) {
                v.setImageViewResource(R.id.row_goblin_icon, goblinResId)
                v.setViewVisibility(R.id.row_goblin_icon, View.VISIBLE)
            } else {
                val goblinBmp = icons.bitmap("goblin", (11 * density).roundToInt())
                if (goblinBmp != null) {
                    v.setImageViewBitmap(R.id.row_goblin_icon, goblinBmp)
                    v.setViewVisibility(R.id.row_goblin_icon, View.VISIBLE)
                }
            }
        }
        v.setTextViewText(R.id.row_name, row.name)
        val level = row.levelText
        if (level != null) {
            if (!row.showArrow) v.setViewVisibility(R.id.row_arrow, View.GONE)
            v.setTextViewText(R.id.row_level, level)
        } else {
            v.setViewVisibility(R.id.row_arrow, View.GONE)
            v.setViewVisibility(R.id.row_level, View.GONE)
        }
        val pct = (row.progress * 1000).roundToInt()
        if (isWarn) {
            v.setProgressBar(R.id.row_fill_warn, 1000, pct, false)
            row.wasteWarning?.let { v.setTextViewText(R.id.row_waste_badge, it.badgeText) }
        } else {
            v.setProgressBar(R.id.row_fill, 1000, pct, false)
        }
        if (segment != null) {
            v.setViewVisibility(R.id.row_chrono, View.VISIBLE)
            v.setViewVisibility(R.id.row_text, View.GONE)
            v.setChronometer(R.id.row_chrono, elapsed + segment.chronometerMs, segment.format, true)
            v.setChronometerCountDown(R.id.row_chrono, true)
        } else {
            v.setTextViewText(R.id.row_text, row.statusText(style))
        }
        bindHelperButton(v, row, compact = true, widgetId = widgetId, useFillInIntent = useFillInIntent, accountTag = accountTag, attachEmptyFillIn = attachEmptyFillIn)
        return v
    }

    private fun bindRowIcon(v: RemoteViews, row: WidgetRow, iconPx: Int) {
        for (id in row.iconIds) {
            val key = id.toString()
            if (icons.userIcon(key) != null) {
                val userBmp = icons.bitmap(key, iconPx)
                if (userBmp != null) {
                    v.setImageViewBitmap(R.id.row_icon, userBmp)
                    return
                }
            }
            val resId = icons.drawableResId(key)
            if (resId != 0) {
                v.setImageViewResource(R.id.row_icon, resId)
                return
            }
            val bmp = icons.bitmap(key, iconPx)
            if (bmp != null) {
                v.setImageViewBitmap(R.id.row_icon, bmp)
                return
            }
        }
        v.setImageViewResource(R.id.row_icon, fallbackDrawable(row.fallbackIcon))
    }

    private fun buildStyledName(row: WidgetRow): CharSequence {
        val level = row.levelText ?: return row.name
        val sb = SpannableStringBuilder(row.name)
        val sepStart = sb.length
        sb.append(if (row.showArrow) " → " else " ")
        if (row.showArrow) {
            sb.setSpan(ForegroundColorSpan(COLOR_ARROW_GREEN), sepStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(AbsoluteSizeSpan(10, true), sepStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val lvlStart = sb.length
        sb.append(level)
        sb.setSpan(ForegroundColorSpan(COLOR_LEVEL_CREAM), lvlStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(AbsoluteSizeSpan(10, true), lvlStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb
    }

    private fun bindHelperButton(
        v: RemoteViews,
        row: WidgetRow,
        compact: Boolean,
        widgetId: Int,
        useFillInIntent: Boolean,
        accountTag: String?,
        attachEmptyFillIn: Boolean,
    ) {
        if (row.button != RowButton.NONE && row.jobKey != null) {
            if (useFillInIntent) {
                v.setOnClickFillInIntent(R.id.row_btn, tapFillInIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            } else {
                v.setOnClickPendingIntent(R.id.row_btn, tapIntent(WidgetActions.HELPER, row.jobKey, widgetId, accountTag))
            }
        } else if (useFillInIntent && attachEmptyFillIn) {
            v.setOnClickFillInIntent(R.id.row_btn, Intent())
        }
        if (row.helperRecurrent && (row.button == RowButton.APPRENTICE || row.button == RowButton.LAB_ASSISTANT)) {
            v.setViewVisibility(R.id.row_recurrent, View.VISIBLE)
        }
        when (row.button) {
            RowButton.NONE -> {
                v.setViewVisibility(R.id.row_btn, View.INVISIBLE)
            }
            RowButton.LINK -> {
                // XML defaults already match LINK (btn_plus background, white "+" text).
            }
            RowButton.APPRENTICE, RowButton.LAB_ASSISTANT -> {
                v.setInt(R.id.row_btn, "setBackgroundResource", R.drawable.btn_helper)
                val name = if (row.button == RowButton.APPRENTICE) "apprentice" else "lab_assistant"
                val hasUser = icons.userIcon(name) != null
                val resId = if (hasUser) 0 else icons.drawableResId(name)
                if (resId != 0) {
                    v.setImageViewResource(R.id.row_btn_icon, resId)
                    v.setViewVisibility(R.id.row_btn_icon, View.VISIBLE)
                    v.setViewVisibility(R.id.row_btn_text, View.GONE)
                } else {
                    val badge = icons.bitmap(name, ((if (compact) 19 else 22) * density).roundToInt())
                    if (badge != null) {
                        v.setImageViewBitmap(R.id.row_btn_icon, badge)
                        v.setViewVisibility(R.id.row_btn_icon, View.VISIBLE)
                        v.setViewVisibility(R.id.row_btn_text, View.GONE)
                    } else {
                        v.setTextViewText(R.id.row_btn_text, "H")
                        v.setTextColor(R.id.row_btn_text, COLOR_SYNC_TEXT)
                        v.setTextViewTextSize(R.id.row_btn_text, android.util.TypedValue.COMPLEX_UNIT_DIP, 10f)
                    }
                }
            }
        }
    }

    @DrawableRes
    private fun fallbackDrawable(icon: FallbackIcon): Int = when (icon) {
        FallbackIcon.BUILDING -> R.drawable.ic_cat_building
        FallbackIcon.TROOP -> R.drawable.ic_cat_troop
        FallbackIcon.SQUAD -> R.drawable.ic_cat_squad
        FallbackIcon.SPELL -> R.drawable.ic_cat_spell
        FallbackIcon.PET -> R.drawable.ic_cat_pet
    }

    private fun tapUri(action: String, arg: String, widgetId: Int, accountTag: String? = null): Uri =
        Uri.Builder().scheme("clashtimer").authority("tap").appendPath(action).appendPath(arg)
            .apply {
                if (widgetId != 0) appendQueryParameter("wid", widgetId.toString())
                if (!accountTag.isNullOrBlank()) appendQueryParameter("tag", accountTag)
            }
            .build()

    private fun tapFillInIntent(action: String, arg: String, widgetId: Int, accountTag: String? = null): Intent =
        Intent().setData(tapUri(action, arg, widgetId, accountTag))

    private fun tapTemplateIntent(widgetId: Int): PendingIntent {
        val intent = Intent(context, ClashWidgetReceiver::class.java).setAction(ClashWidgetReceiver.ACTION_TAP)
        val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context, TapCodes.requestCode("list", "template", widgetId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutability,
        )
    }

    /**
     * Broadcast to [ClashWidgetReceiver] for a button tap, handled in the background (no activity, no popup).
     * Every button gets its own PendingIntent: a distinct URI (widget + action + argument) and a distinct request
     * code, so no two buttons or rows can ever share or overwrite each other's intent.
     */
    private fun tapIntent(action: String, arg: String, widgetId: Int = 0, accountTag: String? = null): PendingIntent {
        val uri = tapUri(action, arg, widgetId, accountTag)
        val intent = Intent(context, ClashWidgetReceiver::class.java)
            .setAction(ClashWidgetReceiver.ACTION_TAP)
            .setData(uri)
            .putExtra(ClashWidgetReceiver.EXTRA_TAP_ACTION, action)
            .putExtra(ClashWidgetReceiver.EXTRA_TAP_ARG, arg)
            .apply {
                if (widgetId != 0) putExtra(ClashWidgetReceiver.EXTRA_TAP_WIDGET_ID, widgetId)
                if (!accountTag.isNullOrBlank()) putExtra(ClashWidgetReceiver.EXTRA_TAP_TAG, accountTag)
            }
        val codeArg = if (action == WidgetActions.SWITCH_ACCOUNT && !accountTag.isNullOrBlank()) {
            "$arg/$accountTag"
        } else {
            arg
        }
        return PendingIntent.getBroadcast(
            context, TapCodes.requestCode(action, codeArg, widgetId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Player name + small gold `TH18` (account switching lives in the bottom tab bar). */
    private fun title(model: WidgetModel): CharSequence {
        val sb = SpannableStringBuilder(model.playerName)
        val badge = when {
            model.townHall != null -> " TH${model.townHall}"
            model.builderHall != null -> " BH${model.builderHall}"
            else -> null
        }
        badge?.let { text ->
            val start = sb.length
            sb.append(text)
            sb.setSpan(AbsoluteSizeSpan(12, true), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(COLOR_GOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun syncIntent(): PendingIntent {
        val intent = SyncActivity.intent(context, SyncActivity.SOURCE_WIDGET)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(
        widgetId: Int,
        startTab: String = "DASHBOARD",
        codeKey: String = "app_$startTab",
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_START_TAB, startTab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            TapCodes.requestCode("open", codeKey, widgetId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val COLOR_GOLD = 0xFFFFD24A.toInt()
        private const val COLOR_SYNC_TEXT = 0xFF5A3500.toInt()
        private const val COLOR_TAB_ACTIVE_NAME = 0xFF3A2008.toInt()
        private const val COLOR_TAB_ACTIVE_SUB = 0xFF664010.toInt()
        private const val COLOR_TAB_INACTIVE_NAME = 0xFFFFF7E6.toInt()
        private const val COLOR_TAB_INACTIVE_SUB = 0xFFC4AF92.toInt()
        private const val COLOR_ALERT_SUB_LIGHT = 0xFFFFF7E6.toInt()
        private const val COLOR_DOT_ACTIVE_CRIT = 0xFFA81810.toInt()
        private const val COLOR_DOT_ACTIVE_WARN = 0xFF7A4200.toInt()
        private const val COLOR_DOT_INACTIVE_CRIT = 0xFFFF6B5E.toInt()
        private const val COLOR_ARROW_GREEN = 0xFF8BE858.toInt()
        private const val COLOR_LEVEL_CREAM = 0xFFFFF7E6.toInt()

        fun classifyCompactRow(row: WidgetRow, hasTickingSegment: Boolean): WidgetRowLayoutKind = when {
            row.kind == RowKind.COMPLETED || row.kind == RowKind.IDLE -> WidgetRowLayoutKind.DONE
            row.wasteWarning != null -> WidgetRowLayoutKind.WARN
            !hasTickingSegment && !row.goblin && (row.button == RowButton.LINK || row.button == RowButton.NONE) ->
                WidgetRowLayoutKind.FAST_STATIC
            else -> WidgetRowLayoutKind.RICH
        }

        private val CLOCK_TODAY: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        private val CLOCK_OTHER_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

        fun formatUpdateClock(epochSec: Long): String {
            val zone = ZoneId.systemDefault()
            val zdt = Instant.ofEpochSecond(epochSec).atZone(zone)
            val today = LocalDate.now(zone)
            return if (zdt.toLocalDate() == today) CLOCK_TODAY.format(zdt) else CLOCK_OTHER_DAY.format(zdt)
        }

        fun formatUpdateLabel(epochSec: Long, @Suppress("UNUSED_PARAMETER") multi: Boolean, strings: CoreStrings): String =
            strings.updatedAtLabel(formatUpdateClock(epochSec))
    }
}

/**
 * Icons from `assets/icons/` (64×64 WebP made by tools/gen_icons.cjs; see tools/icon_checklist.txt),
 * scaled to their on-screen size and cached. A hand-added `<name>.png` works too.
 */
class WidgetIcons private constructor(private val context: Context) {

    /** File names present in `assets/icons/`. */
    val available: Set<String> by lazy {
        runCatching { context.assets.list("icons")?.toSet() }.getOrNull() ?: emptySet()
    }

    private val cache = LruCache<String, Bitmap>(320)
    private val resIdCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Icons the player picked on the "Unknown items" screen: `files/user_icons/<id>.webp`. */
    private val userDir: File get() = File(context.filesDir, USER_DIR)

    fun hasBundled(name: String): Boolean = EXTENSIONS.any { "$name.$it" in available }

    fun userIcon(name: String): File? = File(userDir, "$name.webp").takeIf { it.isFile }

    @android.annotation.SuppressLint("DiscouragedApi")
    fun drawableResId(name: String): Int {
        val normalized = name.lowercase(Locale.ROOT)
        if (!VALID_RES_KEY.matches(normalized)) return 0
        resIdCache[normalized]?.let { return it }
        val resName = "wicon_$normalized"
        val res = context.resources
        var id = res.getIdentifier(resName, "drawable", context.packageName)
        if (id == 0 && context.packageName != "com.kuswa.clashtimer") {
            id = res.getIdentifier(resName, "drawable", "com.kuswa.clashtimer")
        }
        resIdCache[normalized] = id
        return id
    }

    /**
     * The player's icon for [name] if there is one (it beats the bundled one), else
     * `assets/icons/<name>.webp` (or `.png`), scaled to [sizePx]; null if there is neither.
     */
    fun bitmap(name: String, sizePx: Int): Bitmap? {
        val user = userIcon(name)
        val file = if (user != null) null else EXTENSIONS.map { "$name.$it" }.firstOrNull { it in available }
        if (user == null && file == null) return null
        val key = "${user?.path ?: file}@$sizePx"
        cache.get(key)?.let { return it }
        val decoded = runCatching {
            if (user != null) BitmapFactory.decodeFile(user.path)
            else context.assets.open("icons/$file").use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        val scaled = if (decoded.width == sizePx && decoded.height == sizePx) decoded else {
            val scale = sizePx.toFloat() / maxOf(decoded.width, decoded.height)
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).roundToInt().coerceAtLeast(1),
                (decoded.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
        }
        cache.put(key, scaled)
        return scaled
    }

    /**
     * Saves [source] as the player's icon for [id]: centre-cropped to a square, scaled to 64×64 and
     * stored as WebP in app storage (no storage permission, nothing leaves the phone).
     */
    fun saveUserIcon(id: Int, source: Bitmap): Boolean {
        val side = minOf(source.width, source.height)
        if (side <= 0) return false
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val icon = Bitmap.createScaledBitmap(square, USER_ICON_PX, USER_ICON_PX, true)
        userDir.mkdirs()
        val tmp = File(userDir, "$id.webp.tmp")
        val ok = runCatching {
            tmp.outputStream().use { out ->
                @Suppress("DEPRECATION")
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSLESS
                else Bitmap.CompressFormat.WEBP
                icon.compress(format, 100, out)
            }
        }.getOrDefault(false) && tmp.renameTo(File(userDir, "$id.webp"))
        if (!ok) tmp.delete()
        cache.evictAll()
        return ok
    }

    fun deleteUserIcon(id: Int) {
        File(userDir, "$id.webp").delete()
        cache.evictAll()
    }

    companion object {
        private val EXTENSIONS = listOf("webp", "png")
        private val VALID_RES_KEY = Regex("^[a-z0-9_]+$")
        private const val USER_DIR = "user_icons"
        const val USER_ICON_PX = 64

        @Volatile private var instance: WidgetIcons? = null

        fun get(context: Context): WidgetIcons = instance ?: synchronized(this) {
            instance ?: WidgetIcons(context.applicationContext).also { instance = it }
        }
    }
}
