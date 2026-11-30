package com.kuswa.clashtimer

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AllHelperStatus
import com.kuswa.clashtimer.core.AllHelpers
import com.kuswa.clashtimer.core.AppSettings
<<<<<<< HEAD
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Countdown
=======
import com.kuswa.clashtimer.core.ClockTower
import com.kuswa.clashtimer.core.VillageScope
>>>>>>> feat/builder-base
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.LayoutMode
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.SyncLog
import com.kuswa.clashtimer.core.SyncLogEntry
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.WidgetLayout
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.AboutSection
import com.kuswa.clashtimer.ui.CrashSection
import com.kuswa.clashtimer.ui.PlayerNameDialog
import com.kuswa.clashtimer.ui.SettingsSection
import com.kuswa.clashtimer.ui.SwitchRow
import com.kuswa.clashtimer.ui.UnknownItemsSection
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import com.kuswa.clashtimer.widget.WidgetAlarm
import com.kuswa.clashtimer.widget.WidgetConfigActivity
import com.kuswa.clashtimer.widget.WidgetIcons
import com.kuswa.clashtimer.widget.WidgetRenderer
import com.kuswa.clashtimer.widget.WidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClashTimerTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    SyncScreen(
                        modifier = Modifier.padding(padding),
                        onLanguageChanged = { recreate() },
                    )
                }
            }
        }
    }
}

private fun fmt(epochSec: Long, isChinese: Boolean): String {
    val formatter = if (isChinese) {
        DateTimeFormatter.ofPattern("M月d日 EEE HH:mm:ss", Locale.SIMPLIFIED_CHINESE)
    } else {
        DateTimeFormatter.ofPattern("EEE d MMM HH:mm:ss", Locale.ENGLISH)
    }
    return formatter.format(Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()))
}

