package com.kuswa.clashtimer.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.JobCategory
import com.kuswa.clashtimer.core.NotificationPrefs
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.OnlineSyncManager
import com.kuswa.clashtimer.notify.Notifier
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSection(
    settings: AppSettings,
    export: VillageExport?,
    now: Long,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    timeOffsetSec: Long = 0L,
    onSetTimeOffset: ((Long) -> Unit)? = null,
    accounts: Accounts = Accounts(),
    userItems: UserItems = UserItems(),
    onRefreshAllOnline: (() -> Unit)? = null,
    widgetCount: Int = 0,
    onOpenWidgets: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese

    var permissionTick by remember { mutableIntStateOf(0) }
    var showGuide by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var refreshingAll by remember { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionTick++ }
    val notificationsAllowed = remember(now, permissionTick) { Notifier.allowed(context) }

    if (showLanguagePicker) {
        val options = remember { listOf(AppLanguage.SYSTEM) + AppLanguage.supported }
        ClashDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = stringResource(R.string.setting_language),
            confirmButton = {
                ClashButton(
                    onClick = { showLanguagePicker = false },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEach { lang ->
                    val selected = settings.language == lang
                    val label = if (lang == AppLanguage.SYSTEM) stringResource(R.string.lang_system) else lang.nativeName
                    ClashRadioTile(
                        label = label,
                        selected = selected,
                        onClick = {
                            showLanguagePicker = false
                            if (!selected) onChange { it.copy(language = lang) }
                        },
                    )
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onOpenWidgets != null) {
            ClashCard {
                SectionHeaderRow(
                    title = stringResource(R.string.setting_widgets_card_title),
                    accentColor = ClashGold,
                    badgeText = if (widgetCount > 0) widgetCount.toString() else null,
                    fallbackIconRes = R.drawable.ic_coc_nav_widgets,
                )
                Text(
                    text = stringResource(R.string.setting_widgets_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                ClashButton(
                    onClick = onOpenWidgets,
                    tone = ClashButtonTone.OAK,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_coc_nav_widgets),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_manage))
                }
            }
        }

        // Card 1: Profile, Language & Widget time format
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_profile_title),
                accentColor = ClashGold,
                assetName = GameIds.TOWN_HALL.toString(),
                fallbackIconRes = R.drawable.ic_cat_building,
            )

            var editName by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editName = true }
                    .padding(vertical = 4.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.setting_player_name),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                    )
                    Text(
                        settings.displayName(strings),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                    )
                }
                ClashButton(onClick = { editName = true }, tone = ClashButtonTone.OAK, compact = true) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.btn_change))
                }
            }
            if (editName) {
                PlayerNameDialog(
                    current = settings.playerName,
                    firstLaunch = false,
                    onDone = { name -> onChange { it.copy(playerName = name) }; editName = false },
                    onDismiss = { editName = false },
                )
            }

            ClashDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguagePicker = true }
                    .padding(vertical = 4.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.setting_language),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = if (settings.language == AppLanguage.SYSTEM) {
                            "${stringResource(R.string.lang_system)} (${LocaleController.resolvedLanguage(context).nativeName})"
                        } else {
                            settings.language.nativeName
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                    )
                }
                ClashButton(onClick = { showLanguagePicker = true }, tone = ClashButtonTone.OAK, compact = true) {
                    Text(stringResource(R.string.btn_change))
                }
            }

            ClashDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.setting_widget_times),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary,
                )
                ClashSegmentedBar(
                    items = listOf(
                        CountdownStyle.TIME_LEFT to stringResource(R.string.time_style_left_short),
                        CountdownStyle.FINISH_TIME to stringResource(R.string.time_style_finish_short),
                        CountdownStyle.BOTH to stringResource(R.string.time_style_both_short),
                    ),
                    selected = settings.countdownStyle,
                    onSelect = { style -> onChange { it.copy(countdownStyle = style) } },
                )
            }

            ClashDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (zh) "月卡减免加成" else "Gold Pass Boost",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 10, 15, 20).forEach { pct ->
                        ClashChoiceChip(
                            selected = settings.goldPassBoostPct == pct,
                            onClick = { onChange { it.copy(goldPassBoostPct = pct) } },
                            label = if (pct == 0) (if (zh) "无" else "None") else "$pct%",
                            activeTone = ClashButtonTone.GOLD,
                        )
                    }
                }
            }
        }

        // Card 2: Online Sync (clean player controls only)
        val os = settings.online
        fun onlinePrefs(f: (OnlineSettings) -> OnlineSettings) = onChange { it.copy(online = f(it.online)) }
        val onlineBadge = if (os.enabled) {
            stringResource(R.string.setting_online_status_ready) to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
        } else {
            stringResource(R.string.setting_online_status_off) to palette.textSecondary
        }

        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_online_title),
                accentColor = ClashRoyalBlue,
                assetName = "apprentice",
                fallbackIconRes = R.drawable.ic_sync,
                badgeText = onlineBadge.first,
                badgeColor = onlineBadge.second,
            )
            SwitchRow(stringResource(R.string.setting_online_switch), os.enabled) { on ->
                onlinePrefs { it.copy(enabled = on) }
            }
            if (os.enabled) {
                ClashDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.setting_online_refresh_interval),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OnlineSettings.REFRESH_INTERVAL_OPTIONS.forEach { mins ->
                            ClashChoiceChip(
                                selected = os.refreshIntervalMin == mins,
                                onClick = { onlinePrefs { it.copy(refreshIntervalMin = mins) } },
                                label = stringResource(R.string.setting_online_refresh_min, mins),
                                activeTone = ClashButtonTone.ROYAL_BLUE,
                            )
                        }
                    }
                }
                ClashButton(
                    onClick = {
                        refreshingAll = true
                        scope.launch {
                            OnlineSyncManager.refreshAllStale(context, force = true)
                            onRefreshAllOnline?.invoke()
                            refreshingAll = false
                        }
                    },
                    enabled = !refreshingAll && accounts.byTag.isNotEmpty(),
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (refreshingAll) stringResource(R.string.btn_refreshing_online) else stringResource(R.string.setting_online_refresh_all))
                }
            }
            Text(stringResource(R.string.setting_online_cn_note), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }

        // Card 3: Notifications & War/Raid Alerts
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_notifications_title),
                accentColor = ClashAmberWarn,
                assetName = "clock",
                fallbackIconRes = R.drawable.ic_clock,
                badgeText = if (notificationsAllowed) stringResource(R.string.notif_status_enabled) else stringResource(R.string.notif_status_blocked),
                badgeColor = if (notificationsAllowed) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashCrimsonBright else ClashCrimson
                },
            )
            SwitchRow(stringResource(R.string.setting_notifications_switch), settings.notificationsEnabled) { on ->
                onChange { it.copy(notificationsEnabled = on) }
                if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.allowed(context)) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            val np = settings.notifications
            fun notifPrefs(f: (NotificationPrefs) -> NotificationPrefs) = onChange { it.copy(notifications = f(it.notifications)) }
            val leadOptions = NotificationPrefs.ADVANCE_LEAD_OPTIONS

            ClashDivider()
            Text(
                stringResource(R.string.setting_adv_lead_default),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                leadOptions.forEach { mins ->
                    ClashChoiceChip(
                        selected = np.advanceReminderMin == mins,
                        onClick = { notifPrefs { it.copy(advanceReminderMin = mins) } },
                        label = if (mins == 0) stringResource(R.string.setting_off) else stringResource(R.string.setting_lead_min, mins),
                        activeTone = ClashButtonTone.GOLD,
                    )
                }
            }

            Text(
                stringResource(R.string.setting_adv_lead_cat),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
            )
            fun nextLead(cur: Int) = leadOptions[(leadOptions.indexOf(cur).let { if (it < 0) 0 else (it + 1) % leadOptions.size })]
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                for ((cat, labelRes) in listOf(
                    JobCategory.BUILDER to R.string.setting_cat_builders,
                    JobCategory.LAB to R.string.setting_cat_lab,
                    JobCategory.PET to R.string.setting_cat_pets,
                )) {
                    val label = stringResource(labelRes)
                    val cur = np.advanceReminderByCategory[cat]
                    val hasOverride = cur != null
                    ClashButton(
                        modifier = Modifier.weight(1f),
                        tone = if (hasOverride) ClashButtonTone.ROYAL_BLUE else ClashButtonTone.OAK,
                        compact = true,
                        onClick = {
                            notifPrefs { p ->
                                val nextMap = if (cur == null) {
                                    p.advanceReminderByCategory + (cat to 1)
                                } else {
                                    val nextVal = nextLead(cur)
                                    if (nextVal == 0) p.advanceReminderByCategory - cat else p.advanceReminderByCategory + (cat to nextVal)
                                }
                                p.copy(advanceReminderByCategory = nextMap)
                            }
                        },
                    ) {
                        val v = cur?.let { "${it}m" } ?: stringResource(R.string.setting_auto_default)
                        Text(
                            "$label: $v",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            ClashDivider()
            SwitchRow(stringResource(R.string.setting_waste_switch), np.boostWasteWarningEnabled) { on ->
                notifPrefs { it.copy(boostWasteWarningEnabled = on) }
            }
            if (np.boostWasteWarningEnabled) {
                val wasteLeads = NotificationPrefs.BOOST_WASTE_LEAD_OPTIONS
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.setting_waste_lead),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        wasteLeads.forEach { m ->
                            ClashChoiceChip(
                                selected = np.boostWasteLeadMin == m,
                                onClick = { notifPrefs { it.copy(boostWasteLeadMin = m) } },
                                label = "${m}m",
                                activeTone = ClashButtonTone.EMERALD,
                            )
                        }
                    }
                }
            }

            ClashDivider()
            SwitchRow(stringResource(R.string.setting_war_switch), np.warReminderEnabled) { on ->
                notifPrefs { it.copy(warReminderEnabled = on) }
            }
            if (np.warReminderEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.setting_war_lead),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        NotificationPrefs.WAR_LEAD_HOUR_OPTIONS.forEach { h ->
                            ClashChoiceChip(
                                selected = np.warReminderLeadHours == h,
                                onClick = { notifPrefs { it.copy(warReminderLeadHours = h) } },
                                label = stringResource(R.string.setting_lead_hour, h),
                                activeTone = ClashButtonTone.CRIMSON,
                            )
                        }
                    }
                }
            }

            ClashDivider()
            SwitchRow(stringResource(R.string.setting_raid_switch), np.raidReminderEnabled) { on ->
                notifPrefs { it.copy(raidReminderEnabled = on) }
            }
            if (np.raidReminderEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.setting_raid_lead),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        NotificationPrefs.RAID_LEAD_HOUR_OPTIONS.forEach { h ->
                            ClashChoiceChip(
                                selected = np.raidReminderLeadHours == h,
                                onClick = { notifPrefs { it.copy(raidReminderLeadHours = h) } },
                                label = stringResource(R.string.setting_lead_hour, h),
                                activeTone = ClashButtonTone.GOLD,
                            )
                        }
                    }
                }
            }

            ClashDivider()
            SwitchRow(
                label = if (zh) "月卡季末 24 小时提醒" else "Gold Pass 24h end reminder",
                checked = np.goldPassReminderEnabled,
                onChange = { checked -> notifPrefs { it.copy(goldPassReminderEnabled = checked) } },
            )
            SwitchRow(
                label = if (zh) "商人每周刷新 6 小时提醒" else "Trader weekly reset reminder (6h)",
                checked = np.traderReminderEnabled,
                onChange = { checked -> notifPrefs { it.copy(traderReminderEnabled = checked) } },
            )

            if (settings.notificationsEnabled && !notificationsAllowed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ClashCrimson.copy(alpha = 0.12f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.setting_notifications_blocked),
                        color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ClashButton(
                                onClick = { askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                tone = ClashButtonTone.GOLD,
                                compact = true,
                            ) {
                                Text(stringResource(R.string.btn_allow))
                            }
                        }
                        ClashButton(
                            onClick = { openNotificationSettings(context); permissionTick++ },
                            tone = ClashButtonTone.OAK,
                            compact = true,
                        ) {
                            Text(stringResource(R.string.btn_open_settings))
                        }
                    }
                }
            }
            Text(stringResource(R.string.setting_battery_hint), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            ClashButton(
                onClick = { openAppSettings(context) },
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.btn_app_settings))
            }
        }

        // Card 4: Collapsible Quick Sync Tips for players
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.quick_channels_title),
                accentColor = ClashGold,
                assetName = "alchemist",
                fallbackIconRes = R.drawable.ic_helper_alchemist,
                trailing = {
                    ClashButton(
                        onClick = { showGuide = !showGuide },
                        tone = ClashButtonTone.OAK,
                        compact = true,
                    ) {
                        Text(stringResource(if (showGuide) R.string.btn_hide else R.string.btn_show))
                    }
                },
            )
            if (showGuide) {
                SettingsGuideRow(R.drawable.ic_tile_sync, stringResource(R.string.channel_tile_title), stringResource(R.string.channel_tile_desc))
                ClashDivider()
                SettingsGuideRow(R.drawable.ic_spark, stringResource(R.string.channel_share_title), stringResource(R.string.channel_share_desc))
                ClashDivider()
                SettingsGuideRow(R.drawable.ic_widget_settings, stringResource(R.string.channel_app_title), stringResource(R.string.channel_app_desc))
            }
        }

        UnknownItemsSection(
            exports = remember(accounts, export) {
                (accounts.byTag.values.mapNotNull { it.export } + listOfNotNull(export)).distinctBy { it.tag }
            },
            user = userItems,
            onlineSettings = settings.online,
        )

        AboutSection()
    }
}

@Composable
private fun SettingsGuideRow(iconRes: Int, title: String, desc: String) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.slotBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (palette.isDark) com.kuswa.clashtimer.ui.theme.ClashGoldBright else ClashGold,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
        )
        ClashSwitch(checked = checked, onCheckedChange = onChange)
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure { openAppSettings(context) }
}

fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
