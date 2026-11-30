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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AllHelperStatus
import com.kuswa.clashtimer.core.AllHelpers
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.BoostPill
import com.kuswa.clashtimer.core.BoostType
import com.kuswa.clashtimer.core.BoostWaste
import com.kuswa.clashtimer.core.ClockTower
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.HelperStatuses
import com.kuswa.clashtimer.core.LayoutMode
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.RowButton
import com.kuswa.clashtimer.core.RowKind
import com.kuswa.clashtimer.core.SyncLog
import com.kuswa.clashtimer.core.SyncLogEntry
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageHelperKind
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfigs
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

private enum class MainTab { DASHBOARD, WIDGETS, SETTINGS, MORE }

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClashTimerTheme {
                MainShell(onLanguageChanged = { recreate() })
            }
        }
    }
}

private val TIME_EN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM HH:mm:ss", Locale.ENGLISH)
private val TIME_ZH: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss", Locale.SIMPLIFIED_CHINESE)

private fun fmt(epochSec: Long, zh: Boolean): String {
    val formatter = if (zh) TIME_ZH else TIME_EN
    return formatter.format(Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(onLanguageChanged: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { StateRepository(context) }
    val times = remember { Times.get(context) }
    val scope = rememberCoroutineScope()

    val userItems by repo.userItems.collectAsState(UserItems())
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese
    val names = remember(userItems, zh) { Names.get(context, zh).withUser(userItems.names) }
    val accounts by repo.accounts.collectAsState(Accounts())
    val state = accounts.currentState
    val settings by repo.settings.collectAsState(AppSettings())
    val storedSettings by repo.settings.collectAsState<AppSettings, AppSettings?>(null)
    val log by repo.syncLog.collectAsState(SyncLog())
    val widgetConfigs by repo.widgetConfigs.collectAsState(WidgetConfigs())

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

    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    var widgetIdsList by remember { mutableStateOf(emptyList<Int>()) }
    var widgetSizes by remember { mutableStateOf("") }

    val effectiveName = remember(accounts, settings, strings) {
        accounts.displayNameFor(accounts.current, settings.displayName(strings))
    }
    val effectiveSettings = remember(settings, effectiveName) {
        settings.copy(playerName = effectiveName)
    }
    val model = remember(state, effectiveSettings, names, times, now, strings) {
        WidgetModelBuilder.build(state, effectiveSettings, names, times, now, strings = strings)
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis() / 1000
            val ids = runCatching { WidgetUpdater.widgetIds(context).toList() }.getOrDefault(emptyList())
            widgetIdsList = ids
            widgetSizes = runCatching {
                val curModel = WidgetModelBuilder.build(repo.currentState(), repo.currentSettings(), names, times, now, strings = strings)
                widgetSizeReport(context, curModel, strings)
            }.getOrDefault("")
            delay(1_000)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    val subtitle = state.export?.let { e ->
                        val badge = when {
                            e.townHallLevel != null -> if (zh) "${e.townHallLevel}本" else "TH${e.townHallLevel}"
                            else -> e.tag
                        }
                        "$effectiveName · $badge"
                    } ?: stringResource(R.string.app_name)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (state.export != null) {
                            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                val tabs = listOf(
                    Triple(MainTab.DASHBOARD, if (zh) "概览" else "Dashboard", R.drawable.ic_nav_dashboard),
                    Triple(MainTab.WIDGETS, if (zh) "小部件" else "Widgets", R.drawable.ic_nav_widgets),
                    Triple(MainTab.SETTINGS, if (zh) "设置" else "Settings", R.drawable.ic_nav_settings),
                    Triple(MainTab.MORE, if (zh) "更多" else "More", R.drawable.ic_nav_more),
                )
                for ((tab, label, iconRes) in tabs) {
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(painterResource(iconRes), contentDescription = label, modifier = Modifier.size(22.dp)) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (currentTab) {
                MainTab.DASHBOARD -> DashboardTab(
                    accounts = accounts,
                    state = state,
                    settings = effectiveSettings,
                    model = model,
                    names = names,
                    strings = strings,
                    log = log,
                    now = now,
                    onSync = {
                        val text = SyncRunner.readClipboard(context)
                        scope.launch {
                            SyncRunner.sync(context, text, "app")
                            now = System.currentTimeMillis() / 1000
                        }
                    },
                    onSwitchAccount = { tag ->
                        scope.launch {
                            repo.updateAccounts { it.copy(current = tag) to Unit }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                    onRenameAccount = { tag, newName ->
                        scope.launch {
                            repo.updateAccounts { it.withDisplayName(tag, newName) to Unit }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                    onScopeChange = { vs ->
                        scope.launch {
                            repo.updateSettings { it.copy(villageScope = vs) }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                    onBoostTap = { action, type ->
                        scope.launch {
                            val tapNow = System.currentTimeMillis() / 1000
                            repo.updateState { before ->
                                val after = WidgetActions.apply(before, action, type.name, tapNow, effectiveSettings.boosts)
                                after to WidgetActions.describe(before, after, action, type.name, names, strings)
                            }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                )

                MainTab.WIDGETS -> WidgetsTab(
                    widgetIdsList = widgetIdsList,
                    widgetConfigs = widgetConfigs,
                    widgetSizes = widgetSizes,
                    model = model,
                    settings = effectiveSettings,
                    strings = strings,
                    onConfigure = { wid -> context.startActivity(WidgetConfigActivity.intent(context, wid)) },
                    onToggleLiveCountdown = { on ->
                        scope.launch {
                            repo.updateSettings { it.copy(liveCountdown = on) }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                    },
                    onRefreshAll = {
                        scope.launch {
                            val count = SyncRunner.refreshWidgets(context, "app")
                            if (count >= 0) {
                                widgetIdsList = runCatching { WidgetUpdater.widgetIds(context).toList() }.getOrDefault(emptyList())
                            }
                        }
                    },
                )

                MainTab.SETTINGS -> {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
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
                                timeOffsetSec = state.timeOffsetSec,
                                onSetTimeOffset = { nextOffset ->
                                    scope.launch {
                                        repo.updateState { before -> before.copy(timeOffsetSec = nextOffset) to Unit }
                                        SyncRunner.refreshWidgets(context, "app")
                                    }
                                },
                            )
                        }
                    }
                }

                MainTab.MORE -> MoreTab(
                    accounts = accounts,
                    userItems = userItems,
                    timesSize = times.size,
                    iconsSize = WidgetIcons.get(context).available.size,
                    log = log,
                    zh = zh,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardTab(
    accounts: Accounts,
    state: AppState,
    settings: AppSettings,
    model: WidgetModel,
    names: NameMap,
    strings: CoreStrings,
    log: SyncLog,
    now: Long,
    onSync: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRenameAccount: (String, String) -> Unit,
    onScopeChange: (VillageScope) -> Unit,
    onBoostTap: (String, BoostType) -> Unit,
) {
    val zh = strings.isChinese
    var busy by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }

    renameTarget?.let { tag ->
        PlayerNameDialog(
            current = accounts.displayNames[tag],
            firstLaunch = false,
            onDone = { newName ->
                onRenameAccount(tag, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    // Primary Sync Card
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.main_instructions), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = { busy = true; onSync(); busy = false },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (busy) stringResource(R.string.btn_syncing) else stringResource(R.string.btn_sync_clipboard))
            }
            val last = log.lastResult
            if (last != null) {
                val statusLabel = if (last.ok == true) stringResource(R.string.sync_ok) else stringResource(R.string.sync_failed)
                Text(
                    "$statusLabel · ${fmt(last.at, zh)} (${last.source})\n${SyncRunner.plainText(last.message)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (last.ok == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(stringResource(R.string.no_sync_yet), style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    // Account switcher & per-account rename
    if (accounts.byTag.isNotEmpty()) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (zh) "村庄账号 (${accounts.byTag.size})" else "Villages (${accounts.byTag.size})",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    accounts.current?.let { tag ->
                        TextButton(onClick = { renameTarget = tag }) {
                            Text(if (zh) "重命名" else "Rename")
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.all.forEach { (tag, s) ->
                        val label = accounts.displayNameFor(tag, tag) +
                            (s.export?.townHallLevel?.let { if (zh) " (${it}本)" else " (TH$it)" } ?: "")
                        FilterChip(
                            selected = tag == accounts.current,
                            onClick = { onSwitchAccount(tag) },
                            label = { Text(label) },
                        )
                    }
                }
                state.export?.let { export ->
                    val offsetSuffix = if (state.timeOffsetSec != 0L) {
                        " · ${TimeCalibration.formatOffset(state.timeOffsetSec, zh)}"
                    } else ""
                    Text(
                        stringResource(R.string.export_copied_at, fmt(export.timestamp, zh), export.tag) + offsetSuffix,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (!model.hasData) return

    // Village Scope & Quick Boost Pills
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for ((vs, label) in listOf(
                    VillageScope.HOME to (if (zh) "家乡" else "Home"),
                    VillageScope.BUILDER_BASE to (if (zh) "夜世界" else "Builder Base"),
                    VillageScope.MIXED to (if (zh) "双村" else "Both"),
                )) {
                    OutlinedButton(
                        onClick = { onScopeChange(vs) },
                        enabled = settings.villageScope != vs,
                        modifier = Modifier.weight(1f),
                    ) { Text(label, maxLines = 1) }
                }
            }
            Text(if (zh) "快捷加速（点击 +1h，再次管理撤销）" else "Quick boosts (tap to add / undo)", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val pillsToShow = buildList {
                    if (settings.villageScope != VillageScope.BUILDER_BASE) {
                        add(model.bite to (if (zh) "工人大餐" else "Bite"))
                        add(model.builderPotion to (if (zh) "工人药水" else "Builder"))
                        add(model.researchPotion to (if (zh) "研究药水" else "Research"))
                        add(model.studySoup to (if (zh) "研究浓汤" else "Soup"))
                        add(model.petPotion to (if (zh) "战宠药水" else "Pet"))
                    }
                    if (settings.villageScope != VillageScope.HOME) {
                        add(model.clockTower to (if (zh) "时光钟塔" else "Clock Tower"))
                    }
                }
                pillsToShow.forEach { (pill, label) ->
                    QuickBoostChip(pill, label, onBoostTap)
                }
            }
        }
    }

    // Active Upgrades Section(s)
    if (settings.villageScope != VillageScope.BUILDER_BASE) {
        SectionRowsCard(
            title = "${model.buildersLabel}${if (model.goblinWorking) strings.goblinPlus else ""}",
            rows = model.builderRows.ifEmpty { listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, com.kuswa.clashtimer.core.GameIds.BUILDERS_HUT, strings)) },
            zh = zh,
        )
        SectionRowsCard(title = strings.labSection, rows = model.labRows, zh = zh)
        SectionRowsCard(title = strings.petsSection, rows = listOf(model.petRow), zh = zh)
    }
    if (settings.villageScope != VillageScope.HOME) {
        val bhNote = state.export?.clockTowerCooldownRemaining?.let {
            if (zh) " · 钟塔冷却 ${it / 60}分" else " · CT cooldown ${it / 60}m"
        } ?: ""
        SectionRowsCard(
            title = model.bbBuildersLabel + bhNote,
            rows = model.bbBuilderRows.ifEmpty { listOf(WidgetModelBuilder.idleRow(if (zh) "建筑大师" else "Master Builder", com.kuswa.clashtimer.core.GameIds.BUILDER_HALL, strings)) },
            zh = zh,
        )
        SectionRowsCard(title = if (zh) "星空实验室" else "STAR LAB", rows = listOf(model.bbLabRow), zh = zh)
    }

    // All 4 Village Helpers Card
    if (model.allHelperStatuses.isNotEmpty()) {
        val calNow = TimeCalibration.effectiveNow(now, state.timeOffsetSec)
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (zh) "村庄帮手总览 (${model.allHelperStatuses.size}/4)" else "Village Helpers (${model.allHelperStatuses.size}/4)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                model.allHelperStatuses.forEach { h ->
                    val name = helperLocalizedName(h.kind, zh)
                    val statusText = when (h) {
                        is AllHelperStatus.Working -> {
                            val recur = if (h.isRecurrent) (if (zh) " · 连续循环" else " · Recurrent") else ""
                            (if (zh) "协助中: " else "Working on ") + names.title(h.job, strings) + recur
                        }
                        is AllHelperStatus.Cooldown -> {
                            val cd = HelperStatuses.formatCooldown(h.readyAt - calNow)
                            if (zh) "冷却中 · 剩 $cd" else "Cooldown · $cd"
                        }
                        is AllHelperStatus.Ready -> if (zh) "已就绪" else "Ready"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("$name Lv.${h.level}", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (h is AllHelperStatus.Ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickBoostChip(pill: BoostPill, label: String, onBoostTap: (String, BoostType) -> Unit) {
    val suffix = if (pill.secondsLeft != null) " (${pill.text})" else ""
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = pill.active,
            onClick = { onBoostTap(WidgetActions.ADD_BOOST, pill.type) },
            label = { Text("$label$suffix", style = MaterialTheme.typography.labelSmall) },
        )
        if (pill.canUndo) {
            TextButton(onClick = { onBoostTap(WidgetActions.UNDO_BOOST, pill.type) }) {
                Text("-", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionRowsCard(title: String, rows: List<WidgetRow>, zh: Boolean) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            rows.forEach { row ->
                val waste = row.wasteWarning
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        val prefix = if (row.goblin) (if (zh) "[哥] " else "[Goblin] ") else ""
                        val recur = if (row.helperRecurrent) (if (zh) " [循环]" else " [Recur]") else ""
                        val rowTitle = if (row.kind == RowKind.RUNNING) "$prefix${row.label}$recur" else row.name
                        Text(rowTitle, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val timeText = when (row.kind) {
                            RowKind.RUNNING -> Countdown.text(row.remaining)
                            RowKind.COMPLETED -> row.staticStatus
                            RowKind.IDLE -> row.staticStatus
                        }
                        if (waste != null) {
                            Text(
                                "${waste.badgeText} ",
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(timeText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (row.kind == RowKind.RUNNING) {
                        LinearProgressIndicator(
                            progress = { row.progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (waste != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                        )
                        if (waste != null) {
                            val wallStr = BoostWaste.formatDurationShort(waste.wastedWallSec)
                            val savedStr = BoostWaste.formatDurationShort(waste.wastedSavedSec)
                            Text(
                                if (zh) "防药水浪费提示：完成后仍有 $wallStr 加速空转（约 $savedStr 加速时长）"
                                else "Boost waste alert: $wallStr boost idle after finish (~$savedStr saved)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsTab(
    widgetIdsList: List<Int>,
    widgetConfigs: WidgetConfigs,
    widgetSizes: String,
    model: WidgetModel,
    settings: AppSettings,
    strings: CoreStrings,
    onConfigure: (Int) -> Unit,
    onToggleLiveCountdown: (Boolean) -> Unit,
    onRefreshAll: () -> Unit,
) {
    val zh = strings.isChinese
    val context = androidx.compose.ui.platform.LocalContext.current

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.widget_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(
                when (widgetIdsList.size) {
                    0 -> stringResource(R.string.widgets_placed_none)
                    else -> stringResource(R.string.widgets_placed_count, widgetIdsList.size)
                },
            )
            widgetIdsList.forEach { wid ->
                val cfg = widgetConfigs.configFor(wid)
                OutlinedButton(
                    onClick = { onConfigure(wid) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val acct = cfg.accountTag ?: (if (zh) "自动跟随" else "Auto")
                    val scopeLbl = cfg.villageScope?.name ?: (if (zh) "默认" else "Global")
                    Text(if (zh) "配置小部件 #$wid ($acct · $scopeLbl · ${cfg.themeStyle.name})" else "Configure #$wid ($acct · $scopeLbl · ${cfg.themeStyle.name})")
                }
            }
            if (widgetSizes.isNotEmpty()) Text(widgetSizes, style = MaterialTheme.typography.bodySmall)
            SwitchRow(stringResource(R.string.switch_live_countdown), settings.liveCountdown, onToggleLiveCountdown)
            OutlinedButton(onClick = onRefreshAll, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.btn_refresh_widget))
            }
            if (!WidgetAlarm.canScheduleExact(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:${context.packageName}")),
                        )
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.btn_allow_exact_alarms))
                }
            }
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.widget_preview_title), fontWeight = FontWeight.Bold)
            SelectionContainer {
                Text(
                    widgetPreview(model, settings.countdownStyle),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun MoreTab(
    accounts: Accounts,
    userItems: UserItems,
    timesSize: Int,
    iconsSize: Int,
    log: SyncLog,
    zh: Boolean,
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (zh) "快捷同步入口指南" else "Quick Sync Channels",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                if (zh) "• 通知栏快捷磁贴：下拉通知栏添加「部落速同步」，无需离开游戏。\n• 系统分享导入：在游戏或剪贴板分享文本到「同步到部落倒计时」，绕过剪贴板权限弹窗。\n• 桌面小部件多开：支持多账号独立绑定、夜世界视图与可滚动列表。"
                else "• Quick Settings Tile: add \"Clash Sync+\" to your shade.\n• Android System Share: share JSON text to \"Sync to Clash Timers+\" directly.\n• Multi-Widget Binding: pin multiple home-screen widgets bound to different villages & themes.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            UnknownItemsSection(accounts.all.mapNotNull { it.second.export }, userItems)
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.diagnostics_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            CrashSection()
            val alarmsText = if (WidgetAlarm.canScheduleExact(context)) stringResource(R.string.exact_alarms_allowed)
                else stringResource(R.string.exact_alarms_denied)
            Text(stringResource(R.string.diag_icons_times, iconsSize, timesSize, alarmsText), style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text(stringResource(R.string.recent_activity_title), fontWeight = FontWeight.Bold)
            if (log.entries.isEmpty()) Text(stringResource(R.string.nothing_yet), style = MaterialTheme.typography.bodySmall)
            SelectionContainer {
                Text(
                    SyncRunner.plainText(log.entries.joinToString("\n") { it.line(zh) }),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            AboutSection()
        }
    }
}

private fun helperLocalizedName(kind: VillageHelperKind, zh: Boolean): String = if (zh) {
    when (kind) {
        VillageHelperKind.APPRENTICE -> "建筑工人学徒"
        VillageHelperKind.LAB_ASSISTANT -> "实验室助手"
        VillageHelperKind.PROSPECTOR -> "探矿者"
        VillageHelperKind.ALCHEMIST -> "炼金术士"
    }
} else {
    kind.fullName
}

private fun SyncLogEntry.line(zh: Boolean): String {
    val mark = when (ok) { true -> "OK"; false -> "FAIL"; null -> "·" }
    return "${fmt(at, zh)}  [$source] $mark  $message"
}

/** Each placed widget's size as the launcher reports it, and which row size it gets. */
private fun widgetSizeReport(context: Context, model: WidgetModel, strings: CoreStrings): String {
    val manager = AppWidgetManager.getInstance(context)
    val rows = model.allRows.size
    return WidgetUpdater.widgetIds(context).joinToString("\n") { id ->
        val o = manager.getAppWidgetOptions(id)
        val w = WidgetRenderer.reportedWidthDp(o)
        val h = WidgetRenderer.reportedHeightDp(o)
        val size = if (w != null && h != null) "${w}×${h} dp" else if (strings.isChinese) "未上报尺寸" else "size not reported"
        val rowSize = when (WidgetRenderer.layoutMode(o, rows)) {
            LayoutMode.NORMAL -> "30 dp rows"
            LayoutMode.COMPACT -> "compact 25 dp rows"
            LayoutMode.SUMMARY -> "one line per section"
        }
        "#$id: $size · $rowSize (${WidgetLayout.normalHeightDp(rows)}/${WidgetLayout.compactHeightDp(rows)} dp)"
    }
}

/** The widget model as text, so a rendering problem can be told apart from a data problem. */
private fun widgetPreview(m: WidgetModel, style: CountdownStyle): String = SyncRunner.plainText(buildString {
    val strings = m.strings
    appendLine("${m.title}   [Sync]")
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
            RowButton.APPRENTICE -> " [Apprentice]"
            RowButton.LAB_ASSISTANT -> " [Assistant]"
        }
        val goblin = if (r.goblin) "${strings.goblinTag} " else ""
        val label = if (r.kind == RowKind.RUNNING) r.label else r.name
        val id = r.unknownId?.let { " ($it)" } ?: ""
        val waste = r.wasteWarning?.let { " [${it.badgeText}]" } ?: ""
        appendLine("  $goblin$label$id$waste | $time | ${(r.progress * 100).toInt()}%$button")
    }
    appendLine("${m.buildersLabel}${if (m.goblinWorking) strings.goblinPlus else ""}   [${m.bite.text}] [${m.builderPotion.text}]")
    m.builderRows.forEach(::line)
    appendLine("${strings.labSection}   [${m.studySoup.text}] [${m.researchPotion.text}]")
    m.labRows.forEach(::line)
    appendLine("${strings.petsSection}   [${m.petPotion.text}]")
    line(m.petRow)
    if (m.villageScope != VillageScope.HOME) {
        appendLine("${m.bbBuildersLabel}   [${m.clockTower.text}]")
        m.bbBuilderRows.forEach(::line)
        appendLine("STAR LAB")
        line(m.bbLabRow)
    }
    append(m.footerLeft.joinToString("\n") { it.text + if (it.check) " [ready]" else "" }).append("   ").append(m.footerRight)
})
