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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.semantics.Role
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
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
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
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionTick++ }
    val notificationsAllowed = remember(now, permissionTick) { Notifier.allowed(context) }

    // Sheet & dialog states (progressive disclosure)
    var editName by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showTimeStyleSheet by remember { mutableStateOf(false) }
    var showNotifRulesSheet by remember { mutableStateOf(false) }
    var showSyncIntervalSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var showUnknownItemsSheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }

    val goldTint = if (palette.isDark) ClashGoldBright else ClashGold
    val crimsonTint = if (palette.isDark) ClashCrimsonBright else ClashCrimson

    val os = settings.online
    val np = settings.notifications
    fun onlinePrefs(f: (OnlineSettings) -> OnlineSettings) = onChange { it.copy(online = f(it.online)) }
    fun notifPrefs(f: (NotificationPrefs) -> NotificationPrefs) = onChange { it.copy(notifications = f(it.notifications)) }

    val allExports = remember(accounts, export) {
        (accounts.byTag.values.mapNotNull { it.export } + listOfNotNull(export)).distinctBy { it.tag }
    }
    val unknownCount = rememberUnknownItemsCount(allExports, userItems)

    val activeTag = accounts.current ?: accounts.currentState.export?.tag
    val isCurrentVerified = verifiedTags.containsVerifiedTag(activeTag)
    val totalChronicleDays = remember(chronicles) { chronicles.byTag.values.sumOf { it.snapshots.size } }
    val version = remember { appVersionName(context).removeSuffix("-custom").ifEmpty { "" } }

    // --- Dialogs & Bottom Sheets ---
    if (editName) {
        PlayerNameDialog(
            current = settings.playerName,
            firstLaunch = false,
            onDone = { name -> onChange { it.copy(playerName = name) }; editName = false },
            onDismiss = { editName = false },
        )
    }

    if (showLanguageSheet) {
        val options = remember { listOf(AppLanguage.SYSTEM) + AppLanguage.supported }
        ClashBottomSheet(
            title = stringResource(R.string.setting_language),
            onDismissRequest = { showLanguageSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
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
                            showLanguageSheet = false
                            if (!selected) onChange { it.copy(language = lang) }
                        },
                    )
                }
            }
        }
    }

    if (showTimeStyleSheet) {
        ClashBottomSheet(
            title = stringResource(R.string.setting_widget_times),
            onDismissRequest = { showTimeStyleSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple(CountdownStyle.TIME_LEFT, stringResource(R.string.time_style_left_short), R.drawable.ic_clock_mono),
                    Triple(CountdownStyle.FINISH_TIME, stringResource(R.string.time_style_finish_short), R.drawable.ic_calendar),
                    Triple(CountdownStyle.BOTH, stringResource(R.string.time_style_both_short), R.drawable.ic_info),
                ).forEach { (style, label, iconRes) ->
                    ClashRadioTile(
                        label = label,
                        selected = settings.countdownStyle == style,
                        leadingIconRes = iconRes,
                        onClick = {
                            showTimeStyleSheet = false
                            onChange { it.copy(countdownStyle = style) }
                        },
                    )
                }
            }
        }
    }

    if (showNotifRulesSheet) {
        NotificationRulesSheet(
            settings = settings,
            notificationsAllowed = notificationsAllowed,
            onAskPermission = { askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
            onOpenNotificationSettings = { openNotificationSettings(context); permissionTick++ },
            onUpdateNotif = ::notifPrefs,
            onDismiss = { showNotifRulesSheet = false },
        )
    }

    if (showSyncIntervalSheet) {
        ClashBottomSheet(
            title = stringResource(R.string.setting_online_refresh_interval),
            subtitle = stringResource(R.string.setting_online_cn_note),
            onDismissRequest = { showSyncIntervalSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OnlineSettings.REFRESH_INTERVAL_OPTIONS.forEach { mins ->
                    ClashRadioTile(
                        label = stringResource(R.string.setting_online_refresh_min, mins),
                        selected = os.refreshIntervalMin == mins,
                        leadingIconRes = R.drawable.ic_clock_mono,
                        onClick = {
                            onlinePrefs { it.copy(refreshIntervalMin = mins) }
                            showSyncIntervalSheet = false
                        },
                    )
                }
            }
        }
    }

    if (showBackupSheet && onExportBackup != null && onImportBackup != null) {
        BackupRestoreSheet(
            vaultCount = vault.items.size,
            chronicleDays = totalChronicleDays,
            verifiedCount = verifiedTags.size,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            onDismiss = { showBackupSheet = false },
        )
    }

    if (showVerifyDialog && activeTag != null && onMarkTagVerified != null) {
        VerifyPlayerTokenDialog(
            playerTag = activeTag,
            onlineSettings = os,
            onMarkVerified = onMarkTagVerified,
            onResult = { _, _ -> },
            onDismiss = { showVerifyDialog = false },
        )
    }

    if (showUnknownItemsSheet) {
        UnknownItemsSheet(
            exports = allExports,
            user = userItems,
            onlineSettings = os,
            refreshNonce = refreshNonce,
            onDismiss = { showUnknownItemsSheet = false },
        )
    }

    if (showGuideSheet) {
        ClashBottomSheet(
            title = stringResource(R.string.quick_channels_title),
            onDismissRequest = { showGuideSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsGuideRow(R.drawable.ic_tile_sync, stringResource(R.string.channel_tile_title), stringResource(R.string.channel_tile_desc))
                ClashDivider()
                SettingsGuideRow(R.drawable.ic_spark, stringResource(R.string.channel_share_title), stringResource(R.string.channel_share_desc))
                ClashDivider()
                SettingsGuideRow(R.drawable.ic_widget_settings, stringResource(R.string.channel_app_title), stringResource(R.string.channel_app_desc))
            }
        }
    }

    if (showAboutSheet) {
        AboutSheet(onDismiss = { showAboutSheet = false })
    }

    // --- 4 Clean Grouped Sections (Apple HIG / ReadYou style) ---
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Group 1: Profile & Display
        ClashSectionLabel(stringResource(R.string.setting_profile_title))
        ClashCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            ClashSettingRow(
                title = stringResource(R.string.setting_player_name),
                iconRes = R.drawable.ic_user,
                iconTint = goldTint,
                valueText = settings.displayName(strings),
                onClick = { editName = true },
            )
            ClashDivider()
            val langLabel = if (settings.language == AppLanguage.SYSTEM) {
                LocaleController.resolvedLanguage(context).nativeName
            } else {
                settings.language.nativeName
            }
            ClashSettingRow(
                title = stringResource(R.string.setting_language),
                iconRes = R.drawable.ic_globe,
                iconTint = goldTint,
                valueText = langLabel,
                onClick = { showLanguageSheet = true },
            )
            ClashDivider()
            val timeStyleLabel = when (settings.countdownStyle) {
                CountdownStyle.TIME_LEFT -> stringResource(R.string.time_style_left_short)
                CountdownStyle.FINISH_TIME -> stringResource(R.string.time_style_finish_short)
                CountdownStyle.BOTH -> stringResource(R.string.time_style_both_short)
            }
            ClashSettingRow(
                title = stringResource(R.string.setting_widget_times),
                iconRes = R.drawable.ic_clock_mono,
                iconTint = goldTint,
                valueText = timeStyleLabel,
                onClick = { showTimeStyleSheet = true },
            )
            if (onOpenWidgets != null) {
                ClashDivider()
                ClashSettingRow(
                    title = stringResource(R.string.setting_widgets_card_title),
                    iconRes = R.drawable.ic_coc_nav_widgets,
                    iconTint = goldTint,
                    valueText = if (widgetCount > 0) widgetCount.toString() else null,
                    onClick = onOpenWidgets,
                )
            }
        }

        // Group 2: Notifications & Sync
        ClashSectionLabel(stringResource(R.string.setting_notifications_title))
        ClashCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            ClashSettingRow(
                title = stringResource(R.string.setting_notifications_switch),
                subtitle = if (settings.notificationsEnabled && !notificationsAllowed) {
                    stringResource(R.string.notif_status_blocked)
                } else null,
                iconRes = R.drawable.ic_bell,
                iconTint = if (settings.notificationsEnabled && !notificationsAllowed) crimsonTint else goldTint,
                trailing = {
                    ClashSwitch(
                        checked = settings.notificationsEnabled && notificationsAllowed,
                        onCheckedChange = { on ->
                            onChange { it.copy(notificationsEnabled = on) }
                            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.allowed(context)) {
                                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                },
                onClick = {
                    val on = !settings.notificationsEnabled
                    onChange { it.copy(notificationsEnabled = on) }
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.allowed(context)) {
                        askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
            ClashDivider()
            val leadTxt = if (np.advanceReminderMin == 0) {
                stringResource(R.string.setting_off)
            } else {
                stringResource(R.string.setting_lead_min, np.advanceReminderMin)
            }
            val activeRuleParts = listOfNotNull(
                leadTxt,
                if (np.warReminderEnabled) stringResource(R.string.nav_war) else null,
                if (np.raidReminderEnabled) stringResource(R.string.event_short_raid) else null,
            ).joinToString(" · ")
            ClashSettingRow(
                title = stringResource(R.string.setting_adv_lead_default),
                subtitle = activeRuleParts,
                iconRes = R.drawable.ic_tune,
                iconTint = goldTint,
                onClick = { showNotifRulesSheet = true },
            )
            ClashDivider()
            ClashSettingRow(
                title = stringResource(R.string.setting_online_title),
                iconRes = R.drawable.ic_sync,
                iconTint = goldTint,
                trailing = {
                    ClashSwitch(
                        checked = os.enabled,
                        onCheckedChange = { on -> onlinePrefs { it.copy(enabled = on) } },
                    )
                },
                onClick = { onlinePrefs { it.copy(enabled = !os.enabled) } },
            )
            AnimatedVisibility(
                visible = os.enabled,
                enter = expandVertically(ClashMotion.defaultSpatial()) + fadeIn(ClashMotion.effects()),
                exit = shrinkVertically(ClashMotion.defaultSpatial()) + fadeOut(ClashMotion.effects()),
            ) {
                Column {
                    ClashDivider()
                    ClashSettingRow(
                        title = stringResource(R.string.setting_online_refresh_interval),
                        iconRes = R.drawable.ic_clock_mono,
                        iconTint = goldTint,
                        valueText = stringResource(R.string.setting_online_refresh_min, os.refreshIntervalMin),
                        onClick = { showSyncIntervalSheet = true },
                    )
                }
            }
            ClashDivider()
            ClashSettingRow(
                title = stringResource(R.string.btn_app_settings),
                iconRes = R.drawable.ic_tools,
                iconTint = goldTint,
                onClick = { openAppSettings(context) },
            )
        }

        // Group 3: Data & Account
        if ((onExportBackup != null && onImportBackup != null) || (activeTag != null && onMarkTagVerified != null) || unknownCount > 0) {
            ClashSectionLabel(stringResource(R.string.backup_card_title))
            ClashCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                var needsDivider = false
                if (onExportBackup != null && onImportBackup != null) {
                    ClashSettingRow(
                        title = stringResource(R.string.backup_card_title),
                        subtitle = stringResource(R.string.backup_summary_fmt, vault.items.size, totalChronicleDays, verifiedTags.size),
                        iconRes = R.drawable.ic_bookmark,
                        iconTint = goldTint,
                        onClick = { showBackupSheet = true },
                    )
                    needsDivider = true
                }
                if (activeTag != null && onMarkTagVerified != null) {
                    if (needsDivider) ClashDivider()
                    ClashSettingRow(
                        title = stringResource(R.string.verify_row_title, activeTag),
                        subtitle = stringResource(if (isCurrentVerified) R.string.verify_row_done_desc else R.string.verify_row_desc),
                        iconRes = R.drawable.ic_shield,
                        iconTint = goldTint,
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isCurrentVerified) {
                                    VerifiedSealIcon(size = 16.dp)
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    tint = palette.textSecondary.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = { showVerifyDialog = true },
                    )
                    needsDivider = true
                }
                if (unknownCount > 0) {
                    if (needsDivider) ClashDivider()
                    ClashSettingRow(
                        title = stringResource(R.string.unknown_items_title),
                        iconRes = R.drawable.ic_info,
                        iconTint = goldTint,
                        valueText = unknownCount.toString(),
                        onClick = { showUnknownItemsSheet = true },
                    )
                }
            }
        }

        // Group 4: Help & About
        ClashSectionLabel(stringResource(R.string.about_title))
        ClashCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            ClashSettingRow(
                title = stringResource(R.string.quick_channels_title),
                iconRes = R.drawable.ic_spark,
                iconTint = goldTint,
                onClick = { showGuideSheet = true },
            )
            ClashDivider()
            ClashSettingRow(
                title = stringResource(R.string.about_title),
                iconRes = R.drawable.ic_info,
                iconTint = goldTint,
                valueText = version.takeIf { it.isNotEmpty() }?.let { "v$it" },
                onClick = { showAboutSheet = true },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationRulesSheet(
    settings: AppSettings,
    notificationsAllowed: Boolean,
    onAskPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onUpdateNotif: ((NotificationPrefs) -> NotificationPrefs) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = ClashTheme.colors
    val np = settings.notifications
    val leadOptions = NotificationPrefs.ADVANCE_LEAD_OPTIONS
    fun nextLead(cur: Int) = leadOptions[(leadOptions.indexOf(cur).let { if (it < 0) 0 else (it + 1) % leadOptions.size })]

    ClashBottomSheet(
        title = stringResource(R.string.setting_notifications_title),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (settings.notificationsEnabled && !notificationsAllowed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ClashCrimson.copy(alpha = 0.12f))
                        .padding(12.dp),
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
                                onClick = onAskPermission,
                                tone = ClashButtonTone.GOLD,
                                compact = true,
                            ) {
                                Icon(painterResource(R.drawable.ic_bell), contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.btn_allow))
                            }
                        }
                        ClashButton(
                            onClick = onOpenNotificationSettings,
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

            SettingChipGroup(label = stringResource(R.string.setting_adv_lead_default)) {
                leadOptions.forEach { mins ->
                    ClashChoiceChip(
                        selected = np.advanceReminderMin == mins,
                        onClick = { onUpdateNotif { it.copy(advanceReminderMin = mins) } },
                        label = if (mins == 0) stringResource(R.string.setting_off) else stringResource(R.string.setting_lead_min, mins),
                        activeTone = ClashButtonTone.GOLD,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.setting_adv_lead_cat),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for ((cat, spec) in listOf(
                        JobCategory.BUILDER to Triple(R.string.setting_cat_builders, R.drawable.ic_cat_building, GameIds.BUILDERS_HUT.toString()),
                        JobCategory.LAB to Triple(R.string.setting_cat_lab, R.drawable.ic_cat_spell, GameIds.LABORATORY.toString()),
                        JobCategory.PET to Triple(R.string.setting_cat_pets, R.drawable.ic_cat_pet, GameIds.PET_HOUSE.toString()),
                    )) {
                        val (labelRes, catIcon, catAsset) = spec
                        val label = stringResource(labelRes)
                        val cur = np.advanceReminderByCategory[cat]
                        val hasOverride = cur != null
                        val valueLabel = cur?.let { stringResource(R.string.setting_lead_min, it) }
                            ?: stringResource(R.string.setting_auto_default)
                        CategoryLeadTile(
                            label = label,
                            valueLabel = valueLabel,
                            hasOverride = hasOverride,
                            catAsset = catAsset,
                            catIcon = catIcon,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onUpdateNotif { p ->
                                    val nextMap = if (cur == null) {
                                        p.advanceReminderByCategory + (cat to 1)
                                    } else {
                                        val nextVal = nextLead(cur)
                                        if (nextVal == 0) p.advanceReminderByCategory - cat else p.advanceReminderByCategory + (cat to nextVal)
                                    }
                                    p.copy(advanceReminderByCategory = nextMap)
                                }
                            },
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
                onUpdateNotif { it.copy(boostWasteWarningEnabled = on) }
            }
            if (np.boostWasteWarningEnabled) {
                SettingChipGroup(label = stringResource(R.string.setting_waste_lead)) {
                    NotificationPrefs.BOOST_WASTE_LEAD_OPTIONS.forEach { m ->
                        ClashChoiceChip(
                            selected = np.boostWasteLeadMin == m,
                            onClick = { onUpdateNotif { it.copy(boostWasteLeadMin = m) } },
                            label = stringResource(R.string.setting_lead_min, m),
                            activeTone = ClashButtonTone.GOLD,
                        )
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
                onUpdateNotif { it.copy(warReminderEnabled = on) }
            }
            if (np.warReminderEnabled) {
                SettingChipGroup(label = stringResource(R.string.setting_war_lead)) {
                    NotificationPrefs.WAR_LEAD_HOUR_OPTIONS.forEach { h ->
                        ClashChoiceChip(
                            selected = np.warReminderLeadHours == h,
                            onClick = { onUpdateNotif { it.copy(warReminderLeadHours = h) } },
                            label = stringResource(R.string.setting_lead_hour, h),
                            activeTone = ClashButtonTone.GOLD,
                        )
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
                onUpdateNotif { it.copy(raidReminderEnabled = on) }
            }
            if (np.raidReminderEnabled) {
                SettingChipGroup(label = stringResource(R.string.setting_raid_lead)) {
                    NotificationPrefs.RAID_LEAD_HOUR_OPTIONS.forEach { h ->
                        ClashChoiceChip(
                            selected = np.raidReminderLeadHours == h,
                            onClick = { onUpdateNotif { it.copy(raidReminderLeadHours = h) } },
                            label = stringResource(R.string.setting_lead_hour, h),
                            activeTone = ClashButtonTone.GOLD,
                        )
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
                onUpdateNotif { it.copy(goldPassReminderEnabled = checked) }
            }
            SwitchRow(
                label = stringResource(R.string.setting_trader_reminder),
                checked = np.traderReminderEnabled,
                iconRes = R.drawable.ic_gem,
                assetName = ArmyCatalog.ICON_TRADER,
            ) { checked ->
                onUpdateNotif { it.copy(traderReminderEnabled = checked) }
            }
        }
    }
}

@Composable
private fun BackupRestoreSheet(
    vaultCount: Int,
    chronicleDays: Int,
    verifiedCount: Int,
    onExportBackup: suspend () -> PersonalAssetBackup,
    onImportBackup: suspend (PersonalAssetBackup) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()

    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var restoreInput by remember { mutableStateOf("") }

    val exportedFmt = stringResource(R.string.backup_copied_msg)
    val restoreOkMsg = stringResource(R.string.backup_restore_ok)
    val restoreFailMsg = stringResource(R.string.backup_restore_invalid)

    ClashBottomSheet(
        title = stringResource(R.string.backup_card_title),
        subtitle = stringResource(R.string.backup_summary_fmt, vaultCount, chronicleDays, verifiedCount),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.backup_copy_btn), maxLines = 1)
            }

            ClashDivider()

            Text(
                text = stringResource(R.string.backup_restore_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ClashTextField(
                    value = restoreInput,
                    onValueChange = { restoreInput = it },
                    placeholder = BackupCodec.PREFIX + "...",
                    singleLine = false,
                    modifier = Modifier.weight(1f),
                )
                ClashIconButton(
                    iconRes = R.drawable.ic_copy,
                    contentDescription = stringResource(R.string.vault_paste_clipboard),
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clip.isNullOrBlank()) restoreInput = clip
                    },
                    style = ClashIconButtonStyle.TONAL,
                    size = 40.dp,
                )
            }

            ClashButton(
                onClick = {
                    val parsed = BackupCodec.decodeFromCode(restoreInput)
                    parsed.fold(
                        onSuccess = { bundle ->
                            scope.launch {
                                onImportBackup(bundle)
                                statusBanner = true to restoreOkMsg
                                restoreInput = ""
                            }
                        },
                        onFailure = {
                            statusBanner = false to restoreFailMsg
                        },
                    )
                },
                enabled = restoreInput.isNotBlank(),
                tone = ClashButtonTone.EMERALD,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.backup_restore_confirm), maxLines = 1)
            }
        }
    }
}

@Composable
private fun SettingsGuideRow(iconRes: Int, title: String, desc: String) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.slotBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (palette.isDark) ClashGoldBright else ClashGold,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingChipGroup(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = ClashTheme.colors.textSecondary,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun CategoryLeadTile(
    label: String,
    valueLabel: String,
    hasOverride: Boolean,
    catAsset: String,
    @DrawableRes catIcon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    val haptic = rememberHapticTick()
    val shape = RoundedCornerShape(12.dp)
    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    val bgColor = if (hasOverride) {
        brandGold.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
    } else {
        palette.slotBg
    }
    val titleColor = if (hasOverride) brandGold else palette.textPrimary
    val valueColor = if (hasOverride) titleColor else palette.textSecondary

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .clickable(role = Role.Button) {
                haptic()
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AssetArtworkIcon(
                assetName = catAsset,
                fallbackRes = catIcon,
                size = 15.dp,
                tintFallback = titleColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (hasOverride) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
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
