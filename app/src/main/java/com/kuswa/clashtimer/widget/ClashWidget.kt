package com.kuswa.clashtimer.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import com.kuswa.clashtimer.MainActivity
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AccountNotices
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AlertSeverity
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.UpgradeTimes
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetSchedule
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.OnlineSyncManager
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.notify.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The home-screen widget, drawn with plain RemoteViews (not Glance) so it can use the Lilita One
 * font, Chronometer countdowns, progress bars and the design's drawables.
 * The class name is unchanged from the Glance version so a placed widget keeps working.
 *
 * Also the app's single broadcast entry point: widget button taps (step 5), the redraw and
 * finish alarms, and boot / app update / clock change, which all end in [WidgetUpdater.updateAll].
 */
class ClashWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context, "widget")

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context, "widget")

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK -> refresh(context, "widget")
            ACTION_FINISH -> refresh(context, "alarm")
            ACTION_ONLINE_SYNC -> onlineSync(context)
            ACTION_TAP -> tap(context, intent)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, ACTION_QUICKBOOT,
            -> refresh(context, "system")
            else -> super.onReceive(context, intent)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) = runAsync(context) {
        StateRepository(context.applicationContext).updateWidgetConfigs { it.removeWidgets(appWidgetIds.toList()) }
    }

    override fun onDisabled(context: Context) {
        WidgetAlarm.cancelRedraw(context)
        WidgetAlarm.cancelOnlineRefresh(context)
    }

    private fun refresh(context: Context, source: String) = runAsync(context) { WidgetUpdater.updateAll(context, source) }

    private fun onlineSync(context: Context) = runAsync(context) {
        val app = context.applicationContext
        val synced = runCatching { OnlineSyncManager.refreshAllStale(app, force = false) }.getOrDefault(0)
        if (synced == 0) {
            WidgetUpdater.updateAll(app, "online_alarm")
        }
    }

    /** A widget button: `clashtimer://tap/<action>/<arg>?wid=<id>&tag=<tag>` (with extra fallbacks). */
    private fun tap(context: Context, intent: Intent) {
        val segments = intent.data?.pathSegments.orEmpty()
        val action = segments.getOrNull(0) ?: intent.getStringExtra(EXTRA_TAP_ACTION) ?: return
        val arg = segments.getOrNull(1) ?: intent.getStringExtra(EXTRA_TAP_ARG) ?: return
        if (action == ACTION_OPEN_TAB) {
            val launch = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_START_TAB, arg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            runCatching { context.startActivity(launch) }
            return
        }
        val wid = intent.data?.getQueryParameter("wid")?.toIntOrNull()
            ?: intent.getIntExtra(EXTRA_TAP_WIDGET_ID, 0).takeIf { it != 0 }
        val rawTag = intent.data?.getQueryParameter("tag") ?: intent.getStringExtra(EXTRA_TAP_TAG)
        val rowTag = rawTag?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        Log.i(TAG, "tap action=$action arg=$arg wid=$wid tag=$rowTag")
        runAsync(context) {
            val app = context.applicationContext
            val repo = StateRepository(app)
            if (action == WidgetActions.SWITCH_ACCOUNT) {
                if (rowTag == null) {
                    Log.w(TAG, "switch_account ignored: missing tag (wid=$wid arg=$arg)")
                    return@runAsync
                }
                if (wid != null) {
                    WidgetUpdater.switchAccountFast(app, wid, rowTag)
                } else {
                    val accounts = repo.currentAccounts()
                    if (rowTag in accounts.byTag) {
                        repo.updateAccounts { it.copy(current = rowTag) to Unit }
                        Log.i(TAG, "switch_account all -> $rowTag")
                        WidgetUpdater.updateAll(app, "switch")
                    } else {
                        Log.w(TAG, "switch_account unknown tag=$rowTag (known=${accounts.byTag.keys})")
                    }
                }
                return@runAsync
            }
            if (action == WidgetActions.TAB_PAGE) {
                if (wid != null) {
                    val delta = if (arg == "prev") -1 else 1
                    WidgetUpdater.shiftTabWindowFast(app, wid, delta)
                }
                return@runAsync
            }
            var resolvedTag: String? = null
            try {
                val settings = repo.currentSettings()
                val names = Names.load(app)
                val strings = LocaleController.coreStrings(app)
                val now = System.currentTimeMillis() / 1000
                val boundTag = wid?.let { repo.currentWidgetConfigs().configFor(it).resolvedActiveTag(repo.currentAccounts()) }
                val line = repo.updateAccounts { accounts ->
                    val targetTag = rowTag ?: boundTag ?: accounts.current
                    resolvedTag = targetTag
                    if (targetTag != null && targetTag in accounts.byTag) {
                        var msg = "Tap ignored"
                        val updated = accounts.update(targetTag) { before ->
                            val after = WidgetActions.apply(before, action, arg, now, settings.boosts)
                            msg = WidgetActions.describe(before, after, action, arg, names, strings)
                            after
                        }
                        updated to msg
                    } else {
                        var msg = "Tap ignored"
                        val updated = accounts.updateCurrent { before ->
                            val after = WidgetActions.apply(before, action, arg, now, settings.boosts)
                            msg = WidgetActions.describe(before, after, action, arg, names, strings)
                            after
                        }
                        updated to msg
                    }
                }
                repo.log("tap", null, line)
            } catch (t: Throwable) {
                repo.log("tap", false, "Tap failed: ${t.javaClass.simpleName}: ${t.message}")
            }
            WidgetUpdater.updateForAccount(app, resolvedTag, "tap")
        }
    }

    /**
     * Runs [block] off the main thread while holding the broadcast, but never longer than
     * [RECEIVER_BUDGET_MS] (Android kills or force-finishes broadcasts after ~10 s, issue #7). If the work
     * is slower, the broadcast is finished anyway and the work carries on in the app's scope; the
     * [OnceFinisher] makes sure the second finish() (or one after Android's own) can't throw.
     */
    private fun runAsync(context: Context, block: suspend () -> Unit) {
        val pending = goAsync()
        val finisher = OnceFinisher { pending.finish() }
        val app = context.applicationContext
        val work = scope.launch {
            try {
                block()
            } finally {
                finisher.finish()
            }
        }
        val watchdog = scope.launch {
            delay(RECEIVER_BUDGET_MS)
            if (finisher.finish()) {
                StateRepository(app).log("widget", null, "Slow refresh: released the broadcast after ${RECEIVER_BUDGET_MS / 1000} s, finishing in the background")
            }
        }
        work.invokeOnCompletion { watchdog.cancel() }
    }

    companion object {
        private const val TAG = "ClashWidget"
        const val ACTION_TICK = "com.kuswa.clashtimer.WIDGET_TICK"
        const val ACTION_FINISH = "com.kuswa.clashtimer.JOB_FINISH"
        const val ACTION_ONLINE_SYNC = "com.kuswa.clashtimer.ONLINE_SYNC"
        const val ACTION_TAP = "com.kuswa.clashtimer.WIDGET_TAP"
        const val ACTION_OPEN_TAB = "open_tab"
        const val EXTRA_TAP_ACTION = "tap_action"
        const val EXTRA_TAP_ARG = "tap_arg"
        const val EXTRA_TAP_WIDGET_ID = "tap_wid"
        const val EXTRA_TAP_TAG = "tap_tag"
        /** Some ROMs send this instead of BOOT_COMPLETED after a fast reboot. */
        const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
        /** Well under Android's ~10 s broadcast limit. */
        const val RECEIVER_BUDGET_MS = 6_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

object WidgetUpdater {
    private const val TAG = "ClashWidget"

    private data class UrgencyCacheKey(
        val tag: String,
        val exportJson: String?,
        val online: Any?,
        val boosts: Any,
        val links: Any,
        val minuteBucket: Long,
    )

    private data class CachedUrgency(val value: AlertSeverity?)

    private val urgencyCache = java.util.concurrent.ConcurrentHashMap<UrgencyCacheKey, CachedUrgency>()

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, ClashWidgetReceiver::class.java))

    /** One refresh at a time: taps, alarms and syncs arriving together queue up instead of racing. */
    private val lock = Mutex()

    /**
     * Push-first account switch: reads cached snapshot once, renders & pushes the target widget
     * immediately BEFORE disk persistence, then persists configs + current account in a single
     * DataStore transaction and skips unrelated notices/alarms.
     */
    suspend fun switchAccountFast(context: Context, widgetId: Int, rowTag: String): Int = lock.withLock {
        val app = context.applicationContext
        val repo = StateRepository(app)
        return try {
            val snap = repo.currentWidgetSnapshot()
            val cfg = snap.configs.configFor(widgetId)
            val pool = cfg.resolvedTags(snap.accounts)
            if (rowTag !in pool && rowTag !in snap.accounts.byTag) {
                Log.w(TAG, "switch_account unknown tag=$rowTag for wid=$widgetId (known=${snap.accounts.byTag.keys})")
                return@withLock -1
            }
            val nextCfg = cfg.withActiveAccount(rowTag, pool)
            val nextConfigs = snap.configs.withConfig(nextCfg)
            val nextAccounts = if (nextCfg.isAllAccounts && rowTag in snap.accounts.byTag && snap.accounts.current != rowTag) {
                snap.accounts.copy(current = rowTag)
            } else {
                null
            }
            val activeAccounts = nextAccounts ?: snap.accounts
            val nextRedrawMs = renderAndPushWidget(
                app = app,
                widgetId = widgetId,
                cfg = nextCfg,
                accounts = activeAccounts,
                settings = snap.settings,
                userNames = snap.userItems.names,
                source = "switch",
            )
            repo.saveWidgetSwitch(nextConfigs, nextAccounts)
            nextRedrawMs?.let { WidgetAlarm.scheduleRedraw(app, it) }
            Log.i(TAG, "switch_account wid=$widgetId -> $rowTag")
            1
        } catch (t: Throwable) {
            Log.e(TAG, "switch_account failed wid=$widgetId tag=$rowTag", t)
            -1
        }
    }

    suspend fun shiftTabWindowFast(context: Context, widgetId: Int, delta: Int): Int = lock.withLock {
        val app = context.applicationContext
        val repo = StateRepository(app)
        return try {
            val snap = repo.currentWidgetSnapshot()
            val cfg = snap.configs.configFor(widgetId)
            val pool = cfg.resolvedTags(snap.accounts)
            val nextCfg = cfg.shiftTabWindow(pool, delta)
            val nextConfigs = snap.configs.withConfig(nextCfg)
            renderAndPushWidget(
                app = app,
                widgetId = widgetId,
                cfg = nextCfg,
                accounts = snap.accounts,
                settings = snap.settings,
                userNames = snap.userItems.names,
                source = "tab_scroll",
            )
            repo.saveWidgetSwitch(nextConfigs, accounts = null)
            1
        } catch (t: Throwable) {
            Log.e(TAG, "tab_scroll failed wid=$widgetId", t)
            -1
        }
    }

    private fun cachedUrgency(
        tag: String,
        st: AppState?,
        nick: String,
        settings: AppSettings,
        names: NameMap,
        times: UpgradeTimes,
        now: Long,
        strings: CoreStrings,
    ): AlertSeverity? {
        if (st == null) return null
        if (urgencyCache.size > 64) urgencyCache.clear()
        val key = UrgencyCacheKey(tag, st.exportJson, st.online, st.boosts, st.links, now / 60)
        urgencyCache[key]?.let { return it.value }
        val tabSettings = settings.copy(
            playerName = nick,
            villageScope = VillageScope.MIXED,
            liveCountdown = true,
        )
        val tabModel = WidgetModelBuilder.build(st, tabSettings, names, times, now, strings = strings)
        val computed = PriorityAlerts.accountUrgency(tabModel, st.online, now)
        urgencyCache[key] = CachedUrgency(computed)
        return computed
    }

    private fun renderAndPushWidget(
        app: Context,
        widgetId: Int,
        cfg: WidgetConfig,
        accounts: Accounts,
        settings: AppSettings,
        userNames: Map<Int, String>,
        source: String,
    ): Long? {
        val locCtx = LocaleController.wrap(app)
        val strings = LocaleController.coreStrings(locCtx)
        val names = Names.get(locCtx).withUser(userNames)
        val times = Times.get(app)
        val nowMs = System.currentTimeMillis()
        val now = nowMs / 1000
        val pool = cfg.resolvedTags(accounts)
        val activeTag = cfg.resolvedActiveTag(accounts)
        val state = activeTag?.let(accounts.byTag::get) ?: accounts.unsynced
        val effectiveSettings = settings.copy(
            playerName = if (activeTag != null) accounts.displayLabel(activeTag, settings.displayName(strings), strings)
            else settings.displayName(strings),
            villageScope = VillageScope.MIXED,
            liveCountdown = true,
        )
        val model = WidgetModelBuilder.build(state, effectiveSettings, names, times, now, strings = strings)
        val nextRedrawMs = WidgetSchedule.nextUpdateMs(model, nowMs, true, settings.countdownStyle)
        val window = cfg.visibleTabWindow(pool)
        val tabs = window.tags.map { tag ->
            val st = accounts.byTag[tag]
            val nick = accounts.displayLabel(tag, settings.displayName(strings), strings)
            val thShort = st?.export?.townHallLevel?.let { "${strings.thShort(it)} · " } ?: ""
            val urgency = if (tag == activeTag) {
                PriorityAlerts.accountUrgency(model, st?.online, now)
            } else {
                cachedUrgency(tag, st, nick, settings, names, times, now, strings)
            }
            WidgetAccountTab(
                tag = tag,
                nickname = nick,
                shortSub = "$thShort$tag",
                active = tag == activeTag,
                hasUrgent = urgency == AlertSeverity.CRITICAL ||
                    urgency == AlertSeverity.WARNING ||
                    urgency == AlertSeverity.READY,
                urgencyCrit = urgency == AlertSeverity.CRITICAL,
            )
        }
        val listEntries = WidgetListEntries.build(model, cfg, activeTag, state, now, strings)
        val rv = WidgetRenderer(locCtx).renderSingleWithSwitcher(
            model = model,
            config = cfg,
            availableCount = pool.size,
            accountTabs = tabs,
            needsPaging = window.needsPaging,
            online = state.online,
            listEntries = listEntries,
            countdownStyle = settings.countdownStyle,
            nowMs = nowMs,
            activeAccountTag = activeTag,
        )
        val manager = AppWidgetManager.getInstance(app)
        manager.updateAppWidget(widgetId, rv)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_list)
        }
        Log.i(
            TAG,
            "updated wid=$widgetId source=$source activeTag=$activeTag player=${model.playerName} entries=${listEntries.size} sdk=${Build.VERSION.SDK_INT}",
        )
        return nextRedrawMs
    }

    /**
     * Everything that follows a change or an alarm: re-renders every placed widget (first, so a tap
     * shows at once), posts "… free" / "… is ready" notifications, and schedules the redraw alarm and
     * the finish alarm. Returns the number of widgets, or -1 on failure (logged to the on-screen sync
     * log; never throws).
     */
    suspend fun updateAll(context: Context, source: String): Int = lock.withLock { doUpdate(context, source, onlyIds = null) }

    suspend fun updateWidget(context: Context, widgetId: Int, source: String): Int =
        lock.withLock { doUpdate(context, source, onlyIds = intArrayOf(widgetId)) }

    suspend fun updateForAccount(context: Context, accountTag: String?, source: String): Int = lock.withLock {
        val app = context.applicationContext
        val repo = StateRepository(app)
        val accounts = repo.currentAccounts()
        val configs = repo.currentWidgetConfigs()
        val ids = widgetIds(app).filter { id ->
            val cfg = configs.configFor(id)
            accountTag == null || cfg.isAllAccounts || cfg.resolvedActiveTag(accounts) == accountTag
        }.toIntArray()
        doUpdate(context, source, onlyIds = if (ids.isEmpty()) null else ids)
    }

    private suspend fun doUpdate(context: Context, source: String, onlyIds: IntArray?): Int {
        val app = context.applicationContext
        val repo = StateRepository(app)
        return try {
            val snap = repo.currentWidgetSnapshot()
            val accounts = snap.accounts
            val configs = snap.configs
            val settings = snap.settings
            val locCtx = LocaleController.wrap(app)
            val strings = LocaleController.coreStrings(locCtx)
            val names = Names.get(locCtx).withUser(snap.userItems.names)
            val times = Times.get(app)
            val nowMs = System.currentTimeMillis()
            val now = nowMs / 1000

            val manager = AppWidgetManager.getInstance(app)
            val allIds = widgetIds(app)
            val targetIds = onlyIds ?: allIds
            if (allIds.isEmpty()) {
                WidgetAlarm.cancelRedraw(app)
                WidgetAlarm.cancelOnlineRefresh(app)
            } else {
                val renderer = WidgetRenderer(locCtx)
                val nextRedrawCandidates = mutableListOf<Long>()
                for (id in allIds) {
                    val cfg = configs.configFor(id)
                    val pool = cfg.resolvedTags(accounts)
                    val activeTag = cfg.resolvedActiveTag(accounts)
                    val state = activeTag?.let(accounts.byTag::get) ?: accounts.unsynced
                    val effectiveSettings = settings.copy(
                        playerName = if (activeTag != null) accounts.displayLabel(activeTag, settings.displayName(strings), strings)
                        else settings.displayName(strings),
                        villageScope = VillageScope.MIXED,
                        liveCountdown = true,
                    )
                    val model = WidgetModelBuilder.build(state, effectiveSettings, names, times, now, strings = strings)
                    WidgetSchedule.nextUpdateMs(model, nowMs, true, settings.countdownStyle)
                        ?.let(nextRedrawCandidates::add)
                    if (id in targetIds) {
                        val window = cfg.visibleTabWindow(pool)
                        val tabs = window.tags.map { tag ->
                            val st = accounts.byTag[tag]
                            val nick = accounts.displayLabel(tag, settings.displayName(strings), strings)
                            val thShort = st?.export?.townHallLevel?.let { "${strings.thShort(it)} · " } ?: ""
                            val urgency = if (tag == activeTag) {
                                PriorityAlerts.accountUrgency(model, st?.online, now)
                            } else {
                                cachedUrgency(tag, st, nick, settings, names, times, now, strings)
                            }
                            WidgetAccountTab(
                                tag = tag,
                                nickname = nick,
                                shortSub = "$thShort$tag",
                                active = tag == activeTag,
                                hasUrgent = urgency == AlertSeverity.CRITICAL ||
                                    urgency == AlertSeverity.WARNING ||
                                    urgency == AlertSeverity.READY,
                                urgencyCrit = urgency == AlertSeverity.CRITICAL,
                            )
                        }
                        val listEntries = WidgetListEntries.build(model, cfg, activeTag, state, now, strings)
                        val rv = renderer.renderSingleWithSwitcher(
                            model = model,
                            config = cfg,
                            availableCount = pool.size,
                            accountTabs = tabs,
                            needsPaging = window.needsPaging,
                            online = state.online,
                            listEntries = listEntries,
                            countdownStyle = settings.countdownStyle,
                            nowMs = nowMs,
                            activeAccountTag = activeTag,
                        )
                        manager.updateAppWidget(id, rv)
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            @Suppress("DEPRECATION")
                            manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
                        }
                        Log.i(
                            TAG,
                            "updated wid=$id source=$source activeTag=$activeTag player=${model.playerName} entries=${listEntries.size} sdk=${Build.VERSION.SDK_INT}",
                        )
                    }
                }
                WidgetAlarm.scheduleRedraw(app, nextRedrawCandidates.minOrNull())
                WidgetAlarm.scheduleOnlineRefresh(
                    app,
                    if (settings.online.enabled) settings.online.refreshIntervalMin else null,
                    onlyIfMissing = source in setOf("widget", "switch", "tab_scroll"),
                )
            }

            // Notifications for every saved account (timers keep running for the one not shown), marked as
            // sent in the same atomic update so two alarms can't double-post.
            // Own try: a notification failure must never skip the finish alarm below.
            try {
                val notices = repo.updateAccounts { accounts ->
                    AccountNotices.check(accounts, settings, names, now, strings, includeAllHelpers = true)
                }
                if (notices.isNotEmpty()) {
                    if (settings.notificationsEnabled) {
                        val posted = Notifier.post(locCtx, notices)
                        repo.log(source, null, if (posted) "Notified: " + notices.joinToString("; ") { it.title }
                            else "Not notified (notifications are blocked for the app): " + notices.joinToString("; ") { it.title })
                    } else {
                        repo.log(source, null, "Finished (notifications off): " + notices.joinToString("; ") { it.title })
                    }
                }
            } catch (t: Throwable) {
                repo.log(source, false, "Notification failed: ${t.javaClass.simpleName}: ${t.message}")
            }

            // Finish + GRACE_SEC, so the redraw it triggers sees the job as done. Earliest over all accounts.
            WidgetAlarm.scheduleFinish(
                app,
                AccountNotices.alarmAt(repo.currentAccounts(), settings, now, includeAllHelpers = true)?.times(1000),
            )
            allIds.size
        } catch (t: Throwable) {
            Log.e(TAG, "Widget refresh failed (source=$source)", t)
            repo.log(source, false, "Widget refresh failed: ${t.javaClass.simpleName}: ${t.message}")
            -1
        }
    }
}

