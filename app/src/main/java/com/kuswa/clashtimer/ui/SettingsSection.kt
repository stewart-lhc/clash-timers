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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.BoostSettings
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.JobCategory
import com.kuswa.clashtimer.core.NotificationPrefs
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.notify.Notifier
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashElixir
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold

private const val H = 3600L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSection(
    settings: AppSettings,
    export: VillageExport?,
    now: Long,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    timeOffsetSec: Long = 0L,
    onSetTimeOffset: ((Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese
    val b = settings.boosts
    fun boosts(f: (BoostSettings) -> BoostSettings) = onChange { it.copy(boosts = f(it.boosts)) }

    var permissionTick by remember { mutableIntStateOf(0) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionTick++ }
    val notificationsAllowed = remember(now, permissionTick) { Notifier.allowed(context) }

    if (showLanguagePicker) {
        val options = remember { listOf(AppLanguage.SYSTEM) + AppLanguage.supported }
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text(stringResource(R.string.setting_language)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    options.forEach { lang ->
                        val selected = settings.language == lang
                        val label = if (lang == AppLanguage.SYSTEM) stringResource(R.string.lang_system) else lang.nativeName
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                )
                                .clickable {
                                    showLanguagePicker = false
                                    if (!selected) onChange { it.copy(language = lang) }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Card 1: Profile, Language & Time format
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_profile_title),
                accentColor = ClashGold,
            )

            var editName by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.setting_player_name), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(settings.displayName(strings), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { editName = true }) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(15.dp))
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

            // 22 Official Clash of Clans Languages selector
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .clickable { showLanguagePicker = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.setting_language), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (settings.language == AppLanguage.SYSTEM) {
                            "${stringResource(R.string.lang_system)} (${LocaleController.resolvedLanguage(context).nativeName})"
                        } else {
                            settings.language.nativeName
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(onClick = { showLanguagePicker = true }) {
                    Text(stringResource(R.string.btn_change))
                }
            }

            Text(stringResource(R.string.setting_widget_times), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((style, labelRes) in listOf(
                    CountdownStyle.TIME_LEFT to R.string.time_style_left,
                    CountdownStyle.FINISH_TIME to R.string.time_style_finish,
                    CountdownStyle.BOTH to R.string.time_style_both,
                )) {
                    val selected = settings.countdownStyle == style
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onChange { it.copy(countdownStyle = style) } }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Text(stringResource(labelRes), modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Card 2: Notifications & Boost Waste Alerts
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_notifications_title),
                accentColor = ClashAmberWarn,
                badgeText = if (notificationsAllowed) stringResource(R.string.notif_status_enabled) else stringResource(R.string.notif_status_blocked),
                badgeColor = if (notificationsAllowed) ClashEmerald else ClashCrimson,
            )
            SwitchRow(stringResource(R.string.setting_notifications_switch), settings.notificationsEnabled) { on ->
                onChange { it.copy(notificationsEnabled = on) }
                if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.allowed(context)) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            val np = settings.notifications
            fun notifPrefs(f: (NotificationPrefs) -> NotificationPrefs) = onChange { it.copy(notifications = f(it.notifications)) }
            val leadOptions = listOf(0, 5, 15, 30, 60)

            Text(stringResource(R.string.setting_adv_lead_default), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                leadOptions.forEach { mins ->
                    FilterChip(
                        selected = np.advanceReminderMin == mins,
                        onClick = { notifPrefs { it.copy(advanceReminderMin = mins) } },
                        label = {
                            Text(
                                if (mins == 0) stringResource(R.string.setting_off) else stringResource(R.string.setting_lead_min, mins),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }

            Text(stringResource(R.string.setting_adv_lead_cat), style = MaterialTheme.typography.labelLarge)
            fun nextLead(cur: Int) = leadOptions[(leadOptions.indexOf(cur).let { if (it < 0) 0 else (it + 1) % leadOptions.size })]
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                for ((cat, labelRes) in listOf(
                    JobCategory.BUILDER to R.string.setting_cat_builders,
                    JobCategory.LAB to R.string.setting_cat_lab,
                    JobCategory.PET to R.string.setting_cat_pets,
                )) {
                    val label = stringResource(labelRes)
                    val cur = np.advanceReminderByCategory[cat]
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            notifPrefs { p ->
                                val nextMap = if (cur == null) {
                                    p.advanceReminderByCategory + (cat to 15)
                                } else {
                                    val nextVal = nextLead(cur)
                                    if (nextVal == 0) p.advanceReminderByCategory - cat else p.advanceReminderByCategory + (cat to nextVal)
                                }
                                p.copy(advanceReminderByCategory = nextMap)
                            }
                        },
                    ) {
                        val v = cur?.let { "${it}m" } ?: stringResource(R.string.setting_auto_default)
                        Text("$label: $v", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            SwitchRow(stringResource(R.string.setting_waste_switch), np.boostWasteWarningEnabled) { on ->
                notifPrefs { it.copy(boostWasteWarningEnabled = on) }
            }
            if (np.boostWasteWarningEnabled) {
                val wasteLeads = listOf(5, 15, 30)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.setting_waste_lead), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        wasteLeads.forEach { m ->
                            FilterChip(
                                selected = np.boostWasteLeadMin == m,
                                onClick = { notifPrefs { it.copy(boostWasteLeadMin = m) } },
                                label = { Text("${m}m", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            if (settings.notificationsEnabled && !notificationsAllowed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ClashCrimson.copy(alpha = 0.1f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(R.string.setting_notifications_blocked), color = ClashCrimson, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text(stringResource(R.string.btn_allow))
                            }
                        }
                        OutlinedButton(onClick = { openNotificationSettings(context); permissionTick++ }) {
                            Text(stringResource(R.string.btn_open_settings))
                        }
                    }
                }
            }
            Text(stringResource(R.string.setting_battery_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { openAppSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.btn_app_settings))
            }
        }

        // Card 3: Accessibility Auto-Sync
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_autosync_title),
                accentColor = ClashEmerald,
            )
            SwitchRow(
                stringResource(R.string.setting_autosync_switch),
                settings.autoSyncEnabled,
            ) { on ->
                onChange { it.copy(autoSyncEnabled = on) }
            }
            Text(
                stringResource(R.string.setting_autosync_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.onFailure { openAppSettings(context) }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.btn_accessibility)) }
                OutlinedButton(
                    onClick = { openAppSettings(context) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.btn_app_info)) }
            }
        }

        // Card 4: Collapsible Advanced Numeric Tuning
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.setting_advanced_title),
                accentColor = MaterialTheme.colorScheme.primary,
                trailing = {
                    TextButton(onClick = { showAdvanced = !showAdvanced }) {
                        Text(stringResource(if (showAdvanced) R.string.btn_hide else R.string.btn_show))
                    }
                },
            )
            if (!showAdvanced) {
                Text(
                    stringResource(R.string.setting_advanced_collapsed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(stringResource(R.string.setting_potions_title), style = MaterialTheme.typography.labelLarge, color = ClashElixir)
                HoursStepper(stringResource(R.string.setting_builder_potion), "builder_potion", R.drawable.ic_builder_potion, b.builderPotionSavingSec, 1..47) { v -> boosts { it.copy(builderPotionSavingSec = v) } }
                HoursStepper(stringResource(R.string.setting_builder_bite), "builder_bite", R.drawable.ic_builder_bite, b.builderBiteSavingSec, 1..23) { v -> boosts { it.copy(builderBiteSavingSec = v) } }
                HoursStepper(stringResource(R.string.setting_research_potion), "research_potion", R.drawable.ic_research_potion, b.researchPotionSavingSec, 1..47) { v -> boosts { it.copy(researchPotionSavingSec = v) } }
                HoursStepper(stringResource(R.string.setting_pet_potion), "pet_potion", R.drawable.ic_pet_potion, b.petPotionSavingSec, 1..47) { v -> boosts { it.copy(petPotionSavingSec = v) } }
                HoursStepper(stringResource(R.string.setting_study_soup), "study_soup", R.drawable.ic_study_soup, b.studySoupSavingSec, 1..23) { v -> boosts { it.copy(studySoupSavingSec = v) } }
                Text(stringResource(R.string.setting_potions_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Text(stringResource(R.string.setting_helpers_title), style = MaterialTheme.typography.labelLarge, color = ClashEmerald)
                AutoHoursStepper(
                    label = stringResource(R.string.setting_apprentice_saving),
                    assetName = "apprentice",
                    fallbackRes = R.drawable.ic_cat_troop,
                    override = b.apprenticeSavingSecOverride,
                    auto = export?.helper(GameIds.HELPER_BUILDERS_APPRENTICE)?.level?.times(H),
                    range = 1..24,
                ) { v -> boosts { it.copy(apprenticeSavingSecOverride = v) } }
                AutoHoursStepper(
                    label = stringResource(R.string.setting_lab_assistant_saving),
                    assetName = "lab_assistant",
                    fallbackRes = R.drawable.ic_cat_troop,
                    override = b.labAssistantSavingSecOverride,
                    auto = export?.helper(GameIds.HELPER_LAB_ASSISTANT)?.level?.times(H),
                    range = 1..24,
                ) { v -> boosts { it.copy(labAssistantSavingSecOverride = v) } }
                Stepper(
                    label = stringResource(R.string.setting_helper_period),
                    assetName = "clock",
                    fallbackRes = R.drawable.ic_clock,
                    value = stringResource(R.string.value_hours_short, (b.helperPeriodSec / H).toInt()),
                    hint = stringResource(R.string.setting_helper_period_hint),
                    onMinus = (b.helperPeriodSec - H).takeIf { it >= 2 * H }?.let { v -> { boosts { it.copy(helperPeriodSec = v) } } },
                    onPlus = (b.helperPeriodSec + H).takeIf { it <= 48 * H }?.let { v -> { boosts { it.copy(helperPeriodSec = v) } } },
                )
                val derived = export?.derivedTotalBuilders
                val total = settings.totalBuildersOverride
                Stepper(
                    label = stringResource(R.string.setting_total_builders),
                    assetName = GameIds.BUILDERS_HUT.toString(),
                    fallbackRes = R.drawable.ic_cat_building,
                    value = total?.toString() ?: stringResource(R.string.value_auto_builders, derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS),
                    hint = if (total == null) stringResource(R.string.setting_total_builders_hint) else null,
                    onMinus = ((total ?: derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS) - 1).takeIf { it >= 1 }
                        ?.let { v -> { onChange { it.copy(totalBuildersOverride = v) } } },
                    onPlus = ((total ?: derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS) + 1).takeIf { it <= 10 }
                        ?.let { v -> { onChange { it.copy(totalBuildersOverride = v) } } },
                    onAuto = if (total != null) ({ onChange { it.copy(totalBuildersOverride = null) } }) else null,
                )

                if (onSetTimeOffset != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.setting_clock_calibration), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        MicroPill(
                            text = TimeCalibration.formatOffset(timeOffsetSec, zh),
                            bgColor = MaterialTheme.colorScheme.primaryContainer,
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        for ((delta, lbl) in listOf(
                            -300L to "-5m",
                            -60L to "-1m",
                            0L to stringResource(R.string.setting_reset_offset),
                            60L to "+1m",
                            300L to "+5m",
                        )) {
                            OutlinedButton(
                                onClick = {
                                    val next = if (delta == 0L) 0L else TimeCalibration.adjust(timeOffsetSec, delta)
                                    onSetTimeOffset(next)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                OutlinedButton(
                    onClick = {
                        onChange { AppSettings(liveCountdown = true, playerName = it.playerName, language = it.language, autoSyncEnabled = it.autoSyncEnabled) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.btn_reset_settings), color = ClashCrimson) }
            }
        }
    }
}

@Composable
private fun HoursStepper(
    label: String,
    assetName: String,
    fallbackRes: Int,
    seconds: Long,
    range: IntRange,
    onSet: (Long) -> Unit,
) {
    val h = (seconds / H).toInt()
    Stepper(
        label = label,
        assetName = assetName,
        fallbackRes = fallbackRes,
        value = stringResource(R.string.value_hours_multiplier, h, h + 1),
        onMinus = (h - 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
        onPlus = (h + 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
    )
}

@Composable
private fun AutoHoursStepper(
    label: String,
    assetName: String,
    fallbackRes: Int,
    override: Long?,
    auto: Long?,
    range: IntRange,
    onSet: (Long?) -> Unit,
) {
    val current = ((override ?: auto ?: 0L) / H).toInt()
    val autoLabel = auto?.let { stringResource(R.string.value_hours_short, (it / H).toInt()) }
        ?: stringResource(R.string.value_level_fallback)
    Stepper(
        label = label,
        assetName = assetName,
        fallbackRes = fallbackRes,
        value = if (override == null) stringResource(R.string.value_auto_hours, autoLabel)
        else stringResource(R.string.value_hours_short, current),
        hint = if (override == null) stringResource(R.string.hint_helper_level_auto) else null,
        onMinus = (current - 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
        onPlus = (current + 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
        onAuto = if (override != null) ({ onSet(null) }) else null,
    )
}

@Composable
private fun Stepper(
    label: String,
    assetName: String,
    fallbackRes: Int,
    value: String,
    onMinus: (() -> Unit)?,
    onPlus: (() -> Unit)?,
    hint: String? = null,
    onAuto: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 24.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (onAuto != null) TextButton(onClick = onAuto) { Text(stringResource(R.string.btn_auto)) }
        TextButton(onClick = { onMinus?.invoke() }, enabled = onMinus != null) { Text("−", fontWeight = FontWeight.Bold) }
        Text(value, textAlign = TextAlign.Center, modifier = Modifier.width(82.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        TextButton(onClick = { onPlus?.invoke() }, enabled = onPlus != null) { Text("+", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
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
