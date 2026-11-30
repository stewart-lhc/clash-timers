package com.kuswa.clashtimer.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.platform.LocalContext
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
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.notify.Notifier

private const val H = 3600L

@Composable
fun SettingsSection(
    settings: AppSettings,
    export: VillageExport?,
    now: Long,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val b = settings.boosts
    fun boosts(f: (BoostSettings) -> BoostSettings) = onChange { it.copy(boosts = f(it.boosts)) }

    var permissionTick by remember { mutableIntStateOf(0) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionTick++ }
    val notificationsAllowed = remember(now, permissionTick) { Notifier.allowed(context) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

        var editName by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.setting_player_name))
                Text(settings.displayName(strings), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { editName = true }) { Text(stringResource(R.string.btn_change)) }
        }
        if (editName) {
            PlayerNameDialog(
                current = settings.playerName,
                firstLaunch = false,
                onDone = { name -> onChange { it.copy(playerName = name) }; editName = false },
                onDismiss = { editName = false },
            )
        }

        Text(stringResource(R.string.setting_language), style = MaterialTheme.typography.labelLarge)
        for ((lang, labelRes) in listOf(
            AppLanguage.SYSTEM to R.string.lang_system,
            AppLanguage.ZH_CN to R.string.lang_zh_cn,
            AppLanguage.EN to R.string.lang_en,
        )) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().selectable(
                    selected = settings.language == lang,
                    onClick = { onChange { it.copy(language = lang) } },
                    role = Role.RadioButton,
                ),
            ) {
                RadioButton(selected = settings.language == lang, onClick = null)
                Text(stringResource(labelRes), modifier = Modifier.padding(start = 8.dp))
            }
        }

        Text(stringResource(R.string.setting_widget_times), style = MaterialTheme.typography.labelLarge)
        for ((style, labelRes) in listOf(
            CountdownStyle.TIME_LEFT to R.string.time_style_left,
            CountdownStyle.FINISH_TIME to R.string.time_style_finish,
            CountdownStyle.BOTH to R.string.time_style_both,
        )) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().selectable(
                    selected = settings.countdownStyle == style,
                    onClick = { onChange { it.copy(countdownStyle = style) } },
                    role = Role.RadioButton,
                ),
            ) {
                RadioButton(selected = settings.countdownStyle == style, onClick = null)
                Text(stringResource(labelRes), modifier = Modifier.padding(start = 8.dp))
            }
        }

        Text(stringResource(R.string.setting_potions_title), style = MaterialTheme.typography.labelLarge)
        HoursStepper(stringResource(R.string.setting_builder_potion), b.builderPotionSavingSec, 1..47) { v -> boosts { it.copy(builderPotionSavingSec = v) } }
        HoursStepper(stringResource(R.string.setting_builder_bite), b.builderBiteSavingSec, 1..23) { v -> boosts { it.copy(builderBiteSavingSec = v) } }
        HoursStepper(stringResource(R.string.setting_research_potion), b.researchPotionSavingSec, 1..47) { v -> boosts { it.copy(researchPotionSavingSec = v) } }
        HoursStepper(stringResource(R.string.setting_pet_potion), b.petPotionSavingSec, 1..47) { v -> boosts { it.copy(petPotionSavingSec = v) } }
        HoursStepper(stringResource(R.string.setting_study_soup), b.studySoupSavingSec, 1..23) { v -> boosts { it.copy(studySoupSavingSec = v) } }
        Text(stringResource(R.string.setting_potions_hint), style = MaterialTheme.typography.bodySmall)

        Text(stringResource(R.string.setting_helpers_title), style = MaterialTheme.typography.labelLarge)
        AutoHoursStepper(
            stringResource(R.string.setting_apprentice_saving),
            b.apprenticeSavingSecOverride,
            auto = export?.helper(GameIds.HELPER_BUILDERS_APPRENTICE)?.level?.times(H),
            range = 1..24,
        ) { v -> boosts { it.copy(apprenticeSavingSecOverride = v) } }
        AutoHoursStepper(
            stringResource(R.string.setting_lab_assistant_saving),
            b.labAssistantSavingSecOverride,
            auto = export?.helper(GameIds.HELPER_LAB_ASSISTANT)?.level?.times(H),
            range = 1..24,
        ) { v -> boosts { it.copy(labAssistantSavingSecOverride = v) } }
        Stepper(
            label = stringResource(R.string.setting_helper_period),
            value = stringResource(R.string.value_hours_short, (b.helperPeriodSec / H).toInt()),
            hint = stringResource(R.string.setting_helper_period_hint),
            onMinus = (b.helperPeriodSec - H).takeIf { it >= 2 * H }?.let { v -> { boosts { it.copy(helperPeriodSec = v) } } },
            onPlus = (b.helperPeriodSec + H).takeIf { it <= 48 * H }?.let { v -> { boosts { it.copy(helperPeriodSec = v) } } },
        )

        Text(stringResource(R.string.setting_builders_title), style = MaterialTheme.typography.labelLarge)
        val derived = export?.derivedTotalBuilders
        val total = settings.totalBuildersOverride
        Stepper(
            label = stringResource(R.string.setting_total_builders),
            value = total?.toString() ?: stringResource(R.string.value_auto_builders, derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS),
            hint = if (total == null) stringResource(R.string.setting_total_builders_hint) else null,
            onMinus = ((total ?: derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS) - 1).takeIf { it >= 1 }
                ?.let { v -> { onChange { it.copy(totalBuildersOverride = v) } } },
            onPlus = ((total ?: derived ?: AppSettings.DEFAULT_TOTAL_BUILDERS) + 1).takeIf { it <= 10 }
                ?.let { v -> { onChange { it.copy(totalBuildersOverride = v) } } },
            onAuto = if (total != null) ({ onChange { it.copy(totalBuildersOverride = null) } }) else null,
        )

        Text(stringResource(R.string.setting_notifications_title), style = MaterialTheme.typography.labelLarge)
        SwitchRow(stringResource(R.string.setting_notifications_switch), settings.notificationsEnabled) { on ->
            onChange { it.copy(notificationsEnabled = on) }
            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.allowed(context)) {
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val np = settings.notifications
        fun notifPrefs(f: (NotificationPrefs) -> NotificationPrefs) = onChange { it.copy(notifications = f(it.notifications)) }
        val leadOptions = listOf(0, 5, 15, 30, 60)
        fun nextLead(cur: Int) = leadOptions[(leadOptions.indexOf(cur).let { if (it < 0) 0 else (it + 1) % leadOptions.size })]
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Advance reminder (default)", modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { notifPrefs { it.copy(advanceReminderMin = nextLead(it.advanceReminderMin)) } }) {
                Text(if (np.advanceReminderMin == 0) "Off" else "${np.advanceReminderMin}m before")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for ((cat, label) in listOf(
                JobCategory.BUILDER to "Builders",
                JobCategory.LAB to "Lab",
                JobCategory.PET to "Pets",
            )) {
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
                    Text("$label: ${cur?.let { "${it}m" } ?: "Auto"}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        SwitchRow("Boost waste alerts (potions & snacks)", np.boostWasteWarningEnabled) { on ->
            notifPrefs { it.copy(boostWasteWarningEnabled = on) }
        }
        if (np.boostWasteWarningEnabled) {
            val wasteLeads = listOf(5, 15, 30)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Boost waste lead time", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    val idx = wasteLeads.indexOf(np.boostWasteLeadMin).let { if (it < 0) 0 else (it + 1) % wasteLeads.size }
                    notifPrefs { it.copy(boostWasteLeadMin = wasteLeads[idx]) }
                }) { Text("${np.boostWasteLeadMin}m before") }
            }
        }
        if (settings.notificationsEnabled && !notificationsAllowed) {
            Text(
                stringResource(R.string.setting_notifications_blocked),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton(onClick = { askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text(stringResource(R.string.btn_allow))
                    }
                }
                OutlinedButton(onClick = { openNotificationSettings(context); permissionTick++ }) {
                    Text(stringResource(R.string.btn_open_settings))
                }
            }
        }
        Text(stringResource(R.string.setting_battery_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { openAppSettings(context) }) { Text(stringResource(R.string.btn_app_settings)) }

        TextButton(onClick = {
            onChange { AppSettings(liveCountdown = it.liveCountdown, playerName = it.playerName, language = it.language) }
        }) { Text(stringResource(R.string.btn_reset_settings)) }
    }
}

