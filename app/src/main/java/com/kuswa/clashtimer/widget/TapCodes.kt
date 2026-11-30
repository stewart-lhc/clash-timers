package com.kuswa.clashtimer.widget

/**
 * Request codes for the widget's tap PendingIntents. Each (widgetId, action, argument) tuple gets
 * its own code, away from the alarm codes (1, 2) and the Sync intent (0). Plain Kotlin, unit tested.
 */
object TapCodes {
    private const val BASE = 1_000

    fun requestCode(action: String, arg: String): Int = requestCode(action, arg, widgetId = 0)

    fun requestCode(action: String, arg: String, widgetId: Int): Int {
        val key = if (widgetId == 0) "$action/$arg" else "$widgetId/$action/$arg"
        val h = key.hashCode() and 0x3FFFFFFF
        return BASE + h % (Int.MAX_VALUE / 2 - BASE)
    }
}
