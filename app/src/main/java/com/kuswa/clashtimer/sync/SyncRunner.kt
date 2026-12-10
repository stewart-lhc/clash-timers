package com.kuswa.clashtimer.sync

import android.content.ClipboardManager
import android.content.Context
import com.kuswa.clashtimer.core.AccountSync
import com.kuswa.clashtimer.core.EnglishCoreStrings
import com.kuswa.clashtimer.core.SyncFailureCode
import com.kuswa.clashtimer.core.SyncLogic
import com.kuswa.clashtimer.core.describe
import com.kuswa.clashtimer.core.describeToast
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.OnlineSyncManager
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shared sync pipeline for widget button, QS tile, Share intent (`ACTION_SEND`), and launcher UI. */
object SyncRunner {

    private val backgroundOnlineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    data class Result(
        val ok: Boolean,
        val message: String,
        val skipped: Boolean = false,
        val syncedTag: String? = null,
        val toastMessage: String = message,
        val isNewAccount: Boolean = false,
        val needsNickname: Boolean = false,
    )

    /**
     * Reads the primary clip as text. Must be called while the calling activity has window focus
     * (Android 10+ only lets the focused app read the clipboard). Returns null if empty or blocked.
     */
    fun readClipboard(context: Context): String? = try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
    } catch (e: Exception) {
        null
    }

    /**
     * Parses [rawText], saves the new state, logs the result and refreshes the widget.
     * Runs to completion even if the caller's scope is cancelled (the activity may finish).
     * Never throws: errors are logged and returned as a failed [Result].
     */
    suspend fun sync(context: Context, rawText: String?, source: String, silent: Boolean = false): Result =
        withContext(NonCancellable) {
            val app = context.applicationContext
            val repo = StateRepository(app)
            var shouldRefresh = !silent
            val result = try {
                val locCtx = LocaleController.wrap(app)
                val strings = LocaleController.coreStrings(locCtx)
                val names = Names.load(locCtx)
                val settings = repo.currentSettings()
                val now = System.currentTimeMillis() / 1000
                // The export's village tag picks the account; other accounts are left as they are.
                val (syncTuple, nextAccounts, beforeAccounts) = repo.updateAccounts { accounts ->
                    val prepared = accounts.promoteSinglePlayerName(settings.playerName)
                    val (applied, o) = AccountSync.apply(prepared, rawText, silent = silent)
                    val syncedTag = when (o) {
                        is SyncLogic.Outcome.Synced -> o.export.tag
                        is SyncLogic.Outcome.UpToDate -> o.export.tag
                        is SyncLogic.Outcome.Failed -> null
                    }
                    val exportPlayerName = when (o) {
                        is SyncLogic.Outcome.Synced -> o.export.playerName
                        is SyncLogic.Outcome.UpToDate -> o.export.playerName
                        is SyncLogic.Outcome.Failed -> null
                    }
                    val next = if (syncedTag != null && exportPlayerName != null && applied.displayNames[syncedTag].isNullOrBlank()) {
                        applied.withDisplayName(syncedTag, exportPlayerName)
                    } else {
                        applied
                    }
                    val newlyAdded = syncedTag != null && syncedTag !in accounts.byTag && syncedTag in next.byTag
                    next to Triple(Pair(o, newlyAdded), next, accounts)
                }
                val (outcome, isNewAccount) = syncTuple
                val tag = when (outcome) {
                    is SyncLogic.Outcome.Synced -> outcome.export.tag
                    is SyncLogic.Outcome.UpToDate -> outcome.export.tag
                    is SyncLogic.Outcome.Failed -> null
                }
                if (tag != null && (outcome is SyncLogic.Outcome.Synced || (!silent && outcome is SyncLogic.Outcome.UpToDate))) {
                    val placedIds = runCatching { WidgetUpdater.widgetIds(app).toList() }.getOrDefault(emptyList())
                    repo.updateWidgetConfigs {
                        it.onAccountSynced(tag, beforeAccounts, nextAccounts, isNewAccount, placedWidgetIds = placedIds)
                    }
                    shouldRefresh = true
                }
                val accountCount = nextAccounts.byTag.size
                if (outcome is SyncLogic.Outcome.Synced) {
                    runCatching {
                        val snap = com.kuswa.clashtimer.core.ChronicleRecorder.snapshotOf(
                            export = outcome.export,
                            catalog = com.kuswa.clashtimer.data.GameCatalogLoader.get(app),
                            online = nextAccounts.byTag[outcome.export.tag]?.online?.player,
                        )
                        repo.updateChronicles { it.record(outcome.export.tag, snap) }
                    }
                }
                val skipped = outcome is SyncLogic.Outcome.UpToDate
                if (outcome is SyncLogic.Outcome.Synced) shouldRefresh = true
                val extra = if (outcome is SyncLogic.Outcome.Synced && accountCount > 1) {
                    strings.syncAccountSavedExtra(accountCount)
                } else ""
                val accountLabel = if (tag != null && (accountCount > 1 || isNewAccount)) {
                    nextAccounts.displayLabel(tag, settings.displayName(strings), strings)
                } else null
                val needsNickname = isNewAccount && tag != null && !nextAccounts.hasExplicitName(tag)
                val detail = outcome.describe(names, strings) + extra
                val toast = outcome.describeToast(settings, now, strings, accountLabel = accountLabel, isNewAccount = isNewAccount)
                Result(
                    ok = outcome !is SyncLogic.Outcome.Failed,
                    message = plainText(detail),
                    skipped = skipped,
                    syncedTag = tag,
                    toastMessage = plainText(toast),
                    isNewAccount = isNewAccount,
                    needsNickname = needsNickname,
                )
            } catch (_: Throwable) {
                val fallbackMsg = runCatching {
                    LocaleController.coreStrings(LocaleController.wrap(app)).syncFailureCodeMessage(SyncFailureCode.UNKNOWN)
                }.getOrDefault(EnglishCoreStrings.syncFailureCodeMessage(SyncFailureCode.UNKNOWN))
                Result(false, fallbackMsg)
            }
            if (!silent || (result.ok && !result.skipped)) {
                repo.log(source, result.ok, result.message)
            }
            if (shouldRefresh) {
                refreshWidgets(app, source)
            }
            if (result.ok && result.syncedTag != null) {
                val syncedTag = result.syncedTag
                backgroundOnlineScope.launch {
                    runCatching {
                        val settings = repo.currentSettings()
                        if (settings.online.enabled) {
                            OnlineSyncManager.refreshAccount(app, syncedTag, force = false, refreshWidget = true)
                        }
                    }
                }
            }
            result
        }

    /** Re-renders every placed widget; logs failures and how many widgets are placed. */
    suspend fun refreshWidgets(context: Context, source: String): Int {
        val count = WidgetUpdater.updateAll(context, source)
        if (count == 0) StateRepository(context).log(source, null, "No CC Buddy widget is placed on the home screen")
        return count
    }

    /**
     * Text shown by system UI (toasts, the launcher screen) uses the phone's font, which draws "→"
     * as "ʼn" on a HiOS (Tecno) phone (the APK's strings are correct UTF-8). Use ASCII there.
     */
    fun plainText(s: String): String = s.replace(" → ", " -> ").replace("→", "->")
}
