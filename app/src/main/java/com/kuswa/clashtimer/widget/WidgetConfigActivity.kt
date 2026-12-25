package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetListMode
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.ui.ClashButton
import com.kuswa.clashtimer.ui.ClashButtonTone
import com.kuswa.clashtimer.ui.ClashCanvasBackdrop
import com.kuswa.clashtimer.ui.ClashCard
import com.kuswa.clashtimer.ui.ClashCheckboxTile
import com.kuswa.clashtimer.ui.ClashIconButton
import com.kuswa.clashtimer.ui.ClashIconButtonStyle
import com.kuswa.clashtimer.ui.ClashOutlinedText
import com.kuswa.clashtimer.ui.ClashRadioTile
import com.kuswa.clashtimer.ui.SectionHeaderRow
import com.kuswa.clashtimer.ui.SegmentedIconPillBar
import com.kuswa.clashtimer.ui.SegmentedTabItem
import com.kuswa.clashtimer.ui.VisualWidgetPreviewCard
import com.kuswa.clashtimer.ui.theme.ClashDisplayFont
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashGoldDeep
import com.kuswa.clashtimer.ui.theme.ClashInkDark
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import kotlinx.coroutines.launch

/**
 * Configures a placed widget instance: multi-account selection and visual theme,
 * always unified on scrollable dual-village display with a live preview.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ClashTimerTheme {
                val palette = ClashTheme.colors
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = palette.canvasTop,
                    topBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(palette.dockTop, palette.dockBottom)))
                                .statusBarsPadding(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                            ) {
                                ClashIconButton(
                                    iconRes = R.drawable.ic_back,
                                    contentDescription = stringResource(R.string.btn_cancel),
                                    onClick = { finish() },
                                    style = ClashIconButtonStyle.TONAL,
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                    onDarkBar = true,
                                )
                                Text(
                                    text = stringResource(R.string.config_title),
                                    color = Color(0xFFF7F1E6),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.85.dp)
                                    .background(palette.dockRail.copy(alpha = 0.55f)),
                            )
                        }
                    },
                ) { padding ->
                    ClashCanvasBackdrop(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .navigationBarsPadding(),
                    ) {
                        WidgetConfigScreen(
                            widgetId = appWidgetId,
                            onSaved = {
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                                )
                                finish()
                            },
                            onCancel = { finish() },
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context, widgetId: Int): Intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }
}

@Composable
private fun WidgetConfigScreen(
    widgetId: Int,
    modifier: Modifier = Modifier,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { StateRepository(context) }
    val times = remember { Times.get(context) }
    val scope = rememberCoroutineScope()
    val accounts by repo.accounts.collectAsState(Accounts())
    val settings by repo.settings.collectAsState(AppSettings())
    val userItems by repo.userItems.collectAsState(UserItems())
    val configs by repo.widgetConfigs.collectAsState(WidgetConfigs())
    val storedConfig = configs.configFor(widgetId)

    var useAllAccounts by remember(storedConfig) { mutableStateOf(storedConfig.isAllAccounts) }
    var selectedTags by remember(storedConfig) {
        val initial = when {
            storedConfig.accountTags.isNotEmpty() -> storedConfig.accountTags.toSet()
            storedConfig.accountTag != null -> setOf(storedConfig.accountTag)
            else -> emptySet()
        }
        mutableStateOf(initial)
    }
    var selectedTheme by remember(storedConfig) { mutableStateOf(storedConfig.themeStyle) }

    val strings = remember(context) { LocaleController.coreStrings(context) }
    val names = remember(userItems, context) { Names.get(context, LocaleController.resolvedLanguage(context)).withUser(userItems.names) }

    val tagsToPreview = if (useAllAccounts) {
        accounts.orderedTags
    } else {
        accounts.orderedTags.filter { it in selectedTags }.ifEmpty { accounts.orderedTags }
    }
    var manualPreviewTag by remember { mutableStateOf<String?>(null) }
    val activePreviewTag = remember(accounts, storedConfig, tagsToPreview, manualPreviewTag) {
        manualPreviewTag?.takeIf { it in tagsToPreview }
            ?: storedConfig.activeAccountTag?.takeIf { it in tagsToPreview }
            ?: accounts.current?.takeIf { it in tagsToPreview }
            ?: tagsToPreview.firstOrNull()
    }
    val now = remember { System.currentTimeMillis() / 1000 }
    val previewModels = remember(accounts, settings, tagsToPreview, names, strings, now) {
        tagsToPreview.mapNotNull { tag ->
            val targetState = accounts.byTag[tag] ?: return@mapNotNull null
            val effSettings = settings.copy(
                playerName = accounts.displayLabel(tag, settings.displayName(strings), strings),
                villageScope = VillageScope.MIXED,
                liveCountdown = true,
            )
            WidgetModelBuilder.build(targetState, effSettings, names, times, now, strings = strings)
        }
    }
    val previewModel = remember(previewModels, activePreviewTag, accounts, settings, names, strings, now) {
        previewModels.firstOrNull { it.accountTag == activePreviewTag }
            ?: previewModels.firstOrNull()
            ?: WidgetModelBuilder.build(
                accounts.unsynced,
                settings.copy(playerName = settings.displayName(strings), villageScope = VillageScope.MIXED, liveCountdown = true),
                names,
                times,
                now,
                strings = strings,
            )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.config_live_preview),
                accentColor = ClashGold,
                assetName = GameIds.TOWN_HALL.toString(),
                fallbackIconRes = R.drawable.ic_cat_building,
            )
            VisualWidgetPreviewCard(
                model = previewModel,
                themeStyle = selectedTheme,
                countdownStyle = settings.countdownStyle,
                availableAccountsCount = tagsToPreview.size,
                previewModels = previewModels,
                onSelectPreviewAccount = { manualPreviewTag = it },
            )
        }

        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.config_accounts_title),
                accentColor = ClashEmerald,
                assetName = "apprentice",
                fallbackIconRes = R.drawable.ic_cat_troop,
            )
            ClashRadioTile(
                label = stringResource(R.string.config_accounts_all),
                selected = useAllAccounts,
                onClick = { useAllAccounts = true },
                leadingIconRes = R.drawable.ic_globe,
            )
            accounts.orderedTags.forEach { tag ->
                val appState = accounts.byTag[tag] ?: return@forEach
                val th = appState.export?.townHallLevel?.let { "${strings.thShort(it)} · " } ?: ""
                val display = accounts.displayLabel(tag, settings.displayName(strings), strings)
                val updated = appState.export?.timestamp?.let { " · ${WidgetRenderer.formatUpdateClock(it)}" } ?: ""
                val checked = !useAllAccounts && tag in selectedTags
                ClashCheckboxTile(
                    label = display,
                    subtitle = "$th$tag$updated",
                    checked = checked,
                    onToggle = {
                        val next = if (useAllAccounts) {
                            setOf(tag)
                        } else if (tag in selectedTags) {
                            selectedTags - tag
                        } else {
                            selectedTags + tag
                        }
                        if (next.isEmpty()) {
                            useAllAccounts = true
                            selectedTags = emptySet()
                        } else {
                            useAllAccounts = false
                            selectedTags = next
                        }
                    },
                )
            }
        }

        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.config_theme_title),
                accentColor = ClashGold,
                fallbackIconRes = R.drawable.ic_coc_nav_widgets,
            )
            SegmentedIconPillBar(
                items = listOf(
                    SegmentedTabItem(WidgetThemeStyle.CLASSIC_WOOD, stringResource(R.string.theme_classic_wood), R.drawable.ic_cat_building),
                    SegmentedTabItem(WidgetThemeStyle.DARK_SLATE, stringResource(R.string.theme_dark_slate), R.drawable.ic_shield),
                    SegmentedTabItem(WidgetThemeStyle.COMPACT_TOP3, stringResource(R.string.theme_compact_top3), R.drawable.ic_star_filled),
                ),
                selected = selectedTheme,
                onSelect = { selectedTheme = it },
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ClashButton(onClick = onCancel, tone = ClashButtonTone.OAK, modifier = Modifier.weight(1f)) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.btn_cancel))
            }
            ClashButton(
                onClick = {
                    val chosenTags = if (useAllAccounts) emptyList() else accounts.orderedTags.filter { it in selectedTags }
                    val nextActive = storedConfig.activeAccountTag?.takeIf { chosenTags.isEmpty() || it in chosenTags }
                    val cfg = WidgetConfig(
                        widgetId = widgetId,
                        accountTag = null,
                        accountTags = chosenTags,
                        activeAccountTag = nextActive,
                        themeStyle = selectedTheme,
                        listMode = WidgetListMode.SCROLLABLE,
                        villageScope = VillageScope.MIXED,
                    )
                    scope.launch {
                        repo.updateWidgetConfigs { it.withConfig(cfg) }
                        WidgetUpdater.updateWidget(context, widgetId, "config")
                        onSaved()
                    }
                },
                tone = ClashButtonTone.GOLD,
                modifier = Modifier.weight(1f),
            ) {
                Icon(painterResource(R.drawable.ic_check_mono), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.btn_save_refresh))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
