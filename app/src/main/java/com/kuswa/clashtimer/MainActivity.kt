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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AllHelperStatus
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.BoostPill
import com.kuswa.clashtimer.core.BoostType
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Countdown
import com.kuswa.clashtimer.core.CountdownStyle
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameIds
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
import com.kuswa.clashtimer.core.WidgetListMode
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetRow
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.AboutSection
import com.kuswa.clashtimer.ui.AssetArtworkIcon
import com.kuswa.clashtimer.ui.ClashCard
import com.kuswa.clashtimer.ui.CrashSection
import com.kuswa.clashtimer.ui.GameItemIcon
import com.kuswa.clashtimer.ui.MicroPill
import com.kuswa.clashtimer.ui.PlayerNameDialog
import com.kuswa.clashtimer.ui.SectionHeaderRow
import com.kuswa.clashtimer.ui.SegmentedPillBar
import com.kuswa.clashtimer.ui.SettingsSection
import com.kuswa.clashtimer.ui.SwitchRow
import com.kuswa.clashtimer.ui.UnknownItemsSection
import com.kuswa.clashtimer.ui.UpgradeJobRow
import com.kuswa.clashtimer.ui.VisualWidgetPreviewCard
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashBbBottom
import com.kuswa.clashtimer.ui.theme.ClashBbTop
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashElixir
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashOak
import com.kuswa.clashtimer.ui.theme.ClashOakDeep
import com.kuswa.clashtimer.ui.theme.ClashPetTeal
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import com.kuswa.clashtimer.ui.theme.ClashWoodBottom
import com.kuswa.clashtimer.ui.theme.ClashWoodTop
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
                            effectiveSettings.villageScope == VillageScope.BUILDER_BASE && e.builderHallLevel != null ->
                                if (zh) "夜本${e.builderHallLevel}" else "BH${e.builderHallLevel}"
                            e.townHallLevel != null -> if (zh) "${e.townHallLevel}本" else "TH${e.townHallLevel}"
                            else -> e.tag
                        }
                        "$effectiveName · $badge"
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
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

                MainTab.SETTINGS -> SettingsSection(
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

    // 1. Hero Village Command Banner
    val isBbTheme = settings.villageScope == VillageScope.BUILDER_BASE
    val heroBrush = if (isBbTheme) {
        Brush.verticalGradient(listOf(ClashBbTop, ClashBbBottom))
    } else {
        Brush.verticalGradient(listOf(ClashWoodTop, ClashOak, ClashWoodBottom))
    }
    val heroBorder = if (isBbTheme) Color(0xFF4B6799) else Color(0xFF8E6A44)
    val hallIconId = if (isBbTheme) GameIds.BUILDER_HALL else GameIds.TOWN_HALL
    val export = state.export

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(heroBrush)
            .border(1.5.dp, heroBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                GameItemIcon(
                    iconIds = listOf(hallIconId),
                    fallbackIcon = FallbackIcon.BUILDING,
                    size = 54.dp,
                    slotBg = Color(0x40000000),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = model.playerName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val levelBadge = when {
                            isBbTheme && export?.builderHallLevel != null -> if (zh) "${export.builderHallLevel}级建筑大师" else "BH${export.builderHallLevel}"
                            export?.townHallLevel != null -> if (zh) "${export.townHallLevel}本" else "TH${export.townHallLevel}"
                            else -> null
                        }
                        if (levelBadge != null) {
                            MicroPill(
                                text = levelBadge,
                                bgColor = ClashGoldBright,
                                textColor = ClashOakDeep,
                            )
                        }
                        if (accounts.current != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x33FFFFFF))
                                    .clickable { renameTarget = accounts.current },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = if (zh) "重命名" else "Rename",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = if (export != null) {
                            val offsetSuffix = if (state.timeOffsetSec != 0L) " · ${TimeCalibration.formatOffset(state.timeOffsetSec, zh)}" else ""
                            stringResource(R.string.export_copied_at, fmt(export.timestamp, zh), export.tag) + offsetSuffix
                        } else {
                            if (zh) "尚未导入村庄数据" else "No village synced yet"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE9DCC8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Summary metric strip + Primary Sync button
            if (model.hasData) {
                val readyHelpers = model.allHelperStatuses.count { it is AllHelperStatus.Ready }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroStatChip(
                        title = if (zh) "家乡工人" else "Builders",
                        value = "${model.buildersBusy}/${model.buildersTotal}" + if (model.goblinWorking) "+1" else "",
                        highlight = model.idleBuildersCount > 0,
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatChip(
                        title = if (zh) "夜世界" else "BB",
                        value = "${model.bbBuildersBusy}/${model.bbBuildersTotal}",
                        highlight = false,
                        modifier = Modifier.weight(1f),
                    )
                    HeroStatChip(
                        title = if (zh) "帮手就绪" else "Helpers",
                        value = "$readyHelpers/${model.allHelperStatuses.size.coerceAtLeast(1)}",
                        highlight = readyHelpers > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Button(
                onClick = { busy = true; onSync(); busy = false },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ClashGoldBright,
                    contentColor = ClashOakDeep,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sync),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (busy) stringResource(R.string.btn_syncing) else stringResource(R.string.btn_sync_clipboard),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    // 2. Onboarding instructions card (only shown prominently before first village is synced)
    if (!model.hasData) {
        ClashCard {
            SectionHeaderRow(
                title = if (zh) "三步开始使用" else "Quick Start",
                accentColor = ClashGold,
            )
            Text(stringResource(R.string.main_instructions), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (zh) "提示：也可以在游戏导出文本时点击系统“分享 -> 同步到 CC Buddy”，免剪贴板权限弹窗直接同步。"
                else "Tip: You can also use Android System Share -> Sync to CC Buddy directly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 3. Compact last sync status pill
    val last = log.lastResult
    if (last != null) {
        val isError = last.ok == false
        val tint = if (isError) ClashCrimson else ClashEmerald
        val statusLabel = if (last.ok == true) stringResource(R.string.sync_ok) else stringResource(R.string.sync_failed)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.1f))
                .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            MicroPill(text = statusLabel, bgColor = tint, textColor = Color.White)
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${fmt(last.at, zh)} · ${last.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = SyncRunner.plainText(last.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) ClashCrimson else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    // 4. Multi-village selector (clean pills)
    if (accounts.byTag.size > 1) {
        ClashCard {
            SectionHeaderRow(
                title = if (zh) "切换村庄账号" else "Saved Villages",
                accentColor = ClashGold,
                badgeText = "${accounts.byTag.size}",
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                accounts.all.forEach { (tag, s) ->
                    val label = accounts.displayNameFor(tag, tag) +
                        (s.export?.townHallLevel?.let { if (zh) " (${it}本)" else " (TH$it)" } ?: "")
                    FilterChip(
                        selected = tag == accounts.current,
                        onClick = { onSwitchAccount(tag) },
                        label = { Text(label, fontWeight = if (tag == accounts.current) FontWeight.Bold else FontWeight.Normal) },
                    )
                }
            }
        }
    }

    if (!model.hasData) return

    // 5. Village Scope Switcher + Quick Boost Dock
    ClashCard {
        SegmentedPillBar(
            items = listOf(
                VillageScope.HOME to (if (zh) "家乡" else "Home"),
                VillageScope.BUILDER_BASE to (if (zh) "夜世界" else "Builder Base"),
                VillageScope.MIXED to (if (zh) "双村" else "Both"),
            ),
            selected = settings.villageScope,
            onSelect = onScopeChange,
        )

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_spark), contentDescription = null, tint = ClashGold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (zh) "快捷加速（点击 +1 次，点 − 撤销）" else "Quick boosts (tap to add / undo)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val pillsToShow = buildList {
                if (settings.villageScope != VillageScope.BUILDER_BASE) {
                    add(Triple(model.bite, if (zh) "工人大餐" else "Bite", "builder_bite" to R.drawable.ic_builder_bite))
                    add(Triple(model.builderPotion, if (zh) "工人药水" else "Builder", "builder_potion" to R.drawable.ic_builder_potion))
                    add(Triple(model.researchPotion, if (zh) "研究药水" else "Research", "research_potion" to R.drawable.ic_research_potion))
                    add(Triple(model.studySoup, if (zh) "研究浓汤" else "Soup", "study_soup" to R.drawable.ic_study_soup))
                    add(Triple(model.petPotion, if (zh) "战宠药水" else "Pet", "pet_potion" to R.drawable.ic_pet_potion))
                }
                if (settings.villageScope != VillageScope.HOME) {
                    add(Triple(model.clockTower, if (zh) "时光钟塔" else "Clock Tower", "clock_tower" to R.drawable.ic_clock_tower))
                }
            }
            pillsToShow.forEach { (pill, label, assetPair) ->
                QuickBoostPill(pill, label, assetPair.first, assetPair.second, onBoostTap)
            }
        }
    }

    // 6. Active Upgrades Queues (with real WebP item icons)
    if (settings.villageScope != VillageScope.BUILDER_BASE) {
        ClashCard {
            SectionHeaderRow(
                title = "${model.buildersLabel}${if (model.goblinWorking) strings.goblinPlus else ""}",
                accentColor = ClashGold,
                badgeText = if (model.idleBuildersCount > 0) {
                    if (zh) "${model.idleBuildersCount} 空闲" else "${model.idleBuildersCount} FREE"
                } else null,
                badgeColor = ClashAmberWarn,
            )
            val rows = model.builderRows.ifEmpty {
                listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings))
            }
            rows.forEach { UpgradeJobRow(it, zh, ClashGold) }
        }

        ClashCard {
            SectionHeaderRow(title = strings.labSection, accentColor = ClashElixir)
            model.labRows.forEach { UpgradeJobRow(it, zh, ClashElixir) }
        }

        ClashCard {
            SectionHeaderRow(title = strings.petsSection, accentColor = ClashPetTeal)
            UpgradeJobRow(model.petRow, zh, ClashPetTeal)
        }
    }

    if (settings.villageScope != VillageScope.HOME) {
        val bhNote = state.export?.clockTowerCooldownRemaining?.let {
            if (zh) "钟塔冷却 ${it / 60}分" else "CT CD ${it / 60}m"
        }
        ClashCard {
            SectionHeaderRow(
                title = model.bbBuildersLabel,
                accentColor = ClashBbTop,
                badgeText = bhNote,
                badgeColor = ClashBbTop,
            )
            val bbRows = model.bbBuilderRows.ifEmpty {
                listOf(WidgetModelBuilder.idleRow(if (zh) "建筑大师" else "Master Builder", GameIds.BUILDER_HALL, strings))
            }
            bbRows.forEach { UpgradeJobRow(it, zh, ClashBbTop) }
        }

        ClashCard {
            SectionHeaderRow(title = if (zh) "星空实验室" else "STAR LAB", accentColor = ClashElixir)
            UpgradeJobRow(model.bbLabRow, zh, ClashElixir)
        }
    }

    // 7. All 4 Village Helpers 2×2 Visual Grid
    if (model.allHelperStatuses.isNotEmpty()) {
        val calNow = TimeCalibration.effectiveNow(now, state.timeOffsetSec)
        ClashCard {
            val readyCount = model.allHelperStatuses.count { it is AllHelperStatus.Ready }
            SectionHeaderRow(
                title = if (zh) "村庄帮手总览 (${model.allHelperStatuses.size}/4)" else "Village Helpers (${model.allHelperStatuses.size}/4)",
                accentColor = ClashEmerald,
                badgeText = if (readyCount > 0) (if (zh) "$readyCount 就绪" else "$readyCount READY") else null,
                badgeColor = ClashEmerald,
            )
            val chunks = model.allHelperStatuses.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunks.forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { h ->
                            HelperTileCard(h = h, calNow = calNow, names = names, strings = strings, zh = zh, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    title: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlight) Color(0x38FFD24A) else Color(0x28000000))
            .border(1.dp, if (highlight) ClashGoldBright.copy(alpha = 0.7f) else Color(0x26FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE9DCC8),
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (highlight) ClashGoldBright else Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickBoostPill(
    pill: BoostPill,
    label: String,
    assetName: String,
    fallbackRes: Int,
    onBoostTap: (String, BoostType) -> Unit,
) {
    val active = pill.active
    val borderColor = if (active) ClashGold else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onBoostTap(WidgetActions.ADD_BOOST, pill.type) }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 18.dp)
        Text(
            text = if (pill.secondsLeft != null) "$label · ${pill.text}" else label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
        if (pill.canUndo) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ClashCrimson.copy(alpha = 0.16f))
                    .clickable { onBoostTap(WidgetActions.UNDO_BOOST, pill.type) }
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text("−", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ClashCrimson)
            }
        }
    }
}

@Composable
private fun HelperTileCard(
    h: AllHelperStatus,
    calNow: Long,
    names: NameMap,
    strings: CoreStrings,
    zh: Boolean,
    modifier: Modifier = Modifier,
) {
    val (assetName, fallbackRes) = when (h.kind) {
        VillageHelperKind.APPRENTICE -> "apprentice" to R.drawable.ic_cat_troop
        VillageHelperKind.LAB_ASSISTANT -> "lab_assistant" to R.drawable.ic_cat_troop
        VillageHelperKind.PROSPECTOR -> "prospector" to R.drawable.ic_helper_prospector
        VillageHelperKind.ALCHEMIST -> "alchemist" to R.drawable.ic_helper_alchemist
    }
    val statusText = when (h) {
        is AllHelperStatus.Working -> {
            val recur = if (h.isRecurrent) (if (zh) " · 循环" else " · Recur") else ""
            (if (zh) "协助: " else "On ") + names.title(h.job, strings) + recur
        }
        is AllHelperStatus.Cooldown -> {
            val cd = HelperStatuses.formatCooldown(h.readyAt - calNow)
            if (zh) "冷却 $cd" else "CD $cd"
        }
        is AllHelperStatus.Ready -> if (zh) "已就绪" else "Ready"
    }
    val statusColor = when (h) {
        is AllHelperStatus.Ready -> ClashEmerald
        is AllHelperStatus.Working -> ClashGold
        is AllHelperStatus.Cooldown -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                width = 1.dp,
                color = if (h is AllHelperStatus.Ready) ClashEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 30.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = helperLocalizedName(h.kind, zh),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Lv.${h.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = statusColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
    var previewTheme by remember { mutableStateOf(WidgetThemeStyle.CLASSIC_WOOD) }
    var showRawText by remember { mutableStateOf(false) }

    // 1. Live Interactive Widget Visual Preview
    ClashCard {
        SectionHeaderRow(
            title = if (zh) "桌面小部件实景预览" else "Desktop Widget Preview",
            accentColor = ClashGold,
        )
        SegmentedPillBar(
            items = listOf(
                WidgetThemeStyle.CLASSIC_WOOD to (if (zh) "经典木纹" else "Classic Wood"),
                WidgetThemeStyle.DARK_SLATE to (if (zh) "深空玄石" else "Obsidian Slate"),
                WidgetThemeStyle.COMPACT_TOP3 to (if (zh) "紧凑 Top3" else "Top 3"),
            ),
            selected = previewTheme,
            onSelect = { previewTheme = it },
        )
        VisualWidgetPreviewCard(
            model = model,
            themeStyle = previewTheme,
            countdownStyle = settings.countdownStyle,
            zh = zh,
        )
        Text(
            text = if (zh) "小部件顶栏右侧新增「应用」按钮（点击图标外任何顶栏空白也可）可直接进入本 App，无需在桌面另摆应用图标。"
            else "Widgets now include an 'App' button in the header to jump straight into this app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { showRawText = !showRawText }) {
            Text(
                if (showRawText) (if (zh) "收起纯文本预览" else "Hide text diagnostics")
                else (if (zh) "查看纯文本预览" else "Show text diagnostics"),
            )
        }
        if (showRawText) {
            SelectionContainer {
                Text(
                    widgetPreview(model, settings.countdownStyle),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    // 2. Placed Widget Instances
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.widget_title),
            accentColor = ClashEmerald,
            badgeText = if (widgetIdsList.isEmpty()) (if (zh) "未添加" else "0") else "${widgetIdsList.size}",
            badgeColor = if (widgetIdsList.isEmpty()) ClashAmberWarn else ClashEmerald,
        )
        if (widgetIdsList.isEmpty()) {
            Text(stringResource(R.string.widgets_placed_none), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (zh) "添加方法：长按手机桌面空白处 -> 添加小部件 -> 找到「CC Buddy」拖到桌面，随后可为每个小部件独立绑定账号、夜世界视图与皮肤。"
                else "Long-press your home screen -> Widgets -> drag CC Buddy onto your desktop to bind accounts and themes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.widgets_placed_count, widgetIdsList.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            widgetIdsList.forEach { wid ->
                val cfg = widgetConfigs.configFor(wid)
                val acct = cfg.accountTag ?: (if (zh) "自动跟随" else "Auto")
                val scopeLbl = when (cfg.villageScope) {
                    VillageScope.HOME -> if (zh) "仅家乡" else "Home"
                    VillageScope.BUILDER_BASE -> if (zh) "仅夜世界" else "Builder Base"
                    VillageScope.MIXED -> if (zh) "双村" else "Both"
                    null -> if (zh) "全局默认" else "Global"
                }
                val themeLbl = when (cfg.themeStyle) {
                    WidgetThemeStyle.CLASSIC_WOOD -> if (zh) "经典木纹" else "Wood"
                    WidgetThemeStyle.DARK_SLATE -> if (zh) "深空玄石" else "Slate"
                    WidgetThemeStyle.COMPACT_TOP3 -> if (zh) "紧凑Top3" else "Top3"
                }
                val listLbl = if (cfg.listMode == WidgetListMode.SCROLLABLE) (if (zh) "可滚动" else "Scroll") else (if (zh) "固定" else "Fixed")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (zh) "桌面小部件 #$wid" else "Widget #$wid",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "$acct · $scopeLbl · $themeLbl · $listLbl",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { onConfigure(wid) }) {
                        Icon(painterResource(R.drawable.ic_tune), contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (zh) "配置" else "Configure")
                    }
                }
            }
            if (widgetSizes.isNotEmpty()) {
                Text(widgetSizes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // 3. Refresh & Exact Alarm Control
    ClashCard {
        SectionHeaderRow(
            title = if (zh) "刷新与闹钟精度" else "Refresh & Exact Alarms",
            accentColor = MaterialTheme.colorScheme.primary,
        )
        SwitchRow(stringResource(R.string.switch_live_countdown), settings.liveCountdown, onToggleLiveCountdown)
        Button(onClick = onRefreshAll, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_sync), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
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

    ClashCard {
        SectionHeaderRow(
            title = if (zh) "快捷同步入口指南" else "Quick Sync Channels",
            accentColor = ClashGold,
        )
        GuideRowCard(
            iconRes = R.drawable.ic_tile_sync,
            title = if (zh) "通知栏快捷磁贴" else "Quick Settings Tile",
            desc = if (zh) "下拉通知栏添加「CC Buddy 同步」，游戏内下拉一键完成同步。" else "Add \"CC Buddy Sync\" to your Quick Settings shade for one-tap sync.",
        )
        GuideRowCard(
            iconRes = R.drawable.ic_spark,
            title = if (zh) "系统分享直接导入" else "Android System Share",
            desc = if (zh) "复制或分享游戏 JSON 文本到「同步到 CC Buddy」，绕过剪贴板权限弹窗。" else "Share JSON text to \"Sync to CC Buddy\" directly.",
        )
        GuideRowCard(
            iconRes = R.drawable.ic_open_app,
            title = if (zh) "小部件顶栏直达 App" else "Open App from Widget",
            desc = if (zh) "点击桌面小部件顶栏「应用」按钮或村庄标题即可直接打开本应用。" else "Tap the 'App' button or village title on any widget to open this app.",
        )
    }

    UnknownItemsSection(accounts.all.mapNotNull { it.second.export }, userItems)

    ClashCard {
        val exactOk = WidgetAlarm.canScheduleExact(context)
        SectionHeaderRow(
            title = stringResource(R.string.diagnostics_title),
            accentColor = ClashBbTop,
            badgeText = if (exactOk) (if (zh) "精确闹钟正常" else "Exact OK") else (if (zh) "受限" else "Restricted"),
            badgeColor = if (exactOk) ClashEmerald else ClashAmberWarn,
        )
        val alarmsText = if (exactOk) stringResource(R.string.exact_alarms_allowed)
        else stringResource(R.string.exact_alarms_denied)
        Text(
            stringResource(R.string.diag_icons_times, iconsSize, timesSize, alarmsText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        CrashSection()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Text(stringResource(R.string.recent_activity_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        if (log.entries.isEmpty()) {
            Text(stringResource(R.string.nothing_yet), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                log.entries.take(12).forEach { entry ->
                    val badgeColor = when (entry.ok) {
                        true -> ClashEmerald
                        false -> ClashCrimson
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(8.dp),
                    ) {
                        MicroPill(
                            text = when (entry.ok) { true -> "OK"; false -> "FAIL"; null -> "INFO" },
                            bgColor = badgeColor.copy(alpha = 0.16f),
                            textColor = badgeColor,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${fmt(entry.at, zh)} · ${entry.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                SyncRunner.plainText(entry.message),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }

    AboutSection()
}

@Composable
private fun GuideRowCard(
    iconRes: Int,
    title: String,
    desc: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    appendLine("${m.title}   [App] [Sync]")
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
