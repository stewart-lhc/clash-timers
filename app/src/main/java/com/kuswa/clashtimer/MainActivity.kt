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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.HelperStatuses
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.SyncLog
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageHelperKind
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.VillageUnlocks
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.AboutSection
import com.kuswa.clashtimer.ui.AssetArtworkIcon
import com.kuswa.clashtimer.ui.ClashCard
import com.kuswa.clashtimer.ui.GameItemIcon
import com.kuswa.clashtimer.ui.MicroPill
import com.kuswa.clashtimer.ui.PlayerNameDialog
import com.kuswa.clashtimer.ui.SectionHeaderRow
import com.kuswa.clashtimer.ui.SettingsSection
import com.kuswa.clashtimer.ui.UnknownItemsSection
import com.kuswa.clashtimer.ui.UpgradeJobRow
import com.kuswa.clashtimer.ui.VisualWidgetPreviewCard
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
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
    val accounts by repo.accounts.collectAsState(Accounts())
    val state = accounts.currentState
    val settings by repo.settings.collectAsState(AppSettings())
    val storedSettings by repo.settings.collectAsState<AppSettings, AppSettings?>(null)
    val resolvedLang = remember(context, settings.language) { LocaleController.resolvedLanguage(context) }
    val strings = remember(context, settings.language) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese
    val names = remember(userItems, resolvedLang) { Names.get(context, resolvedLang).withUser(userItems.names) }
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

    val effectiveName = remember(accounts, settings, strings) {
        val cur = accounts.current
        if (cur != null) accounts.displayLabel(cur, settings.displayName(strings))
        else settings.displayName(strings)
    }
    val effectiveSettings = remember(settings, effectiveName) {
        settings.copy(playerName = effectiveName, villageScope = VillageScope.MIXED, liveCountdown = true)
    }
    val model = remember(state, effectiveSettings, names, times, now, strings) {
        WidgetModelBuilder.build(state, effectiveSettings, names, times, now, strings = strings)
    }
    val allAccountModels = remember(accounts, settings, names, times, now, strings) {
        accounts.orderedTags.mapNotNull { tag ->
            val acctState = accounts.byTag[tag] ?: return@mapNotNull null
            val acctSettings = settings.copy(
                playerName = accounts.displayLabel(tag, settings.displayName(strings)),
                villageScope = VillageScope.MIXED,
                liveCountdown = true,
            )
            WidgetModelBuilder.build(acctState, acctSettings, names, times, now, strings = strings).takeIf { it.hasData }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { WidgetUpdater.updateAll(context, "app_open") }
        while (true) {
            now = System.currentTimeMillis() / 1000
            widgetIdsList = runCatching { WidgetUpdater.widgetIds(context).toList() }.getOrDefault(emptyList())
            delay(1_000)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    val subtitle = state.export?.let { e ->
                        val badges = listOfNotNull(
                            e.townHallLevel?.let { strings.thShort(it) },
                            if (VillageUnlocks.hasBuilderBase(e)) e.builderHallLevel?.let { strings.bhShort(it) } else null,
                        ).joinToString(" · ").ifEmpty { e.tag }
                        "$effectiveName · $badges"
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
                    Triple(MainTab.DASHBOARD, stringResource(R.string.nav_dashboard), R.drawable.ic_nav_dashboard),
                    Triple(MainTab.WIDGETS, stringResource(R.string.nav_widgets), R.drawable.ic_nav_widgets),
                    Triple(MainTab.SETTINGS, stringResource(R.string.nav_settings), R.drawable.ic_nav_settings),
                    Triple(MainTab.MORE, stringResource(R.string.nav_more), R.drawable.ic_nav_more),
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
                    onRemoveAccount = { tag ->
                        scope.launch {
                            repo.updateAccounts { it.remove(tag) to Unit }
                            repo.updateWidgetConfigs { it.pruneAccount(tag) }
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
                    accounts = accounts,
                    allModels = allAccountModels,
                    fallbackModel = model,
                    settings = effectiveSettings,
                    strings = strings,
                    onConfigure = { wid -> context.startActivity(WidgetConfigActivity.intent(context, wid)) },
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
    onRemoveAccount: (String) -> Unit,
    onBoostTap: (String, BoostType) -> Unit,
) {
    val zh = strings.isChinese
    var busy by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var removeTarget by remember { mutableStateOf<String?>(null) }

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

    removeTarget?.let { tag ->
        val label = accounts.displayLabel(tag, tag)
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.remove_account_title)) },
            text = { Text(stringResource(R.string.remove_account_msg, label, tag)) },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveAccount(tag)
                    removeTarget = null
                }) {
                    Text(stringResource(R.string.btn_remove), color = ClashCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    // 1. Hero Village Command Banner
    val heroBrush = Brush.verticalGradient(listOf(ClashWoodTop, ClashOak, ClashWoodBottom))
    val heroBorder = Color(0xFF8E6A44)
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
                    iconIds = listOf(GameIds.TOWN_HALL),
                    fallbackIcon = FallbackIcon.BUILDING,
                    size = 54.dp,
                    slotBg = Color(0x40000000),
                )
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    var acctMenuOpen by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (accounts.byTag.isNotEmpty()) {
                                            Modifier
                                                .background(Color(0x28000000))
                                                .clickable { acctMenuOpen = true }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                Text(
                                    text = model.playerName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                export?.townHallLevel?.let { th ->
                                    MicroPill(
                                        text = strings.thShort(th),
                                        bgColor = ClashGoldBright,
                                        textColor = ClashOakDeep,
                                    )
                                }
                                if (model.hasBuilderBase) {
                                    export?.builderHallLevel?.let { bh ->
                                        MicroPill(
                                            text = strings.bhShort(bh),
                                            bgColor = ClashBbTop,
                                            textColor = Color.White,
                                        )
                                    }
                                }
                                if (accounts.byTag.isNotEmpty()) {
                                    Text(
                                        text = "▾",
                                        color = ClashGoldBright,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                            Text(
                                text = if (export != null) {
                                    val offsetSuffix = if (state.timeOffsetSec != 0L) " · ${TimeCalibration.formatOffset(state.timeOffsetSec, zh)}" else ""
                                    stringResource(R.string.export_copied_at, fmt(export.timestamp, zh), export.tag) + offsetSuffix
                                } else {
                                    stringResource(R.string.no_village_yet)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE9DCC8),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        DropdownMenu(
                            expanded = acctMenuOpen,
                            onDismissRequest = { acctMenuOpen = false },
                        ) {
                            accounts.orderedTags.forEach { tag ->
                                val s = accounts.byTag[tag] ?: return@forEach
                                val label = accounts.displayLabel(tag, settings.displayName(strings))
                                val badges = listOfNotNull(
                                    s.export?.townHallLevel?.let { strings.thShort(it) },
                                    if (s.export?.let { VillageUnlocks.hasBuilderBase(it) } == true) {
                                        s.export?.builderHallLevel?.let { strings.bhShort(it) }
                                    } else null,
                                ).joinToString("/")
                                val clock = s.export?.timestamp?.let { WidgetRenderer.formatUpdateClock(it) } ?: ""
                                val sub = listOfNotNull(
                                    badges.takeIf { it.isNotEmpty() },
                                    if (label != tag) tag else null,
                                    clock.takeIf { it.isNotEmpty() },
                                ).joinToString(" · ")
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (tag == accounts.current) FontWeight.Bold else FontWeight.Medium,
                                                )
                                                if (sub.isNotEmpty()) {
                                                    Text(
                                                        text = sub,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            if (tag == accounts.current) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_check),
                                                    contentDescription = null,
                                                    tint = ClashEmerald,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        acctMenuOpen = false
                                        onSwitchAccount(tag)
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.add_account_menu),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                enabled = false,
                                onClick = {},
                            )
                            accounts.current?.let { curTag ->
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.btn_rename)) },
                                    onClick = {
                                        acctMenuOpen = false
                                        renameTarget = curTag
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.btn_remove), color = ClashCrimson) },
                                    onClick = {
                                        acctMenuOpen = false
                                        removeTarget = curTag
                                    },
                                )
                            }
                        }
                    }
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
                        title = stringResource(R.string.stat_builders),
                        value = "${model.buildersBusy}/${model.buildersTotal}" + if (model.goblinWorking) "+1" else "",
                        highlight = model.idleBuildersCount > 0,
                        modifier = Modifier.weight(1f),
                    )
                    if (model.hasBuilderBase) {
                        HeroStatChip(
                            title = stringResource(R.string.stat_bb),
                            value = "${model.bbBuildersBusy}/${model.bbBuildersTotal}",
                            highlight = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (model.allHelperStatuses.isNotEmpty()) {
                        HeroStatChip(
                            title = stringResource(R.string.stat_helpers),
                            value = "$readyHelpers/${model.allHelperStatuses.size}",
                            highlight = readyHelpers > 0,
                            modifier = Modifier.weight(1f),
                        )
                    }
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
                title = stringResource(R.string.quickstart_title),
                accentColor = ClashGold,
            )
            Text(stringResource(R.string.main_instructions), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.quickstart_share_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 3. Inline error banner ONLY when last sync failed (no technical noise on normal success)
    val last = log.lastResult
    if (last?.ok == false) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ClashCrimson.copy(alpha = 0.1f))
                .border(1.dp, ClashCrimson.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            MicroPill(text = stringResource(R.string.sync_failed), bgColor = ClashCrimson, textColor = Color.White)
            Text(
                text = SyncRunner.plainText(last.message),
                style = MaterialTheme.typography.bodySmall,
                color = ClashCrimson,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (!model.hasData) return

    // 5. Quick Boost Dock (dual-village boosts together)
    ClashCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_spark), contentDescription = null, tint = ClashGold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.boosts_dock_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val pillsToShow = buildList {
                add(Triple(model.bite, stringResource(R.string.boosts_bite), "builder_bite" to R.drawable.ic_builder_bite))
                add(Triple(model.builderPotion, stringResource(R.string.boosts_builder), "builder_potion" to R.drawable.ic_builder_potion))
                if (model.hasLaboratory) {
                    add(Triple(model.researchPotion, stringResource(R.string.boosts_research), "research_potion" to R.drawable.ic_research_potion))
                }
                if (model.hasLaboratory || model.hasPetHouse) {
                    add(Triple(model.studySoup, stringResource(R.string.boosts_soup), "study_soup" to R.drawable.ic_study_soup))
                }
                if (model.hasPetHouse) {
                    add(Triple(model.petPotion, stringResource(R.string.boosts_pet), "pet_potion" to R.drawable.ic_pet_potion))
                }
                if (model.hasClockTower) {
                    add(Triple(model.clockTower, stringResource(R.string.boosts_clock_tower), "clock_tower" to R.drawable.ic_clock_tower))
                }
            }
            pillsToShow.forEach { (pill, label, assetPair) ->
                QuickBoostPill(pill, label, assetPair.first, assetPair.second, onBoostTap)
            }
        }
    }

    // 6. Active Upgrades Queues — Home Village + Builder Base unified
    ClashCard {
        SectionHeaderRow(
            title = "${model.buildersLabel}${if (model.goblinWorking) strings.goblinPlus else ""}",
            accentColor = ClashGold,
            badgeText = if (model.idleBuildersCount > 0) strings.freeBadge(model.idleBuildersCount) else null,
            badgeColor = ClashAmberWarn,
        )
        val rows = model.builderRows.ifEmpty {
            listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings))
        }
        rows.forEach { UpgradeJobRow(it, zh, ClashGold) }
    }

    if (model.hasLaboratory) {
        ClashCard {
            SectionHeaderRow(title = strings.labSection, accentColor = ClashElixir)
            model.labRows.forEach { UpgradeJobRow(it, zh, ClashElixir) }
        }
    }

    if (model.hasPetHouse) {
        ClashCard {
            SectionHeaderRow(title = strings.petsSection, accentColor = ClashPetTeal)
            UpgradeJobRow(model.petRow, zh, ClashPetTeal)
        }
    }

    if (model.hasBuilderBase) {
        val bhNote = state.export?.clockTowerCooldownRemaining
            ?.takeIf { model.hasClockTower }
            ?.let {
                if (zh) "钟塔冷却 ${it / 60}分" else "${it / 60}m"
            }
        ClashCard {
            SectionHeaderRow(
                title = model.bbBuildersLabel,
                accentColor = ClashBbTop,
                badgeText = bhNote,
                badgeColor = ClashBbTop,
            )
            val bbRows = model.bbBuilderRows.ifEmpty {
                listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDER_HALL, strings))
            }
            bbRows.forEach { UpgradeJobRow(it, zh, ClashBbTop) }
        }

        if (model.hasStarLaboratory) {
            ClashCard {
                SectionHeaderRow(title = strings.starLabSection, accentColor = ClashElixir)
                UpgradeJobRow(model.bbLabRow, zh, ClashElixir)
            }
        }
    }

    // 7. All 4 Village Helpers 2×2 Visual Grid
    if (model.allHelperStatuses.isNotEmpty()) {
        val calNow = TimeCalibration.effectiveNow(now, state.timeOffsetSec)
        ClashCard {
            val readyCount = model.allHelperStatuses.count { it is AllHelperStatus.Ready }
            SectionHeaderRow(
                title = stringResource(R.string.helpers_overview_title, model.allHelperStatuses.size, 4),
                accentColor = ClashEmerald,
                badgeText = if (readyCount > 0) stringResource(R.string.helpers_ready_badge, readyCount) else null,
                badgeColor = ClashEmerald,
            )
            val chunks = model.allHelperStatuses.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunks.forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { h ->
                            HelperTileCard(h = h, calNow = calNow, names = names, strings = strings, modifier = Modifier.weight(1f))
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
            val recur = if (h.isRecurrent) " · ${stringResource(R.string.recur_tag)}" else ""
            stringResource(R.string.helper_working_prefix, names.title(h.job, strings)) + recur
        }
        is AllHelperStatus.Cooldown -> {
            val cd = HelperStatuses.formatCooldown(h.readyAt - calNow, strings)
            stringResource(R.string.helper_cooldown_prefix, cd)
        }
        is AllHelperStatus.Ready -> stringResource(R.string.helper_ready)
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
                    text = strings.helperName(h.kind),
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
    accounts: Accounts,
    allModels: List<WidgetModel>,
    fallbackModel: WidgetModel,
    settings: AppSettings,
    strings: CoreStrings,
    onConfigure: (Int) -> Unit,
    onRefreshAll: () -> Unit,
) {
    val zh = strings.isChinese
    val context = androidx.compose.ui.platform.LocalContext.current
    var previewTheme by remember { mutableStateOf(WidgetThemeStyle.CLASSIC_WOOD) }

    // 1. Live Interactive Widget Visual Preview
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.widget_preview_card_title),
            accentColor = ClashGold,
        )
        com.kuswa.clashtimer.ui.SegmentedPillBar(
            items = listOf(
                WidgetThemeStyle.CLASSIC_WOOD to stringResource(R.string.theme_classic_wood),
                WidgetThemeStyle.DARK_SLATE to stringResource(R.string.theme_dark_slate),
                WidgetThemeStyle.COMPACT_TOP3 to stringResource(R.string.theme_compact_top3),
            ),
            selected = previewTheme,
            onSelect = { previewTheme = it },
        )
        VisualWidgetPreviewCard(
            model = allModels.firstOrNull() ?: fallbackModel,
            themeStyle = previewTheme,
            countdownStyle = settings.countdownStyle,
            zh = zh,
            availableAccountsCount = accounts.byTag.size,
        )
        Text(
            text = stringResource(R.string.widget_preview_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // 2. Placed Widget Instances
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.widget_title),
            accentColor = ClashEmerald,
            badgeText = "${widgetIdsList.size}",
            badgeColor = if (widgetIdsList.isEmpty()) ClashAmberWarn else ClashEmerald,
        )
        if (widgetIdsList.isEmpty()) {
            Text(stringResource(R.string.widgets_placed_none), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.widgets_add_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.widgets_placed_count, widgetIdsList.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            widgetIdsList.forEachIndexed { idx, wid ->
                val cfg = widgetConfigs.configFor(wid)
                val acctSummary = when {
                    cfg.isAllAccounts -> if (accounts.byTag.size > 1) {
                        stringResource(R.string.widget_acct_all, accounts.byTag.size)
                    } else stringResource(R.string.widget_acct_all_single)
                    else -> cfg.resolvedTags(accounts).joinToString(" · ") { tag ->
                        accounts.displayLabel(tag, tag)
                    }.ifEmpty { stringResource(R.string.widget_acct_all_single) }
                }
                val themeLbl = when (cfg.themeStyle) {
                    WidgetThemeStyle.CLASSIC_WOOD -> stringResource(R.string.theme_classic_wood)
                    WidgetThemeStyle.DARK_SLATE -> stringResource(R.string.theme_dark_slate)
                    WidgetThemeStyle.COMPACT_TOP3 -> stringResource(R.string.theme_compact_top3)
                }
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
                            stringResource(R.string.widget_item_title, idx + 1),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "$acctSummary · $themeLbl",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(onClick = { onConfigure(wid) }) {
                        Icon(painterResource(R.drawable.ic_tune), contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_configure))
                    }
                }
            }
        }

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
) {
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.quick_channels_title),
            accentColor = ClashGold,
        )
        GuideRowCard(
            iconRes = R.drawable.ic_tile_sync,
            title = stringResource(R.string.channel_tile_title),
            desc = stringResource(R.string.channel_tile_desc),
        )
        GuideRowCard(
            iconRes = R.drawable.ic_spark,
            title = stringResource(R.string.channel_share_title),
            desc = stringResource(R.string.channel_share_desc),
        )
        GuideRowCard(
            iconRes = R.drawable.ic_open_app,
            title = stringResource(R.string.channel_app_title),
            desc = stringResource(R.string.channel_app_desc),
        )
    }

    UnknownItemsSection(accounts.all.mapNotNull { it.second.export }, userItems)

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
