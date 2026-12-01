package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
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
import com.kuswa.clashtimer.ui.ClashCard
import com.kuswa.clashtimer.ui.SectionHeaderRow
import com.kuswa.clashtimer.ui.SegmentedPillBar
import com.kuswa.clashtimer.ui.VisualWidgetPreviewCard
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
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

    @OptIn(ExperimentalMaterial3Api::class)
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

        enableEdgeToEdge()
        setContent {
            ClashTimerTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    stringResource(R.string.config_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                    },
                ) { padding ->
                    WidgetConfigScreen(
                        widgetId = appWidgetId,
                        modifier = Modifier.padding(padding),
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
    val zh = strings.isChinese
    val names = remember(userItems, context) { Names.get(context, LocaleController.resolvedLanguage(context)).withUser(userItems.names) }

    val tagsToPreview = if (useAllAccounts) {
        accounts.orderedTags
    } else {
        accounts.orderedTags.filter { it in selectedTags }.ifEmpty { accounts.orderedTags }
    }
    val activePreviewTag = remember(accounts, storedConfig, tagsToPreview) {
        storedConfig.activeAccountTag?.takeIf { it in tagsToPreview }
            ?: accounts.current?.takeIf { it in tagsToPreview }
            ?: tagsToPreview.firstOrNull()
    }
    val previewModel = remember(accounts, settings, activePreviewTag, names, strings) {
        val targetState = activePreviewTag?.let(accounts.byTag::get) ?: accounts.unsynced
        val effSettings = settings.copy(
            playerName = if (activePreviewTag != null) accounts.displayLabel(activePreviewTag, settings.displayName(strings))
            else settings.displayName(strings),
            villageScope = VillageScope.MIXED,
            liveCountdown = true,
        )
        WidgetModelBuilder.build(targetState, effSettings, names, times, System.currentTimeMillis() / 1000, strings = strings)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.config_live_preview),
                accentColor = ClashGold,
            )
            VisualWidgetPreviewCard(
                model = previewModel,
                themeStyle = selectedTheme,
                countdownStyle = settings.countdownStyle,
                zh = zh,
                availableAccountsCount = tagsToPreview.size,
            )
        }

        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.config_accounts_title),
                accentColor = ClashEmerald,
            )
            OptionCardRow(
                label = stringResource(R.string.config_accounts_all),
                selected = useAllAccounts,
                onClick = { useAllAccounts = true },
            )
            accounts.orderedTags.forEach { tag ->
                val appState = accounts.byTag[tag] ?: return@forEach
                val th = appState.export?.townHallLevel?.let { "${strings.thShort(it)} · " } ?: ""
                val display = accounts.displayLabel(tag, settings.displayName(strings))
                val updated = appState.export?.timestamp?.let { " · ${WidgetRenderer.formatUpdateClock(it)}" } ?: ""
                val checked = !useAllAccounts && tag in selectedTags
                CheckCardRow(
                    label = if (display == tag) "$th$tag$updated" else "$display · $th$tag$updated",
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
            )
            SegmentedPillBar(
                items = listOf(
                    WidgetThemeStyle.CLASSIC_WOOD to stringResource(R.string.theme_classic_wood),
                    WidgetThemeStyle.DARK_SLATE to stringResource(R.string.theme_dark_slate),
                    WidgetThemeStyle.COMPACT_TOP3 to stringResource(R.string.theme_compact_top3),
                ),
                selected = selectedTheme,
                onSelect = { selectedTheme = it },
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.btn_cancel))
            }
            Button(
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
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.btn_save_refresh))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun OptionCardRow(label: String, selected: Boolean, onClick: () -> Unit) {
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
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun CheckCardRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = 1.dp,
                color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 6.dp))
    }
}