@Composable
private fun HoursStepper(label: String, seconds: Long, range: IntRange, onSet: (Long) -> Unit) {
    val h = (seconds / H).toInt()
    Stepper(
        label = label,
        value = stringResource(R.string.value_hours_multiplier, h, h + 1),
        onMinus = (h - 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
        onPlus = (h + 1).takeIf { it in range }?.let { v -> { onSet(v * H) } },
    )
}

@Composable
private fun AutoHoursStepper(label: String, override: Long?, auto: Long?, range: IntRange, onSet: (Long?) -> Unit) {
    val current = ((override ?: auto ?: 0L) / H).toInt()
    val autoLabel = auto?.let { stringResource(R.string.value_hours_short, (it / H).toInt()) }
        ?: stringResource(R.string.value_level_fallback)
    Stepper(
        label = label,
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
    value: String,
    onMinus: (() -> Unit)?,
    onPlus: (() -> Unit)?,
    hint: String? = null,
    onAuto: (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (onAuto != null) TextButton(onClick = onAuto) { Text(stringResource(R.string.btn_auto)) }
        TextButton(onClick = { onMinus?.invoke() }, enabled = onMinus != null) { Text("-", fontWeight = FontWeight.Bold) }
        Text(value, textAlign = TextAlign.Center, modifier = Modifier.width(96.dp))
        TextButton(onClick = { onPlus?.invoke() }, enabled = onPlus != null) { Text("+", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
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
