package com.kuswa.clashtimer.sync

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.kuswa.clashtimer.core.AutoSyncGuard
import com.kuswa.clashtimer.data.StateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Optional privacy-safe Accessibility service (`canRetrieveWindowContent="false"`) that detects
 * only window package transitions out of Clash of Clans (Global / CN) to trigger silent sync.
 */
class ClashAutoSyncService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val guard = AutoSyncGuard()
    @Volatile private var autoSyncEnabled: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        val repo = StateRepository(applicationContext)
        scope.launch {
            repo.settings.collect { autoSyncEnabled = it.autoSyncEnabled }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()
        if (guard.onWindowChanged(pkg, autoSyncEnabled, SystemClock.elapsedRealtime())) {
            runCatching {
                startActivity(
                    SyncActivity.intent(this, SyncActivity.SOURCE_AUTO)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
