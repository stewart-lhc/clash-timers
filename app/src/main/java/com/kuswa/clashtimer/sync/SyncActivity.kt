package com.kuswa.clashtimer.sync

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.kuswa.clashtimer.data.StateRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch

/**
 * Invisible activity launched by:
 * 1. Widget Sync button / Quick Settings tile: waits for [onWindowFocusChanged] before reading
 *    [android.content.ClipboardManager] (Android 10+ requirement).
 * 2. Android System Share (`ACTION_SEND`, `text/plain`): reads `Intent.EXTRA_TEXT` directly,
 *    bypassing `ClipboardManager` and Android 12+ clipboard toast banners.
 */
class SyncActivity : ComponentActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var hasProcessed = false
    private var clipboardRetries = 0

    private val retryClipboard = Runnable { attemptClipboardSync(viaFallback = false) }
    private val focusFallback = Runnable { attemptClipboardSync(viaFallback = true) }
    private val hardTimeout = Runnable {
        if (!silentMode) log(false, "Sync screen timed out without finishing")
        finishQuietly()
    }

    private val isShareIntent: Boolean
        get() = intent?.action == Intent.ACTION_SEND && intent?.type?.startsWith("text/") == true

    private val silentMode: Boolean
        get() = intent?.getBooleanExtra(EXTRA_SILENT, false) == true

    private val source: String
        get() = when {
            isShareIntent -> SOURCE_SHARE
            intent?.getStringExtra(EXTRA_SOURCE) == SOURCE_TILE -> SOURCE_TILE
            !intent?.getStringExtra(EXTRA_SOURCE).isNullOrBlank() -> intent!!.getStringExtra(EXTRA_SOURCE)!!
            else -> SOURCE_WIDGET
        }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.kuswa.clashtimer.data.LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        }
        handler.postDelayed(hardTimeout, HARD_TIMEOUT_MS)

        if (isShareIntent) {
            val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT)
            log(null, "Sync started from system share")
            runSyncWithText(sharedText)
            return
        }

        if (!silentMode) {
            log(null, "Sync screen opened from $source")
        }
    }

    override fun onResume() {
        super.onResume()
        if (!hasProcessed && !isShareIntent) {
            handler.removeCallbacks(focusFallback)
            handler.postDelayed(focusFallback, FOCUS_FALLBACK_MS)
            if (hasWindowFocus()) attemptClipboardSync(viaFallback = false)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !hasProcessed && !isShareIntent) attemptClipboardSync(viaFallback = false)
    }

    private fun attemptClipboardSync(viaFallback: Boolean) {
        if (hasProcessed) return
        val text = SyncRunner.readClipboard(this)
        if (!text.isNullOrBlank()) {
            handler.removeCallbacks(retryClipboard)
            handler.removeCallbacks(focusFallback)
            runSyncWithText(text)
            return
        }
        if (!viaFallback && clipboardRetries < CLIPBOARD_RETRY_DELAYS_MS.size) {
            val delay = CLIPBOARD_RETRY_DELAYS_MS[clipboardRetries++]
            handler.removeCallbacks(retryClipboard)
            handler.postDelayed(retryClipboard, delay)
            return
        }
        if (viaFallback && !silentMode) {
            log(null, "No window focus after ${FOCUS_FALLBACK_MS} ms; read clipboard anyway")
        }
        runSyncWithText(text)
    }

    private fun runSyncWithText(rawText: String?) {
        if (hasProcessed) return
        hasProcessed = true
        handler.removeCallbacks(retryClipboard)
        handler.removeCallbacks(focusFallback)

        val currentSource = source
        val isSilent = silentMode
        lifecycleScope.launch {
            val result = SyncRunner.sync(this@SyncActivity, rawText, currentSource, silent = isSilent)
            val shouldToast = !isSilent || (result.ok && !result.skipped)
            if (shouldToast) {
                val duration = if (isSilent) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                Toast.makeText(this@SyncActivity, result.toastMessage, duration).show()
            }
            finishQuietly()
        }
    }

    private fun log(ok: Boolean?, message: String) {
        val app = applicationContext
        val from = source
        lifecycleScope.launch(NonCancellable) { StateRepository(app).log(from, ok, message) }
    }

    private fun finishQuietly() {
        handler.removeCallbacksAndMessages(null)
        if (!isFinishing) {
            finish()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SOURCE = "com.kuswa.clashtimer.SYNC_SOURCE"
        const val EXTRA_SILENT = "com.kuswa.clashtimer.SYNC_SILENT"
        const val SOURCE_WIDGET = "widget"
        const val SOURCE_TILE = "tile"
        const val SOURCE_SHARE = "share"
        const val SOURCE_AUTO = "auto"
        private val CLIPBOARD_RETRY_DELAYS_MS = longArrayOf(120L, 250L, 450L)
        private const val FOCUS_FALLBACK_MS = 1500L
        private const val HARD_TIMEOUT_MS = 8000L

        /** Explicit intent for the widget's Sync button, Quick Settings tile, or background triggers. */
        fun intent(context: Context, source: String, silent: Boolean = (source == SOURCE_AUTO)): Intent =
            Intent(context, SyncActivity::class.java)
                .putExtra(EXTRA_SOURCE, source)
                .putExtra(EXTRA_SILENT, silent)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