@Composable
private fun SyncScreen(modifier: Modifier = Modifier, onLanguageChanged: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { StateRepository(context) }
    val times = remember { Times.get(context) }
    val scope = rememberCoroutineScope()
    val strings = remember(context) { LocaleController.coreStrings(context) }

    val userItems by repo.userItems.collectAsState(UserItems())
    val names = remember(userItems, strings.isChinese) { Names.get(context, strings.isChinese).withUser(userItems.names) }
    val accounts by repo.accounts.collectAsState(Accounts())
    val state = accounts.currentState
    val settings by repo.settings.collectAsState(AppSettings())
    val storedSettings by repo.settings.collectAsState<AppSettings, AppSettings?>(null)
    val log by repo.syncLog.collectAsState(SyncLog())
    val widgetConfigs by repo.widgetConfigs.collectAsState(com.kuswa.clashtimer.core.WidgetConfigs())

    if (storedSettings?.needsPlayerName == true) {
        val answer = { name: String ->
            scope.launch {
                repo.updateSettings { it.copy(playerName = name) }
                SyncRunner.refreshWidgets(context, "app")
            }
            Unit
        }
        PlayerNameDialog(current = null, firstLaunch = true, onDone = answer, onDismiss = { answer("") })
    }
    var busy by remember { mutableStateOf(false) }
    var widgetCount by remember { mutableIntStateOf(-1) }
    var widgetSizes by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }

    LaunchedEffect(strings) {
        while (true) {
            now = System.currentTimeMillis() / 1000
            widgetCount = runCatching { WidgetUpdater.widgetIds(context).size }.getOrDefault(-1)
            widgetSizes = runCatching {
                val model = WidgetModelBuilder.build(repo.currentState(), repo.currentSettings(), names, times, now, strings = strings)
                widgetSizeReport(context, model, strings.isChinese)
            }.getOrDefault("")
            delay(1_000)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.main_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.main_instructions))

        Button(
            onClick = {
                busy = true
                val text = SyncRunner.readClipboard(context)
                scope.launch {
                    SyncRunner.sync(context, text, "app")
                    now = System.currentTimeMillis() / 1000
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (busy) stringResource(R.string.btn_syncing) else stringResource(R.string.btn_sync_clipboard)) }

        val last = log.lastResult
        Text(stringResource(R.string.label_last_sync), fontWeight = FontWeight.Bold)
        SelectionContainer {
            Text(
                if (last == null) stringResource(R.string.no_sync_yet)
                else {
                    val status = if (last.ok == true) stringResource(R.string.sync_ok) else stringResource(R.string.sync_failed)
                    "$status · ${fmt(last.at, strings.isChinese)} · ${stringResource(R.string.sync_from, last.source)}\n${SyncRunner.plainText(last.message)}"
                },
                color = if (last?.ok == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        state.export?.let { export ->
            Text(stringResource(R.string.export_copied_at, fmt(export.timestamp, strings.isChinese), export.tag))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for ((vs, label) in listOf(
                    VillageScope.HOME to (if (strings.isChinese) "家乡" else "Home"),
                    VillageScope.BUILDER_BASE to (if (strings.isChinese) "夜世界" else "Builder Base"),
                    VillageScope.MIXED to (if (strings.isChinese) "双村" else "Both"),
                )) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repo.updateSettings { it.copy(villageScope = vs) }
                                SyncRunner.refreshWidgets(context, "app")
                            }
                        },
                        enabled = settings.villageScope != vs,
                        modifier = Modifier.weight(1f),
                    ) { Text(label) }
                }
            }
            export.builderHallLevel?.let { bh ->
                val ctText = export.clockTowerLevel?.let { lvl ->
                    if (strings.isChinese) " · 时光钟塔 ${lvl}级 (${ClockTower.durationSec(lvl) / 60}分钟 10倍)"
                    else " · Clock Tower Lv.$lvl (${ClockTower.durationSec(lvl) / 60}m 10x)"
                } ?: ""
                val cooldownText = export.clockTowerCooldownRemaining?.let {
                    if (strings.isChinese) " · 冷却 ${it / 60}分钟" else " · Cooldown ${it / 60}m"
                } ?: ""
                Text(
                    if (strings.isChinese) {
                        "建筑大师大本营 BH$bh (${export.bbBuilderJobs.size}/${settings.totalBbBuilders(export)} 忙碌)$ctText$cooldownText"
                    } else {
                        "Builder Base BH$bh (${export.bbBuilderJobs.size}/${settings.totalBbBuilders(export)} busy)$ctText$cooldownText"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val allHelpers = remember(state, settings.boosts, now) { AllHelpers.of(state, settings.boosts, now) }
            if (allHelpers.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    if (strings.isChinese) "帮手 (${allHelpers.size}/4)" else "Helpers (${allHelpers.size}/4)",
                    fontWeight = FontWeight.Bold,
                )
                allHelpers.forEach { h ->
                    val statusText = when (h) {
                        is AllHelperStatus.Working -> {
                            val recur = if (h.isRecurrent) (if (strings.isChinese) " · 连续循环" else " · Recurrent") else ""
                            val workingLabel = if (strings.isChinese) "协助中: " else "Working on "
                            "$workingLabel${names.title(h.job, strings)}$recur"
                        }
                        is AllHelperStatus.Cooldown -> {
                            val cd = com.kuswa.clashtimer.core.HelperStatuses.formatCooldown(h.readyAt - now)
                            if (strings.isChinese) "冷却中 · $cd" else "Cooldown · $cd"
                        }
                        is AllHelperStatus.Ready -> if (strings.isChinese) "已就绪" else "Ready"
                    }
                    Text("${h.kind.fullName} Lv.${h.level}: $statusText", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (accounts.byTag.size > 1) {
            Text(
                if (strings.isChinese) "已保存的村庄（点击切换当前显示）：" else "Saved villages (tap to switch active village):",
                fontWeight = FontWeight.Bold,
            )
            accounts.all.forEach { (tag, s) ->
                val e = s.export
                val display = accounts.displayNameFor(tag, tag)
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            repo.updateAccounts { it.copy(current = tag) to Unit }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                    enabled = tag != accounts.current,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val activePrefix = if (tag == accounts.current) (if (strings.isChinese) "当前: " else "Active: ") else ""
                    val thSuffix = e?.townHallLevel?.let { if (strings.isChinese) " · ${it}本" else " · TH$it" } ?: ""
                    Text("$activePrefix$display ($tag)$thSuffix")
                }
            }
        }

        HorizontalDivider()
        SettingsSection(
            settings = settings,
            export = state.export,
            now = now,
            onChange = { change ->
                scope.launch {
                    val prevLang = settings.language
                    repo.updateSettings(change)
                    val nextLang = repo.currentSettings().language
                    SyncRunner.refreshWidgets(context, "app")
                    if (prevLang != nextLang) onLanguageChanged()
                }
            },
        )

        HorizontalDivider()
        UnknownItemsSection(accounts.all.mapNotNull { it.second.export }, userItems)

        HorizontalDivider()
        Text(stringResource(R.string.diagnostics_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        CrashSection()
        Text(stringResource(R.string.widget_title), fontWeight = FontWeight.Bold)
        Text(
            when (widgetCount) {
                -1 -> stringResource(R.string.widgets_placed_unknown)
                0 -> stringResource(R.string.widgets_placed_none)
                else -> stringResource(R.string.widgets_placed_count, widgetCount)
            },
        )
        if (widgetSizes.isNotEmpty()) Text(widgetSizes, style = MaterialTheme.typography.bodySmall)
        WidgetUpdater.widgetIds(context).forEach { wid ->
            val cfg = widgetConfigs.configFor(wid)
            OutlinedButton(
                onClick = { context.startActivity(WidgetConfigActivity.intent(context, wid)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Configure Widget #$wid (${cfg.accountTag ?: "Auto"} · ${cfg.themeStyle.name} · ${cfg.listMode.name})")
            }
        }
        Text(
            stringResource(
                R.string.diag_icons_times,
                WidgetIcons.get(context).available.size,
                times.size,
                if (WidgetAlarm.canScheduleExact(context)) stringResource(R.string.exact_alarms_allowed) else stringResource(R.string.exact_alarms_denied),
            ),
            style = MaterialTheme.typography.bodySmall,
        )
        if (!WidgetAlarm.canScheduleExact(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:${context.packageName}")),
                    )
                }
            }) { Text(stringResource(R.string.btn_allow_exact_alarms)) }
        }
        SwitchRow(stringResource(R.string.switch_live_countdown), settings.liveCountdown) { on ->
            scope.launch {
                repo.updateSettings { it.copy(liveCountdown = on) }
                SyncRunner.refreshWidgets(context, "app")
            }
        }
        OutlinedButton(
            onClick = { scope.launch { widgetCount = SyncRunner.refreshWidgets(context, "app") } },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.btn_refresh_widget)) }

        Text(stringResource(R.string.widget_preview_title), fontWeight = FontWeight.Bold)
        SelectionContainer {
            Text(
                widgetPreview(WidgetModelBuilder.build(state, settings, names, times, now, strings = strings), settings.countdownStyle, strings),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        HorizontalDivider()
        Text(stringResource(R.string.recent_activity_title), fontWeight = FontWeight.Bold)
        if (log.entries.isEmpty()) Text(stringResource(R.string.nothing_yet))
        SelectionContainer {
            Text(SyncRunner.plainText(log.entries.joinToString("\n") { it.line(strings.isChinese) }), style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider()
        AboutSection()
        Spacer(Modifier.height(24.dp))
    }
}

private fun SyncLogEntry.line(isChinese: Boolean): String {
    val mark = when (ok) { true -> "OK"; false -> "FAIL"; null -> "·" }
    return "${fmt(at, isChinese)}  [$source] $mark  $message"
}

private fun widgetSizeReport(context: Context, model: WidgetModel, isChinese: Boolean): String {
    val manager = AppWidgetManager.getInstance(context)
    val rows = model.allRows.size
    return WidgetUpdater.widgetIds(context).joinToString("\n") { id ->
        val o = manager.getAppWidgetOptions(id)
        val w = WidgetRenderer.reportedWidthDp(o)
        val h = WidgetRenderer.reportedHeightDp(o)
        val size = if (w != null && h != null) "${w}×${h} dp" else if (isChinese) "未上报尺寸" else "size not reported"
        val rowSize = when (WidgetRenderer.layoutMode(o, rows)) {
            LayoutMode.NORMAL -> if (isChinese) "常规 30dp 行" else "30 dp rows"
            LayoutMode.COMPACT -> if (isChinese) "紧凑 25dp 行" else "compact 25 dp rows"
            LayoutMode.SUMMARY -> if (isChinese) "单行摘要布局" else "one line per section"
        }
        if (isChinese) "小部件 #$id: $size · $rowSize（30dp 约需 ${WidgetLayout.normalHeightDp(rows)} dp，25dp 约需 ${WidgetLayout.compactHeightDp(rows)} dp）"
        else "Widget #$id: $size · $rowSize (30 dp rows need about ${WidgetLayout.normalHeightDp(rows)} dp, 25 dp rows ${WidgetLayout.compactHeightDp(rows)} dp)"
    }
}

private fun widgetPreview(m: WidgetModel, style: CountdownStyle, strings: CoreStrings): String = SyncRunner.plainText(buildString {
    appendLine("${m.title}   [${if (strings.isChinese) "同步" else "Sync"}]")
    if (!m.hasData) {
        append(if (m.syncFailed) strings.syncFailed else strings.noData)
        return@buildString
    }
    fun line(r: WidgetRow) {
        val time = if (r.kind == RowKind.RUNNING && style == CountdownStyle.TIME_LEFT) Countdown.text(r.remaining)
        else r.statusText(style)
        val button = when (r.button) {
            RowButton.NONE -> ""
            RowButton.LINK -> " [+]"
            RowButton.APPRENTICE -> if (strings.isChinese) " [学徒]" else " [Apprentice]"
            RowButton.LAB_ASSISTANT -> if (strings.isChinese) " [实验助手]" else " [Assistant]"
        }
        val goblin = if (r.goblin) "${strings.goblinTag} " else ""
        val label = if (r.kind == RowKind.RUNNING) r.label else r.name
        val id = r.unknownId?.let { " (${strings.unknownItemWithId(it)})" } ?: ""
        appendLine("  $goblin$label$id | $time | ${(r.progress * 100).toInt()}%$button")
    }
    appendLine("${m.buildersLabel}${if (m.goblinWorking) strings.goblinPlus else ""}   [${m.bite.text}] [${m.builderPotion.text}]")
    m.builderRows.forEach(::line)
    appendLine("${strings.labSection}   [${m.studySoup.text}] [${m.researchPotion.text}]")
    m.labRows.forEach(::line)
    appendLine("${strings.petsSection}   [${m.petPotion.text}]")
    line(m.petRow)
    append(m.footerLeft.joinToString("\n") { it.text + if (it.check) (if (strings.isChinese) " [就绪]" else " [ready]") else "" })
        .append("   ").append(m.footerRight)
})
