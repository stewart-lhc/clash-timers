package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/** Notification channels exposed to Android 8+ NotificationManager. */
enum class NoticeChannel(val id: String) {
    UPGRADE_DONE("channel_upgrade_done"),
    BOOST_WARNING("channel_boost_warning"),
    HELPER_READY("channel_helper_ready"),
    WAR_REMINDER("channel_war_reminder"),
    RAID_REMINDER("channel_raid_reminder"),
    EVENT_REMINDER("channel_event_reminder"),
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
    /** Remind when Clan War / CWL Battle Day has unused attacks near the end. */
    val warReminderEnabled: Boolean = true,
    /** Lead hours before war end to notify unused attacks. */
    val warReminderLeadHours: Int = 2,
    /** Remind when Capital Raid Weekend has remaining attacks near the end. */
    val raidReminderEnabled: Boolean = true,
    /** Lead hours before raid weekend end to notify remaining attacks. */
    val raidReminderLeadHours: Int = 6,
    /** Remind within 24h before Gold Pass season ends. */
    val goldPassReminderEnabled: Boolean = true,
    /** Remind within 6h before Trader weekly reset (Tuesday 08:00 UTC). */
    val traderReminderEnabled: Boolean = false,
) {
    fun leadSecondsFor(category: JobCategory): Long =
        (advanceReminderByCategory[category] ?: advanceReminderMin).coerceAtLeast(0) * 60L

    companion object {
        /** Global and per-category advance reminder options in minutes (0 = off / at completion). */
        val ADVANCE_LEAD_OPTIONS: List<Int> = listOf(0, 1, 5, 15, 30, 60)
        /** Boost waste warning lead options in minutes. */
        val BOOST_WASTE_LEAD_OPTIONS: List<Int> = listOf(1, 5, 15, 30)
        /** War reminder lead options in hours. */
        val WAR_LEAD_HOUR_OPTIONS: List<Int> = listOf(1, 2, 4, 6)
        /** Capital raid reminder lead options in hours. */
        val RAID_LEAD_HOUR_OPTIONS: List<Int> = listOf(2, 6, 12)
    }
}
