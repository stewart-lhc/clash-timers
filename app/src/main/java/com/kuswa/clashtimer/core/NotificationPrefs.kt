package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/** Notification channels exposed to Android 8+ NotificationManager. */
enum class NoticeChannel(val id: String) {
    UPGRADE_DONE("channel_upgrade_done"),
    BOOST_WARNING("channel_boost_warning"),
    HELPER_READY("channel_helper_ready"),
}

@Serializable
data class NotificationPrefs(
    /** Global advance reminder before completion (minutes); 0 = notify at completion only. */
    val advanceReminderMin: Int = 0,
    /** Per-category override in minutes; absent uses [advanceReminderMin]. */
    val advanceReminderByCategory: Map<JobCategory, Int> = emptyMap(),
    /** Alert before a finish when a potion/snack would continue running idle afterwards. */
    val boostWasteWarningEnabled: Boolean = true,
    /** How many minutes before finish the boost waste alert fires. */
    val boostWasteLeadMin: Int = 15,
) {
    fun leadSecondsFor(category: JobCategory): Long =
        (advanceReminderByCategory[category] ?: advanceReminderMin).coerceAtLeast(0) * 60L
}
