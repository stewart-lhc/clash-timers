package com.kuswa.clashtimer.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kuswa.clashtimer.MainActivity
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.FinishNotice
import com.kuswa.clashtimer.core.NoticeChannel

/** Posts notifications on dedicated Upgrade Done, Boost Warning, and Helper Ready channels. */
object Notifier {
    const val CHANNEL_ID = "channel_upgrade_done"

    private val CLASH_PACKAGES = listOf(
        "com.supercell.clashofclans",
        "com.tencent.tmgp.supercell.clashofclans",
    )

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val specs = listOf(
            Triple(
                NoticeChannel.UPGRADE_DONE.id,
                context.getString(R.string.notif_channel_finished_name),
                NotificationManager.IMPORTANCE_HIGH to context.getString(R.string.notif_channel_finished_desc),
            ),
            Triple(
                NoticeChannel.BOOST_WARNING.id,
                context.getString(R.string.notif_channel_waste_name),
                NotificationManager.IMPORTANCE_HIGH to context.getString(R.string.notif_channel_waste_desc),
            ),
            Triple(
                NoticeChannel.HELPER_READY.id,
                context.getString(R.string.notif_channel_helper_name),
                NotificationManager.IMPORTANCE_DEFAULT to context.getString(R.string.notif_channel_helper_desc),
            ),
            Triple(
                NoticeChannel.WAR_REMINDER.id,
                context.getString(R.string.notif_channel_war_name),
                NotificationManager.IMPORTANCE_HIGH to context.getString(R.string.notif_channel_war_desc),
            ),
            Triple(
                NoticeChannel.RAID_REMINDER.id,
                context.getString(R.string.notif_channel_raid_name),
                NotificationManager.IMPORTANCE_HIGH to context.getString(R.string.notif_channel_raid_desc),
            ),
            Triple(
                NoticeChannel.EVENT_REMINDER.id,
                if (context.resources.configuration.locales[0]?.language == "zh") "活动与商人提醒" else "Events & Trader",
                NotificationManager.IMPORTANCE_DEFAULT to (
                    if (context.resources.configuration.locales[0]?.language == "zh") "月卡结束与商人每周刷新提醒"
                    else "Gold Pass ending and weekly Trader reset alerts"
                ),
            ),
        )
        for ((id, name, impDesc) in specs) {
            if (nm.getNotificationChannel(id) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(id, name, impDesc.first).apply { description = impDesc.second },
                )
            }
        }
    }

    /** True if the app may post notifications (runtime permission on Android 13+, and not blocked in settings). */
    fun allowed(context: Context): Boolean {
        val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permission && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Posts one notification per notice on its corresponding channel; returns false if notifications are blocked. */
    fun post(context: Context, notices: List<FinishNotice>): Boolean {
        if (!allowed(context)) return false
        ensureChannel(context)
        val nm = NotificationManagerCompat.from(context)
        for (n in notices) {
            val priority = if (n.channel == NoticeChannel.HELPER_READY) {
                NotificationCompat.PRIORITY_DEFAULT
            } else {
                NotificationCompat.PRIORITY_HIGH
            }
            val startTab = when (n.channel) {
                NoticeChannel.WAR_REMINDER, NoticeChannel.RAID_REMINDER -> "WAR"
                else -> "DASHBOARD"
            }
            val notification = NotificationCompat.Builder(context, n.channel.id)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(priority)
                .setAutoCancel(true)
                .setContentIntent(openIntent(context, startTab))
                .build()
            try {
                nm.notify(n.jobKey.hashCode(), notification)
            } catch (e: SecurityException) {
                return false
            }
        }
        return true
    }

    /** Tapping a notification opens Clash of Clans (global or CN server) if installed, otherwise this app. */
    private fun openIntent(context: Context, startTab: String = "DASHBOARD"): PendingIntent {
        val clashIntent = CLASH_PACKAGES.firstNotNullOfOrNull { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg)
        }
        val intent = clashIntent ?: Intent(context, MainActivity::class.java).putExtra("start_tab", startTab)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            startTab.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
