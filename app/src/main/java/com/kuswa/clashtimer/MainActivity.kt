package com.kuswa.clashtimer

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.annotation.DrawableRes
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AlertSeverity
import com.kuswa.clashtimer.core.AlertTarget
import com.kuswa.clashtimer.core.AllHelperStatus
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.BoostPill
import com.kuswa.clashtimer.core.BoostType
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.EventsMetaResponse
import com.kuswa.clashtimer.core.FallbackIcon
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.HelperStatuses
import com.kuswa.clashtimer.core.LibraryFavorites
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.PriorityAlert
import com.kuswa.clashtimer.core.PriorityAlerts
import com.kuswa.clashtimer.core.SyncLog
import com.kuswa.clashtimer.core.TimeCalibration
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageHelperKind
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetActions
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetModel
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.core.containsVerifiedTag
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ExtraNames
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.OnlineSyncManager
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.ArmyProfileTab
import com.kuswa.clashtimer.ui.ArmySectionTab
import com.kuswa.clashtimer.ui.ArmyTopTab
import com.kuswa.clashtimer.ui.AssetArtworkIcon
import com.kuswa.clashtimer.ui.ClashButton
import com.kuswa.clashtimer.ui.ClashButtonTone
import com.kuswa.clashtimer.ui.ClashCard
import com.kuswa.clashtimer.ui.ClashDialog
import com.kuswa.clashtimer.ui.ClashDivider
import com.kuswa.clashtimer.ui.EventCycleStrip
import com.kuswa.clashtimer.ui.EventsCalendarDialog
import com.kuswa.clashtimer.ui.LibrarySection
import com.kuswa.clashtimer.ui.LibrarySubTab
import com.kuswa.clashtimer.ui.MaintenanceBanner
import com.kuswa.clashtimer.ui.MicroPill
import com.kuswa.clashtimer.ui.PlayerNameDialog
import com.kuswa.clashtimer.ui.RemoteBadgeImage
import com.kuswa.clashtimer.ui.SectionHeaderRow
import com.kuswa.clashtimer.ui.SegmentedIconPillBar
import com.kuswa.clashtimer.ui.SegmentedTabItem
import com.kuswa.clashtimer.ui.SettingsSection
import com.kuswa.clashtimer.ui.UpgradeJobRow
import com.kuswa.clashtimer.ui.VerifiedPillBadge
import com.kuswa.clashtimer.ui.VerifiedSealIcon
import com.kuswa.clashtimer.ui.VisualWidgetPreviewCard
import com.kuswa.clashtimer.ui.WarSubTab
import com.kuswa.clashtimer.ui.WarTab
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashBbTop
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashElixir
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashPetTeal
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import com.kuswa.clashtimer.widget.WidgetAlarm
import com.kuswa.clashtimer.widget.WidgetConfigActivity
import com.kuswa.clashtimer.widget.WidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MainTab { DASHBOARD, WAR, ARMY, LIBRARY, SETTINGS }

private enum class DashboardFilter { HOME, BB, HELPERS }