/**
 * Two pending alarms:
 * - **redraw** (non-wakeup `RTC`): countdown edges, boost edges, footer text. If the phone is asleep
 *   it is delivered when the screen comes back on, which is when the widget is visible anyway.
 * - **finish** (wakeup, allowed while idle): the next time any job finishes, so the notification
 *   arrives on time even with the screen off.
 */
object WidgetAlarm {
    /** Fire slightly after an edge so the re-render lands in the next countdown segment. */
    private const val SLACK_MS = 250L
    private const val MIN_DELAY_MS = 1_000L

    private fun intent(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code,
        Intent(context, ClashWidgetReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    fun scheduleRedraw(context: Context, atMs: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = intent(context, ClashWidgetReceiver.ACTION_TICK, 1)
        if (atMs == null) return am.cancel(pi)
        val at = maxOf(atMs + SLACK_MS, System.currentTimeMillis() + MIN_DELAY_MS)
        try {
            if (canScheduleExact(context)) am.setExact(AlarmManager.RTC, at, pi)
            else am.setWindow(AlarmManager.RTC, at, 60_000L, pi)
        } catch (e: SecurityException) {
            am.setWindow(AlarmManager.RTC, at, 60_000L, pi)
        }
    }

    fun scheduleFinish(context: Context, atMs: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = intent(context, ClashWidgetReceiver.ACTION_FINISH, 2)
        if (atMs == null) return am.cancel(pi)
        val at = maxOf(atMs + SLACK_MS, System.currentTimeMillis() + MIN_DELAY_MS)
        try {
            if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleOnlineRefresh(context: Context, intervalMin: Int?, onlyIfMissing: Boolean = false) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (intervalMin == null) {
            val pi = intent(context, ClashWidgetReceiver.ACTION_ONLINE_SYNC, 3)
            return am.cancel(pi)
        }
        if (onlyIfMissing) {
            val existing = PendingIntent.getBroadcast(
                context,
                3,
                Intent(context, ClashWidgetReceiver::class.java).setAction(ClashWidgetReceiver.ACTION_ONLINE_SYNC),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (existing != null) return
        }
        val pi = intent(context, ClashWidgetReceiver.ACTION_ONLINE_SYNC, 3)
        val delayMs = intervalMin.coerceAtLeast(5) * 60_000L
        val at = System.currentTimeMillis() + delayMs
        am.setWindow(AlarmManager.RTC, at, 5 * 60_000L, pi)
    }

    fun cancelOnlineRefresh(context: Context) = scheduleOnlineRefresh(context, null)

    fun cancelRedraw(context: Context) = scheduleRedraw(context, null)
}
