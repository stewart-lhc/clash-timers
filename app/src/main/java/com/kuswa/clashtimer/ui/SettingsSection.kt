package com.kuswa.clashtimer.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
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
import com.kuswa.clashtimer.core.BackupCodec
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.JobCategory
import com.kuswa.clashtimer.core.NotificationPrefs
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.PersonalAssetBackup
import com.kuswa.clashtimer.core.PersonalVault
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageChronicleStore
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.core.containsVerifiedTag
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.notify.Notifier
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSection(
    settings: AppSettings,
    strings: CoreStrings,
    export: VillageExport?,
    now: Long,
    refreshNonce: Int = 0,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    @Suppress("UNUSED_PARAMETER") timeOffsetSec: Long = 0L,
    @Suppress("UNUSED_PARAMETER") onSetTimeOffset: (Long) -> Unit = {},
    accounts: Accounts = Accounts(),
    userItems: UserItems = UserItems(),
    widgetCount: Int = 0,
    onOpenWidgets: (() -> Unit)? = null,
    vault: PersonalVault = PersonalVault(),
    chronicles: VillageChronicleStore = VillageChronicleStore(),
    verifiedTags: Set<String> = emptySet(),
    onExportBackup: (suspend () -> PersonalAssetBackup)? = null,
    onImportBackup: (suspend (PersonalAssetBackup) -> Unit)? = null,
    onMarkTagVerified: (suspend (String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()

    var permissionTick by remember { mutableIntStateOf(0) }
    var showGuide by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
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
                    Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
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
                        leadingIconRes = R.drawable.ic_globe,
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
                    Icon(painterResource(R.drawable.ic_globe), contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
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
                SegmentedIconPillBar(
                    items = listOf(
                        SegmentedTabItem(CountdownStyle.TIME_LEFT, stringResource(R.string.time_style_left_short), R.drawable.ic_clock),
                        SegmentedTabItem(CountdownStyle.FINISH_TIME, stringResource(R.string.time_style_finish_short), R.drawable.ic_calendar),
                        SegmentedTabItem(CountdownStyle.BOTH, stringResource(R.string.time_style_both_short), R.drawable.ic_info),
                    ),
                    selected = settings.countdownStyle,
                    onSelect = { style -> onChange { it.copy(countdownStyle = style) } },
                )
            }
        }

        // Card 2: Online Sync (pull down page to refresh)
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
            SwitchRow(
                label = stringResource(R.string.setting_online_switch),
                checked = os.enabled,
                iconRes = R.drawable.ic_sync,
            ) { on ->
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
                                leadingIconRes = R.drawable.ic_clock,
                            )
                        }
                    }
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
                fallbackIconRes = R.drawable.ic_bell,
                badgeText = if (notificationsAllowed) stringResource(R.string.notif_status_enabled) else stringResource(R.string.notif_status_blocked),
                badgeColor = if (notificationsAllowed) {
                    if (palette.isDark) ClashEmeraldBright else ClashEmerald
                } else {
                    if (palette.isDark) ClashCrimsonBright else ClashCrimson
                },
            )
            SwitchRow(
                label = stringResource(R.string.setting_notifications_switch),
                checked = settings.notificationsEnabled,
                iconRes = R.drawable.ic_bell,
            ) { on ->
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
                        leadingIconRes = if (mins == 0) R.drawable.ic_close else R.drawable.ic_clock,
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
                for ((cat, spec) in listOf(
                    JobCategory.BUILDER to Triple(R.string.setting_cat_builders, R.drawable.ic_cat_building, GameIds.BUILDERS_HUT.toString()),
                    JobCategory.LAB to Triple(R.string.setting_cat_lab, R.drawable.ic_cat_spell, GameIds.LABORATORY.toString()),
                    JobCategory.PET to Triple(R.string.setting_cat_pets, R.drawable.ic_cat_pet, GameIds.PET_HOUSE.toString()),
                )) {
                    val (labelRes, catIcon, catAsset) = spec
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
                        val v = cur?.let { stringResource(R.string.setting_lead_min, it) } ?: stringResource(R.string.setting_auto_default)
                        AssetArtworkIcon(
                            assetName = catAsset,
                            fallbackRes = catIcon,
                            size = 16.dp,
                            tintFallback = palette.textPrimary,
                        )
                        Spacer(Modifier.width(4.dp))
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
            SwitchRow(
                label = stringResource(R.string.setting_waste_switch),
                checked = np.boostWasteWarningEnabled,
                iconRes = R.drawable.ic_flame,
                assetName = "builder_potion",
            ) { on ->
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
                                label = stringResource(R.string.setting_lead_min, m),
                                activeTone = ClashButtonTone.EMERALD,
                            )
                        }
                    }
                }
            }

            ClashDivider()
            SwitchRow(
                label = stringResource(R.string.setting_war_switch),
                checked = np.warReminderEnabled,
                iconRes = R.drawable.ic_sword,
                assetName = ArmyCatalog.ICON_CLAN_WAR,
            ) { on ->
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
            SwitchRow(
                label = stringResource(R.string.setting_raid_switch),
                checked = np.raidReminderEnabled,
                iconRes = R.drawable.ic_trophy,
                assetName = ArmyCatalog.ICON_RAID_ATTACK,
            ) { on ->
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
                label = stringResource(R.string.setting_gold_pass_reminder),
                checked = np.goldPassReminderEnabled,
                iconRes = R.drawable.ic_calendar,
                assetName = ArmyCatalog.ICON_GOLD_PASS,
            ) { checked ->
                notifPrefs { it.copy(goldPassReminderEnabled = checked) }
            }
            SwitchRow(
                label = stringResource(R.string.setting_trader_reminder),
                checked = np.traderReminderEnabled,
                iconRes = R.drawable.ic_gem,
                assetName = ArmyCatalog.ICON_TRADER,
            ) { checked ->
                notifPrefs { it.copy(traderReminderEnabled = checked) }
            }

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
                                Icon(painterResource(R.drawable.ic_bell), contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.btn_allow))
                            }
                        }
                        ClashButton(
                            onClick = { openNotificationSettings(context); permissionTick++ },
                            tone = ClashButtonTone.OAK,
                            compact = true,
                        ) {
                            Icon(painterResource(R.drawable.ic_tools), contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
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
                Icon(painterResource(R.drawable.ic_tools), contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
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
                        Icon(
                            painter = painterResource(if (showGuide) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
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
            refreshNonce = refreshNonce,
        )

        if (onExportBackup != null && onImportBackup != null) {
            BackupAndVerificationCard(
                accounts = accounts,
                settings = settings,
                vault = vault,
                chronicles = chronicles,
                verifiedTags = verifiedTags,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onMarkTagVerified = onMarkTagVerified,
            )
        }

        AboutSection()
    }
}

@Composable
private fun BackupAndVerificationCard(
    accounts: Accounts,
    settings: AppSettings,
    vault: PersonalVault,
    chronicles: VillageChronicleStore,
    verifiedTags: Set<String>,
    onExportBackup: suspend () -> PersonalAssetBackup,
    onImportBackup: suspend (PersonalAssetBackup) -> Unit,
    onMarkTagVerified: (suspend (String) -> Unit)?,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()

    val totalChronicleDays = remember(chronicles) {
        chronicles.byTag.values.sumOf { it.snapshots.size }
    }
    val activeTag = accounts.current ?: accounts.currentState.export?.tag
    val isCurrentVerified = verifiedTags.containsVerifiedTag(activeTag)

    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreInput by remember { mutableStateOf("") }
    var showVerifyDialog by remember { mutableStateOf(false) }

    val exportedFmt = stringResource(R.string.backup_copied_msg)
    val restoreOkMsg = stringResource(R.string.backup_restore_ok)
    val restoreFailMsg = stringResource(R.string.backup_restore_invalid)

    if (showRestoreDialog) {
        ClashDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = stringResource(R.string.backup_restore_btn),
            confirmButton = {
                ClashButton(
                    onClick = {
                        val parsed = BackupCodec.decodeFromCode(restoreInput)
                        parsed.fold(
                            onSuccess = { bundle ->
                                scope.launch {
                                    onImportBackup(bundle)
                                    statusBanner = true to restoreOkMsg
                                    restoreInput = ""
                                    showRestoreDialog = false
                                }
                            },
                            onFailure = {
                                statusBanner = false to restoreFailMsg
                            },
                        )
                    },
                    enabled = restoreInput.isNotBlank(),
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.backup_restore_confirm))
                }
            },
            dismissButton = {
                ClashButton(
                    onClick = { showRestoreDialog = false },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.backup_restore_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                ClashButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clip.isNullOrBlank()) restoreInput = clip
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                ) {
                    Text(stringResource(R.string.vault_paste_clipboard))
                }
                ClashTextField(
                    value = restoreInput,
                    onValueChange = { restoreInput = it },
                    placeholder = BackupCodec.PREFIX + "...",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showVerifyDialog && activeTag != null && onMarkTagVerified != null) {
        VerifyPlayerTokenDialog(
            playerTag = activeTag,
            onlineSettings = settings.online,
            onMarkVerified = onMarkTagVerified,
            onResult = { ok, message -> statusBanner = ok to message },
            onDismiss = { showVerifyDialog = false },
        )
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.backup_card_title),
            accentColor = ClashEmerald,
            assetName = ArmyCatalog.ICON_BOOK_EVERYTHING,
            fallbackIconRes = R.drawable.ic_bookmark,
            badgeText = if (isCurrentVerified) stringResource(R.string.verify_badge_done) else null,
            badgeColor = ClashEmerald,
        )
        Text(
            text = stringResource(R.string.backup_summary_fmt, vault.items.size, totalChronicleDays, verifiedTags.size),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )

        if (statusBanner != null) {
            val (ok, msg) = statusBanner!!
            val tone = if (ok) (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
            else (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = tone,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ClashButton(
                onClick = {
                    scope.launch {
                        val bundle = onExportBackup()
                        val code = BackupCodec.encodeToCode(bundle)
                        ClashDeepLinkLauncher.copyToClipboard(context, "CCBuddy Backup", code)
                        statusBanner = true to "$exportedFmt (${code.length} chars)"
                    }
                },
                tone = ClashButtonTone.GOLD,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.backup_copy_btn), maxLines = 1)
            }
            ClashButton(
                onClick = { showRestoreDialog = true },
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.backup_restore_btn), maxLines = 1)
            }
        }

        if (activeTag != null && onMarkTagVerified != null) {
            ClashDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.verify_row_title, activeTag),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = stringResource(if (isCurrentVerified) R.string.verify_row_done_desc else R.string.verify_row_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
                ClashButton(
                    onClick = { showVerifyDialog = true },
                    tone = if (isCurrentVerified) ClashButtonTone.OAK else ClashButtonTone.EMERALD,
                    compact = true,
                ) {
                    Text(stringResource(if (isCurrentVerified) R.string.verify_recheck_btn else R.string.verify_btn), maxLines = 1)
                }
            }
        }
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
                tint = if (palette.isDark) ClashGoldBright else ClashGold,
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
fun SwitchRow(
    label: String,
    checked: Boolean,
    @DrawableRes iconRes: Int? = null,
    assetName: String? = null,
    onChange: (Boolean) -> Unit,
) {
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
        if (assetName != null) {
            AssetArtworkIcon(
                assetName = assetName,
                fallbackRes = iconRes ?: R.drawable.ic_info,
                size = 20.dp,
                tintFallback = if (checked) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textSecondary,
            )
        } else if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (checked) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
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