class MainActivity : ComponentActivity() {
    private var requestedTab by mutableStateOf<MainTab?>(null)
    private var requestedWidgetsOverlay by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyStartIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        setContent {
            ClashTimerTheme {
                MainShell(
                    requestedTab = requestedTab,
                    onConsumedRequestedTab = { requestedTab = null },
                    requestedWidgetsOverlay = requestedWidgetsOverlay,
                    onConsumedRequestedWidgetsOverlay = { requestedWidgetsOverlay = false },
                    onLanguageChanged = { recreate() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyStartIntent(intent)
    }

    private fun applyStartIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(EXTRA_START_TAB) ?: return
        if (raw == "WIDGETS") {
            requestedWidgetsOverlay = true
        } else {
            requestedTab = parseStartTab(intent)
        }
    }

    private fun parseStartTab(intent: Intent?): MainTab? {
        val raw = intent?.getStringExtra(EXTRA_START_TAB) ?: return null
        if (raw == "MORE") return MainTab.SETTINGS
        return MainTab.entries.firstOrNull { it.name == raw }
    }

    companion object {
        const val EXTRA_START_TAB = "start_tab"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    requestedTab: MainTab?,
    onConsumedRequestedTab: () -> Unit,
    requestedWidgetsOverlay: Boolean,
    onConsumedRequestedWidgetsOverlay: () -> Unit,
    onLanguageChanged: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val palette = ClashTheme.colors
    val repo = remember { StateRepository(context) }
    val times = remember { Times.get(context) }
    val scope = rememberCoroutineScope()

    val userItems by repo.userItems.collectAsState(UserItems())
    val accounts by repo.accounts.collectAsState(Accounts())
    val libraryFavorites by repo.libraryFavorites.collectAsState(LibraryFavorites())
    val personalVault by repo.personalVault.collectAsState(com.kuswa.clashtimer.core.PersonalVault())
    val chronicles by repo.chronicles.collectAsState(com.kuswa.clashtimer.core.VillageChronicleStore())
    val verifiedTags by repo.verifiedTags.collectAsState(emptySet())
    val state = accounts.currentState
    val settings by repo.settings.collectAsState(AppSettings())
    val storedSettings by repo.settings.collectAsState<AppSettings, AppSettings?>(null)
    val resolvedLang = remember(context, settings.language) { LocaleController.resolvedLanguage(context) }
    val strings = remember(context, settings.language) { LocaleController.coreStrings(context) }
    val names = remember(userItems, resolvedLang) { Names.get(context, resolvedLang).withUser(userItems.names) }
    val extraNames = remember(resolvedLang) { ExtraNames.get(context, resolvedLang) }
    val log by repo.syncLog.collectAsState(SyncLog())
    val widgetConfigs by repo.widgetConfigs.collectAsState(WidgetConfigs())
    val eventsMeta by repo.eventsMeta.collectAsState(null)

    LaunchedEffect(settings.online.enabled) {
        if (settings.online.enabled) {
            runCatching { OnlineSyncManager.refreshEventsMetaIfNeeded(context, repo, settings.online) }
        }
    }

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

    var currentTab by rememberSaveable { mutableStateOf(requestedTab ?: MainTab.DASHBOARD) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onConsumedRequestedTab()
        }
    }

    // Hoist sub-tabs & scroll positions so bottom-dock switches preserve top-bar selection and position.
    var dashboardFilter by rememberSaveable { mutableStateOf(DashboardFilter.HOME) }
    var warSubTab by rememberSaveable { mutableStateOf(WarSubTab.LIVE_WAR) }
    var armyTopTab by rememberSaveable { mutableStateOf(ArmyTopTab.OVERVIEW) }
    var armySectionTab by rememberSaveable { mutableStateOf(ArmySectionTab.HEROES) }
    var armyOnlyUnmaxed by rememberSaveable { mutableStateOf(false) }
    var librarySubTab by rememberSaveable { mutableStateOf(LibrarySubTab.BASES) }
    val stateHolder = rememberSaveableStateHolder()

    val dashboardScroll = rememberScrollState()
    val warScroll = rememberScrollState()
    val armyScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    val libraryListState = rememberLazyListState()

    var showWidgetsOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(requestedWidgetsOverlay) {
        if (requestedWidgetsOverlay) {
            showWidgetsOverlay = true
            onConsumedRequestedWidgetsOverlay()
        }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    var widgetIdsList by remember { mutableStateOf(emptyList<Int>()) }
    var onlineRefreshing by remember { mutableStateOf(false) }
    var settingsRefreshing by remember { mutableStateOf(false) }
    var onlineRefreshNonce by remember { mutableIntStateOf(0) }

    var renameTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var removeTarget by remember { mutableStateOf<String?>(null) }

    val effectiveName = remember(accounts, settings, strings) {
        val cur = accounts.current
        if (cur != null) accounts.displayLabel(cur, settings.displayName(strings), strings)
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
                playerName = accounts.displayLabel(tag, settings.displayName(strings), strings),
                villageScope = VillageScope.MIXED,
                liveCountdown = true,
            )
            WidgetModelBuilder.build(acctState, acctSettings, names, times, now, strings = strings).takeIf { it.hasData }
        }
    }

    val switchAccount: (String) -> Unit = { tag ->
        scope.launch {
            val updatedAccounts = repo.updateAccounts {
                val next = it.copy(current = tag)
                next to next
            }
            repo.updateWidgetConfigs { it.followAppAccount(tag, updatedAccounts) }
            SyncRunner.refreshWidgets(context, "app")
        }
    }

    LaunchedEffect(Unit) {
        runCatching { WidgetUpdater.updateAll(context, "app_open") }
        launch {
            runCatching { OnlineSyncManager.refreshAllStale(context, force = false) }
        }
        while (true) {
            now = System.currentTimeMillis() / 1000
            widgetIdsList = runCatching { WidgetUpdater.widgetIds(context).toList() }.getOrDefault(emptyList())
            delay(1_000)
        }
    }

    val triggerOnlineRefreshCurrent: () -> Unit = {
        val tag = accounts.current
        if (!onlineRefreshing) {
            onlineRefreshing = true
            onlineRefreshNonce += 1
            scope.launch {
                if (tag != null) {
                    runCatching { OnlineSyncManager.refreshAccount(context, tag, force = true, refreshWidget = true) }
                }
                if (settings.online.enabled) {
                    runCatching { OnlineSyncManager.refreshEventsMetaIfNeeded(context, repo, settings.online, force = true) }
                }
                onlineRefreshing = false
            }
        }
    }

    renameTarget?.let { (tag, isNew) ->
        PlayerNameDialog(
            current = accounts.displayNames[tag],
            firstLaunch = false,
            accountTag = tag,
            isNewAccount = isNew,
            onlineName = accounts.onlineNameFor(tag),
            onDone = { newName ->
                scope.launch {
                    repo.updateAccounts { it.withDisplayName(tag, newName) to Unit }
                    SyncRunner.refreshWidgets(context, "app")
                }
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    removeTarget?.let { tag ->
        val label = accounts.displayLabel(tag, tag, strings)
        ClashDialog(
            onDismissRequest = { removeTarget = null },
            title = stringResource(R.string.remove_account_title),
            confirmButton = {
                ClashButton(
                    onClick = {
                        scope.launch {
                            repo.updateAccounts { it.remove(tag) to Unit }
                            repo.updateWidgetConfigs { it.pruneAccount(tag) }
                            SyncRunner.refreshWidgets(context, "app")
                        }
                        removeTarget = null
                    },
                    tone = ClashButtonTone.CRIMSON,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_remove))
                }
            },
            dismissButton = {
                ClashButton(
                    onClick = { removeTarget = null },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            Text(
                text = stringResource(R.string.remove_account_msg, label, tag),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
        }
    }

    val pageTitle = when (currentTab) {
        MainTab.DASHBOARD -> stringResource(R.string.nav_dashboard)
        MainTab.WAR -> stringResource(R.string.nav_war)
        MainTab.ARMY -> stringResource(R.string.nav_army)
        MainTab.LIBRARY -> stringResource(R.string.nav_library)
        MainTab.SETTINGS -> stringResource(R.string.nav_settings)
    }

    Scaffold(
        containerColor = palette.canvasTop,
        topBar = {
            ClashTopHeader(
                pageTitle = pageTitle,
                accounts = accounts,
                allModels = allAccountModels,
                settings = settings,
                strings = strings,
                now = now,
                verifiedTags = verifiedTags,
                showWidgetsButton = currentTab == MainTab.DASHBOARD,
                onOpenWidgets = { showWidgetsOverlay = true },
                onSelectAccount = switchAccount,
                onRenameCurrent = { tag -> renameTarget = tag to false },
                onRemoveCurrent = { tag -> removeTarget = tag },
            )
        },
        bottomBar = {
            ClashBottomDock(
                currentTab = currentTab,
                onSelectTab = { tab -> currentTab = tab },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasTop)
                .padding(padding),
        ) {
            stateHolder.SaveableStateProvider(currentTab) {
                when (currentTab) {
                    MainTab.DASHBOARD -> {
                        PullToRefreshBox(
                            isRefreshing = onlineRefreshing,
                            onRefresh = triggerOnlineRefreshCurrent,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(dashboardScroll)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                DashboardTab(
                                    state = state,
                                    settings = effectiveSettings,
                                    eventsMeta = eventsMeta,
                                    model = model,
                                    names = names,
                                    strings = strings,
                                    log = log,
                                    now = now,
                                    filter = dashboardFilter,
                                    onSelectFilter = { dashboardFilter = it },
                                    onSync = { onResult ->
                                        val text = SyncRunner.readClipboard(context)
                                        scope.launch {
                                            val res = SyncRunner.sync(context, text, "app")
                                            now = System.currentTimeMillis() / 1000
                                            onResult(res)
                                            if (res.isNewAccount && res.needsNickname && res.syncedTag != null) {
                                                renameTarget = res.syncedTag to true
                                            }
                                        }
                                    },
                                    onOpenWarTab = { currentTab = MainTab.WAR },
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
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }

                    MainTab.WAR -> WarTab(
                        accounts = accounts,
                        state = state,
                        settings = settings,
                        strings = strings,
                        extraNames = extraNames,
                        now = now,
                        verifiedTags = verifiedTags,
                        subTab = warSubTab,
                        onSelectSubTab = { warSubTab = it },
                        scrollState = warScroll,
                        refreshNonce = onlineRefreshNonce,
                        refreshing = onlineRefreshing,
                        onRefreshOnline = triggerOnlineRefreshCurrent,
                        onOpenSettings = { currentTab = MainTab.SETTINGS },
                        onUpdateExtraWarClans = { nextList ->
                            scope.launch {
                                repo.updateSettings { it.copy(extraWarClans = nextList) }
                            }
                        },
                    )

                    MainTab.ARMY -> ArmyProfileTab(
                        accounts = accounts,
                        state = state,
                        settings = settings,
                        names = names,
                        extraNames = extraNames,
                        resolvedLang = resolvedLang,
                        model = model,
                        strings = strings,
                        topTab = armyTopTab,
                        onSelectTopTab = { armyTopTab = it },
                        sectionTab = armySectionTab,
                        onSelectSectionTab = { armySectionTab = it },
                        onlyUnmaxed = armyOnlyUnmaxed,
                        onToggleUnmaxed = { armyOnlyUnmaxed = it },
                        scrollState = armyScroll,
                        refreshNonce = onlineRefreshNonce,
                        refreshing = onlineRefreshing,
                        onRefreshOnline = triggerOnlineRefreshCurrent,
                        onOpenSettings = { currentTab = MainTab.SETTINGS },
                        chronicles = chronicles,
                        verifiedTags = verifiedTags,
                        onMarkTagVerified = { tag -> repo.addVerifiedTag(tag) },
                        onRecordChronicleToday = { tag, snap ->
                            scope.launch { repo.updateChronicles { it.record(tag, snap) } }
                        },
                    )

                    MainTab.LIBRARY -> LibrarySection(
                        accounts = accounts,
                        state = state,
                        settings = effectiveSettings,
                        favorites = libraryFavorites,
                        names = names,
                        extraNames = extraNames,
                        resolvedLang = resolvedLang,
                        strings = strings,
                        subTab = librarySubTab,
                        onSelectSubTab = { librarySubTab = it },
                        listState = libraryListState,
                        onToggleFavoriteBase = { item ->
                            scope.launch { repo.updateLibraryFavorites { it.toggleBase(item) } }
                        },
                        onToggleFavoriteArmy = { item ->
                            scope.launch { repo.updateLibraryFavorites { it.toggleArmy(item) } }
                        },
                        vault = personalVault,
                        onUpsertVaultItem = { item ->
                            scope.launch { repo.updatePersonalVault { it.upsertItem(item) } }
                        },
                        onDeleteVaultItem = { id ->
                            scope.launch { repo.updatePersonalVault { it.deleteItem(id) } }
                        },
                        onRecordVaultWin = { id ->
                            scope.launch { repo.updatePersonalVault { it.recordWin(id) } }
                        },
                        onRecordVaultLoss = { id ->
                            scope.launch { repo.updatePersonalVault { it.recordLoss(id) } }
                        },
                        onResetVaultRecord = { id ->
                            scope.launch { repo.updatePersonalVault { it.resetRecord(id) } }
                        },
                        onRecordFavWin = { itemId ->
                            scope.launch { repo.updatePersonalVault { it.recordFavoriteWin(itemId) } }
                        },
                        onRecordFavLoss = { itemId ->
                            scope.launch { repo.updatePersonalVault { it.recordFavoriteLoss(itemId) } }
                        },
                        onSaveFavNote = { itemId, note ->
                            scope.launch { repo.updatePersonalVault { it.updateFavoriteNote(itemId, note) } }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    MainTab.SETTINGS -> {
                        PullToRefreshBox(
                            isRefreshing = settingsRefreshing,
                            onRefresh = {
                                if (!settingsRefreshing) {
                                    settingsRefreshing = true
                                    onlineRefreshNonce += 1
                                    scope.launch {
                                        if (settings.online.enabled) {
                                            runCatching { OnlineSyncManager.refreshAllStale(context, force = true) }
                                            runCatching { OnlineSyncManager.refreshEventsMetaIfNeeded(context, repo, settings.online, force = true) }
                                        }
                                        settingsRefreshing = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(settingsScroll)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SettingsSection(
                                    settings = settings,
                                    strings = strings,
                                    export = state.export,
                                    now = now,
                                    refreshNonce = onlineRefreshNonce,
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
                                    accounts = accounts,
                                    userItems = userItems,
                                    widgetCount = widgetIdsList.size,
                                    onOpenWidgets = { showWidgetsOverlay = true },
                                    vault = personalVault,
                                    chronicles = chronicles,
                                    verifiedTags = verifiedTags,
                                    onExportBackup = { repo.exportPersonalBackup() },
                                    onImportBackup = { bundle -> repo.importPersonalBackup(bundle) },
                                    onMarkTagVerified = { tag -> repo.addVerifiedTag(tag) },
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWidgetsOverlay) {
        Dialog(
            onDismissRequest = { showWidgetsOverlay = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvasTop)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nav_widgets),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    ClashButton(
                        onClick = { showWidgetsOverlay = false },
                        tone = ClashButtonTone.OAK,
                        compact = true,
                    ) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_close))
                    }
                }
                ClashDivider()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WidgetsTab(
                        widgetIdsList = widgetIdsList,
                        widgetConfigs = widgetConfigs,
                        accounts = accounts,
                        allModels = allAccountModels,
                        fallbackModel = model,
                        settings = effectiveSettings,
                        strings = strings,
                        onSelectAccount = switchAccount,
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
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun ClashTopHeader(
    pageTitle: String,
    accounts: Accounts,
    allModels: List<WidgetModel>,
    settings: AppSettings,
    strings: CoreStrings,
    now: Long,
    verifiedTags: Set<String> = emptySet(),
    showWidgetsButton: Boolean = false,
    onOpenWidgets: () -> Unit = {},
    onSelectAccount: (String) -> Unit,
    onRenameCurrent: (String) -> Unit,
    onRemoveCurrent: (String) -> Unit,
) {
    val palette = ClashTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val curTag = accounts.current
    val curState = curTag?.let { accounts.byTag[it] }
    val modelsByTag = remember(allModels) { allModels.associateBy { it.accountTag } }

    val otherUrgent = remember(accounts, modelsByTag, now) {
        accounts.orderedTags.any { tag ->
            if (tag == curTag) return@any false
            val st = accounts.byTag[tag] ?: return@any false
            val sev = PriorityAlerts.accountUrgency(modelsByTag[tag], st.online, now)
            sev == AlertSeverity.CRITICAL || sev == AlertSeverity.WARNING
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvasTop)
            .statusBarsPadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )

            if (showWidgetsButton) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.slotBg)
                        .border(0.75.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenWidgets)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_coc_nav_widgets),
                        contentDescription = stringResource(R.string.nav_widgets),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.nav_widgets),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }

            if (curTag != null && curState != null) {
                val curLabel = accounts.displayLabel(curTag, settings.displayName(strings), strings)
                val curTh = curState.online?.player?.townHallLevel ?: curState.export?.townHallLevel

                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.slotBg)
                            .border(0.75.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                            .clickable { menuExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        AssetArtworkIcon(
                            assetName = ArmyCatalog.townHallIcon(curTh),
                            fallbackRes = R.drawable.ic_cat_building,
                            size = 20.dp,
                        )
                        Text(
                            text = curLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 104.dp),
                        )
                        if (verifiedTags.containsVerifiedTag(curTag)) {
                            VerifiedSealIcon(size = 14.dp)
                        }
                        if (curTh != null) {
                            Text(
                                text = strings.thShort(curTh),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                        if (otherUrgent) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (palette.isDark) ClashCrimsonBright else ClashCrimson),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_down),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier
                            .background(palette.cardBg)
                            .widthIn(min = 230.dp, max = 300.dp),
                    ) {
                        accounts.orderedTags.forEach { tag ->
                            val st = accounts.byTag[tag] ?: return@forEach
                            val label = accounts.displayLabel(tag, settings.displayName(strings), strings)
                            val th = st.online?.player?.townHallLevel ?: st.export?.townHallLevel
                            val bh = st.online?.player?.builderHallLevel ?: st.export?.builderHallLevel
                            val isSelected = tag == curTag
                            val m = modelsByTag[tag]
                            val topAlert = m?.let { PriorityAlerts.evaluate(it, st.online, now, strings).firstOrNull() }
                            val subLine = buildString {
                                append(tag)
                                th?.let { append(" · ${strings.thShort(it)}") }
                                bh?.takeIf { it > 0 }?.let { append(" · ${strings.bhShort(it)}") }
                                topAlert?.takeIf {
                                    it.severity == AlertSeverity.CRITICAL || it.severity == AlertSeverity.WARNING
                                }?.let {
                                    append(" · ${it.shortChipText}")
                                }
                            }

                            DropdownMenuItem(
                                onClick = {
                                    menuExpanded = false
                                    if (!isSelected) onSelectAccount(tag)
                                },
                                leadingIcon = {
                                    AssetArtworkIcon(
                                        assetName = ArmyCatalog.townHallIcon(th),
                                        fallbackRes = R.drawable.ic_cat_building,
                                        size = 26.dp,
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) {
                                                    if (palette.isDark) ClashGoldBright else ClashGold
                                                } else palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (verifiedTags.containsVerifiedTag(tag)) {
                                                VerifiedPillBadge(zh = strings.isChinese, compact = true)
                                            }
                                        }
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (topAlert?.severity == AlertSeverity.CRITICAL) {
                                                if (palette.isDark) ClashCrimsonBright else ClashCrimson
                                            } else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Text(
                                            text = "✓",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (palette.isDark) ClashGoldBright else ClashGold,
                                        )
                                    }
                                } else null,
                            )
                        }

                        ClashDivider()

                        DropdownMenuItem(
                            onClick = {
                                menuExpanded = false
                                onRenameCurrent(curTag)
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.account_menu_rename),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                )
                            },
                        )

                        DropdownMenuItem(
                            onClick = {
                                menuExpanded = false
                                onRemoveCurrent(curTag)
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = null,
                                    tint = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.account_menu_remove),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                )
                            },
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(palette.dockRail),
        )
    }
}

@Composable
private fun ClashBottomDock(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    val palette = ClashTheme.colors
    val tabs = listOf(
        Triple(MainTab.DASHBOARD, stringResource(R.string.nav_dashboard), R.drawable.ic_coc_nav_village),
        Triple(MainTab.WAR, stringResource(R.string.nav_war), R.drawable.ic_coc_nav_war),
        Triple(MainTab.ARMY, stringResource(R.string.nav_army), R.drawable.ic_coc_nav_army),
        Triple(MainTab.LIBRARY, stringResource(R.string.nav_library), R.drawable.ic_coc_nav_library),
        Triple(MainTab.SETTINGS, stringResource(R.string.nav_settings), R.drawable.ic_coc_nav_settings),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.dockTop)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(palette.dockRail),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for ((tab, label, iconRes) in tabs) {
                val selected = currentTab == tab
                val tint = if (selected) palette.dockActiveText else palette.dockInactiveText
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(bottom = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.dockActiveText else Color.Transparent),
                    )
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardTab(
    state: AppState,
    settings: AppSettings,
    eventsMeta: EventsMetaResponse? = null,
    model: WidgetModel,
    names: NameMap,
    strings: CoreStrings,
    log: SyncLog,
    now: Long,
    filter: DashboardFilter,
    onSelectFilter: (DashboardFilter) -> Unit,
    onSync: ((SyncRunner.Result) -> Unit) -> Unit,
    onOpenWarTab: () -> Unit,
    onBoostTap: (String, BoostType) -> Unit,
) {
    val palette = ClashTheme.colors
    var busy by remember { mutableStateOf(false) }
    var showEventsCalendar by remember { mutableStateOf(false) }

    val export = state.export
    val online = state.online
    val th = online?.player?.townHallLevel ?: export?.townHallLevel

    if (eventsMeta?.maintenance == true) {
        MaintenanceBanner()
    }

    // 1. Compact Village Command Bar
    ClashCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AssetArtworkIcon(
                assetName = ArmyCatalog.townHallIcon(th),
                fallbackRes = R.drawable.ic_cat_building,
                size = 44.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (online != null && (online.player.clan != null || online.player.trophies > 0)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        online.player.clan?.let { clan ->
                            RemoteBadgeImage(
                                url = clan.badgeUrl,
                                assetFallbackName = GameIds.TOWN_HALL.toString(),
                                fallbackRes = R.drawable.ic_shield,
                                size = 16.dp,
                            )
                            Text(
                                text = clan.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (online.player.trophies > 0) {
                            AssetArtworkIcon(
                                assetName = ArmyCatalog.ICON_TROPHY,
                                fallbackRes = R.drawable.ic_spark,
                                size = 14.dp,
                            )
                            Text(
                                text = online.player.trophies.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = if (palette.isDark) ClashGoldBright else ClashGold,
                                maxLines = 1,
                            )
                        }
                    }
                } else if (export != null) {
                    Text(
                        text = buildList {
                            export.townHallLevel?.let { add(strings.thShort(it)) }
                            if (model.hasBuilderBase) {
                                export.builderHallLevel?.let { add(strings.bhShort(it)) }
                            }
                            add(export.tag)
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.quickstart_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                    )
                }

                if (export != null) {
                    val offsetSuffix = if (state.timeOffsetSec != 0L) {
                        " · ${TimeCalibration.formatOffset(state.timeOffsetSec, strings)}"
                    } else ""
                    Text(
                        text = stringResource(R.string.synced_label, strings.formatDateShort(export.timestamp)) + offsetSuffix,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.no_village_yet),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            ClashButton(
                onClick = {
                    busy = true
                    onSync { busy = false }
                },
                enabled = !busy,
                tone = ClashButtonTone.GOLD,
                compact = true,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_sync),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (busy) stringResource(R.string.btn_syncing) else stringResource(R.string.btn_sync_short),
                    maxLines = 1,
                )
            }
        }

        if (model.hasData) {
            ClashDivider()
            val readyHelpers = model.allHelperStatuses.count { it is AllHelperStatus.Ready }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CommandMetricItem(
                    label = stringResource(R.string.stat_builders),
                    value = "${model.buildersBusy}/${model.buildersTotal}" + if (model.goblinWorking) "+1" else "",
                    accentColor = if (model.idleBuildersCount > 0) {
                        if (palette.isDark) ClashGoldBright else ClashGold
                    } else palette.textPrimary,
                    assetName = GameIds.BUILDERS_HUT.toString(),
                    fallbackRes = R.drawable.ic_cat_building,
                    onClick = { onSelectFilter(DashboardFilter.HOME) },
                    modifier = Modifier.weight(1f),
                )
                if (model.hasBuilderBase) {
                    VerticalHairline()
                    CommandMetricItem(
                        label = stringResource(R.string.stat_bb),
                        value = "${model.bbBuildersBusy}/${model.bbBuildersTotal}",
                        accentColor = palette.textPrimary,
                        assetName = GameIds.BUILDER_HALL.toString(),
                        fallbackRes = R.drawable.ic_cat_building,
                        onClick = { onSelectFilter(DashboardFilter.BB) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (model.allHelperStatuses.isNotEmpty()) {
                    VerticalHairline()
                    CommandMetricItem(
                        label = stringResource(R.string.stat_helpers),
                        value = "$readyHelpers/${model.allHelperStatuses.size}",
                        accentColor = if (readyHelpers > 0) {
                            if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        } else palette.textPrimary,
                        assetName = "apprentice",
                        fallbackRes = R.drawable.ic_user,
                        onClick = { onSelectFilter(DashboardFilter.HELPERS) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // 2. Onboarding instructions (when empty)
    if (!model.hasData) {
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.quickstart_title),
                accentColor = ClashGold,
                assetName = GameIds.TOWN_HALL.toString(),
                fallbackIconRes = R.drawable.ic_cat_building,
            )
            Text(stringResource(R.string.main_instructions), style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(
                stringResource(R.string.quickstart_share_tip),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
    }

    // 3. Inline error banner ONLY when last sync failed
    val last = log.lastResult
    if (last?.ok == false) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ClashCrimson.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            MicroPill(
                text = stringResource(R.string.sync_failed),
                bgColor = ClashCrimson,
                textColor = Color.White,
                iconRes = R.drawable.ic_warning,
            )
            Text(
                text = SyncRunner.plainText(last.message),
                style = MaterialTheme.typography.bodySmall,
                color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (!model.hasData) return

    // 4. Compact Single-Strip Priority Alert Banner (only shown when action needed)
    val alerts = remember(model, online, now, strings, eventsMeta?.goldPass?.endTime) {
        PriorityAlerts.evaluate(
            model = model,
            online = online,
            now = now,
            strings = strings,
            goldPassEndTime = eventsMeta?.goldPass?.endTime,
        ).take(2)
    }
    if (alerts.isNotEmpty()) {
        CompactPriorityStrip(
            alerts = alerts,
            onClickAlert = { alert ->
                when (alert.target) {
                    AlertTarget.WAR, AlertTarget.RAID -> onOpenWarTab()
                    AlertTarget.BUILDERS, AlertTarget.LAB, AlertTarget.PET -> onSelectFilter(DashboardFilter.HOME)
                    AlertTarget.HELPERS -> onSelectFilter(DashboardFilter.HELPERS)
                }
            },
        )
    }

    EventCycleStrip(
        now = now,
        eventsMeta = eventsMeta,
        raid = online?.raid,
        strings = strings,
        onOpenSheet = { showEventsCalendar = true },
    )

    if (showEventsCalendar) {
        EventsCalendarDialog(
            now = now,
            eventsMeta = eventsMeta,
            raid = online?.raid,
            strings = strings,
            onDismiss = { showEventsCalendar = false },
        )
    }

    // 5. Segmented Navigation (Home Village / Builder Base / Helpers)
    val filterItems = buildList {
        add(SegmentedTabItem(DashboardFilter.HOME, stringResource(R.string.filter_home), R.drawable.ic_coc_nav_village, ArmyCatalog.townHallIcon(state.export?.townHallLevel)))
        if (model.hasBuilderBase) {
            add(SegmentedTabItem(DashboardFilter.BB, stringResource(R.string.filter_bb), R.drawable.ic_cat_building, GameIds.BUILDER_HALL.toString()))
        }
        if (model.allHelperStatuses.isNotEmpty()) {
            add(SegmentedTabItem(DashboardFilter.HELPERS, stringResource(R.string.filter_helpers), R.drawable.ic_user, ArmyCatalog.ICON_HELPER_HUT))
        }
    }
    val activeFilter = if (filterItems.any { it.value == filter }) filter else DashboardFilter.HOME
    if (filterItems.size > 1) {
        SegmentedIconPillBar(
            items = filterItems,
            selected = activeFilter,
            onSelect = onSelectFilter,
        )
    }

    // 6. Single-line Quick Boost strip (on HOME or BB)
    if (activeFilter == DashboardFilter.HOME || activeFilter == DashboardFilter.BB) {
        val pillsToShow = buildList {
            if (activeFilter == DashboardFilter.HOME) {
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
            }
            if (activeFilter == DashboardFilter.BB && model.hasClockTower) {
                add(Triple(model.clockTower, stringResource(R.string.boosts_clock_tower), "clock_tower" to R.drawable.ic_clock_tower))
            }
        }
        if (pillsToShow.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(pillsToShow) { (pill, label, assetPair) ->
                    QuickBoostPill(pill, label, assetPair.first, assetPair.second, onBoostTap)
                }
            }
        }
    }

    // 7. Focused Tab Content
    when (activeFilter) {
        DashboardFilter.HOME -> {
            ClashCard {
                SectionHeaderRow(
                    title = "${model.buildersLabel}${if (model.goblinWorking) strings.goblinPlus else ""}",
                    accentColor = ClashGold,
                    assetName = GameIds.BUILDERS_HUT.toString(),
                    fallbackIconRes = R.drawable.ic_cat_building,
                    badgeText = if (model.idleBuildersCount > 0) strings.freeBadge(model.idleBuildersCount) else null,
                    badgeColor = ClashAmberWarn,
                )
                val rows = model.builderRows.ifEmpty {
                    listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDERS_HUT, strings))
                }
                rows.forEachIndexed { idx, row ->
                    UpgradeJobRow(row = row, accentColor = ClashGold)
                    if (idx < rows.lastIndex) ClashDivider()
                }
            }

            if (model.hasLaboratory || model.hasPetHouse) {
                ClashCard {
                    if (model.hasLaboratory) {
                        SectionHeaderRow(
                            title = strings.labSection,
                            accentColor = ClashElixir,
                            assetName = GameIds.LABORATORY.toString(),
                            fallbackIconRes = R.drawable.ic_cat_spell,
                        )
                        model.labRows.forEachIndexed { idx, row ->
                            UpgradeJobRow(row = row, accentColor = ClashElixir)
                            if (idx < model.labRows.lastIndex) ClashDivider()
                        }
                    }
                    if (model.hasLaboratory && model.hasPetHouse) {
                        ClashDivider()
                    }
                    if (model.hasPetHouse) {
                        SectionHeaderRow(
                            title = strings.petsSection,
                            accentColor = ClashPetTeal,
                            assetName = GameIds.PET_HOUSE.toString(),
                            fallbackIconRes = R.drawable.ic_cat_pet,
                        )
                        UpgradeJobRow(row = model.petRow, accentColor = ClashPetTeal)
                    }
                }
            }
        }

        DashboardFilter.BB -> {
            val bhNote = state.export?.clockTowerCooldownRemaining
                ?.takeIf { model.hasClockTower && it > 0L }
                ?.let { sec ->
                    stringResource(R.string.clock_tower_cd, strings.formatRemaining(sec))
                }
            ClashCard {
                SectionHeaderRow(
                    title = model.bbBuildersLabel,
                    accentColor = ClashBbTop,
                    assetName = GameIds.BUILDER_HALL.toString(),
                    fallbackIconRes = R.drawable.ic_cat_building,
                    badgeText = bhNote,
                    badgeColor = ClashRoyalBlue,
                )
                val bbRows = model.bbBuilderRows.ifEmpty {
                    listOf(WidgetModelBuilder.idleRow(strings.buildersSummaryName, GameIds.BUILDER_HALL, strings))
                }
                bbRows.forEachIndexed { idx, row ->
                    UpgradeJobRow(row = row, accentColor = ClashBbTop)
                    if (idx < bbRows.lastIndex) ClashDivider()
                }
            }

            if (model.hasStarLaboratory) {
                ClashCard {
                    SectionHeaderRow(
                        title = strings.starLabSection,
                        accentColor = ClashElixir,
                        assetName = GameIds.STAR_LABORATORY.toString(),
                        fallbackIconRes = R.drawable.ic_cat_troop,
                    )
                    UpgradeJobRow(row = model.bbLabRow, accentColor = ClashElixir)
                }
            }
        }

        DashboardFilter.HELPERS -> {
            if (model.allHelperStatuses.isNotEmpty()) {
                val calNow = TimeCalibration.effectiveNow(now, state.timeOffsetSec)
                ClashCard {
                    val readyCount = model.allHelperStatuses.count { it is AllHelperStatus.Ready }
                    SectionHeaderRow(
                        title = stringResource(R.string.helpers_overview_title, model.allHelperStatuses.size, 4),
                        accentColor = ClashEmerald,
                        assetName = "apprentice",
                        fallbackIconRes = R.drawable.ic_cat_troop,
                        badgeText = if (readyCount > 0) stringResource(R.string.helpers_ready_badge, readyCount) else null,
                        badgeColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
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
    }
}

@Composable
private fun CommandMetricItem(
    label: String,
    value: String,
    accentColor: Color,
    assetName: String? = null,
    @DrawableRes fallbackRes: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (assetName != null && fallbackRes != null) {
                AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 16.dp)
            } else if (fallbackRes != null) {
                Icon(
                    painter = painterResource(fallbackRes),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .width(0.75.dp)
            .height(26.dp)
            .background(ClashTheme.colors.cardBorder),
    )
}

@Composable
private fun CompactPriorityStrip(
    alerts: List<PriorityAlert>,
    onClickAlert: (PriorityAlert) -> Unit,
) {
    val palette = ClashTheme.colors
    val topSeverity = alerts.first().severity
    val stripColor = when (topSeverity) {
        AlertSeverity.CRITICAL -> ClashCrimson
        AlertSeverity.WARNING -> ClashAmberWarn
        AlertSeverity.READY -> ClashEmerald
        AlertSeverity.INFO -> ClashRoyalBlue
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(stripColor.copy(alpha = if (palette.isDark) 0.13f else 0.09f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        alerts.forEachIndexed { idx, alert ->
            val (accent, textColor) = when (alert.severity) {
                AlertSeverity.CRITICAL -> ClashCrimson to (if (palette.isDark) ClashCrimsonBright else ClashCrimson)
                AlertSeverity.WARNING -> ClashAmberWarn to (if (palette.isDark) ClashGoldBright else ClashGold)
                AlertSeverity.READY -> ClashEmerald to (if (palette.isDark) ClashEmeraldBright else ClashEmerald)
                AlertSeverity.INFO -> ClashRoyalBlue to (if (palette.isDark) Color(0xFF7AB1EC) else ClashRoyalBlue)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickAlert(alert) }
                    .padding(vertical = 7.dp),
            ) {
                val (alertIconRes, alertAsset) = when (alert.target) {
                    AlertTarget.WAR -> R.drawable.ic_sword to ArmyCatalog.ICON_CLAN_WAR
                    AlertTarget.RAID -> R.drawable.ic_sword to ArmyCatalog.ICON_RAID_ATTACK
                    AlertTarget.BUILDERS -> (if (alert.severity == AlertSeverity.CRITICAL) R.drawable.ic_warning else R.drawable.ic_cat_building) to GameIds.BUILDERS_HUT.toString()
                    AlertTarget.LAB -> R.drawable.ic_cat_spell to GameIds.LABORATORY.toString()
                    AlertTarget.PET -> R.drawable.ic_cat_pet to GameIds.PET_HOUSE.toString()
                    AlertTarget.HELPERS -> R.drawable.ic_check to "apprentice"
                }
                MicroPill(
                    text = alert.shortChipText,
                    bgColor = accent,
                    textColor = Color.White,
                    iconRes = alertIconRes,
                    assetName = alertAsset,
                )
                Text(
                    text = "${alert.headline} · ${alert.detail}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (idx < alerts.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(stripColor.copy(alpha = 0.22f)),
                )
            }
        }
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
    val palette = ClashTheme.colors
    val active = pill.active
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        active && palette.isDark -> ClashGoldBright
        active -> ClashGold
        else -> palette.cardBg
    }
    val txtColor = when {
        active && palette.isDark -> Color(0xFF141814)
        active -> Color.White
        else -> palette.textPrimary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .then(if (!active) Modifier.border(0.75.dp, palette.cardBorder, shape) else Modifier)
            .clickable { onBoostTap(WidgetActions.ADD_BOOST, pill.type) }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 18.dp)
        Text(
            text = if (pill.secondsLeft != null) "$label · ${pill.text}" else label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = txtColor,
            maxLines = 1,
        )
        if (pill.canUndo) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x45000000))
                    .clickable { onBoostTap(WidgetActions.UNDO_BOOST, pill.type) }
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text("−", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = txtColor)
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
    val palette = ClashTheme.colors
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
        is AllHelperStatus.Ready -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        is AllHelperStatus.Working -> if (palette.isDark) ClashGoldBright else ClashGold
        is AllHelperStatus.Cooldown -> palette.textSecondary
    }
    val tileBg = when (h) {
        is AllHelperStatus.Ready -> ClashEmerald.copy(alpha = if (palette.isDark) 0.14f else 0.09f)
        else -> palette.cardInnerBg
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tileBg)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssetArtworkIcon(assetName = assetName, fallbackRes = fallbackRes, size = 32.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = strings.helperName(h.kind),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.player_lv_fmt, h.level),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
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
    onSelectAccount: (String) -> Unit,
    onConfigure: (Int) -> Unit,
    onRefreshAll: () -> Unit,
) {
    val palette = ClashTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    var previewTheme by remember { mutableStateOf(WidgetThemeStyle.CLASSIC_WOOD) }

    val activePreviewModel = remember(allModels, accounts.current, fallbackModel) {
        allModels.firstOrNull { it.accountTag == accounts.current }
            ?: allModels.firstOrNull()
            ?: fallbackModel
    }

    // 1. Live Interactive Widget Visual Preview
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.widget_preview_card_title),
            accentColor = ClashGold,
            assetName = GameIds.TOWN_HALL.toString(),
            fallbackIconRes = R.drawable.ic_cat_building,
        )
        SegmentedIconPillBar(
            items = listOf(
                SegmentedTabItem(WidgetThemeStyle.CLASSIC_WOOD, stringResource(R.string.theme_classic_wood), R.drawable.ic_coc_nav_widgets),
                SegmentedTabItem(WidgetThemeStyle.DARK_SLATE, stringResource(R.string.theme_dark_slate), R.drawable.ic_coc_nav_widgets),
                SegmentedTabItem(WidgetThemeStyle.COMPACT_TOP3, stringResource(R.string.theme_compact_top3), R.drawable.ic_coc_nav_widgets),
            ),
            selected = previewTheme,
            onSelect = { previewTheme = it },
        )
        VisualWidgetPreviewCard(
            model = activePreviewModel,
            themeStyle = previewTheme,
            countdownStyle = settings.countdownStyle,
            availableAccountsCount = accounts.byTag.size,
            previewModels = allModels,
            onSelectPreviewAccount = onSelectAccount,
            online = accounts.current?.let { accounts.byTag[it]?.online },
            onlineByTag = accounts.byTag.mapValues { it.value.online },
        )
        Text(
            text = stringResource(R.string.widget_preview_hint),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }

    // 2. Placed Widget Instances
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.widget_title),
            accentColor = ClashEmerald,
            assetName = GameIds.BUILDERS_HUT.toString(),
            fallbackIconRes = R.drawable.ic_cat_building,
            badgeText = "${widgetIdsList.size}",
            badgeColor = if (widgetIdsList.isEmpty()) ClashAmberWarn else {
                if (palette.isDark) ClashEmeraldBright else ClashEmerald
            },
        )
        if (widgetIdsList.isEmpty()) {
            Text(stringResource(R.string.widgets_placed_none), style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(
                stringResource(R.string.widgets_add_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            Text(stringResource(R.string.widgets_placed_count, widgetIdsList.size), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            widgetIdsList.forEachIndexed { idx, wid ->
                val cfg = widgetConfigs.configFor(wid)
                val acctSummary = when {
                    cfg.isAllAccounts -> if (accounts.byTag.size > 1) {
                        stringResource(R.string.widget_acct_all, accounts.byTag.size)
                    } else stringResource(R.string.widget_acct_all_single)
                    else -> cfg.resolvedTags(accounts).joinToString(" · ") { tag ->
                        accounts.displayLabel(tag, tag, strings)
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
                        .padding(vertical = 4.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.widget_item_title, idx + 1),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                        )
                        Text(
                            "$acctSummary · $themeLbl",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ClashButton(onClick = { onConfigure(wid) }, tone = ClashButtonTone.OAK, compact = true) {
                        Icon(painterResource(R.drawable.ic_tune), contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_configure))
                    }
                }
                if (idx < widgetIdsList.lastIndex) ClashDivider()
            }
        }

        ClashButton(onClick = onRefreshAll, tone = ClashButtonTone.GOLD, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_sync), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.btn_refresh_widget))
        }
        if (!WidgetAlarm.canScheduleExact(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ClashButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:${context.packageName}")),
                        )
                    }
                },
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(R.drawable.ic_bell), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.btn_allow_exact_alarms))
            }
        }
    }
}
