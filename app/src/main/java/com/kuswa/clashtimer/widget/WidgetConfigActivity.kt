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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.kuswa.clashtimer.ui.theme.ClashBbTop
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import kotlinx.coroutines.launch

/**
 * Configures a single placed widget instance (#appWidgetId): account binding, visual theme,
 * village scope, and Fixed vs Scrollable list mode, with a live miniature widget preview.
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
            val zh = LocaleController.isChinese(this)
            ClashTimerTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    if (zh) "配置小部件 #$appWidgetId" else "Configure Widget #$appWidgetId",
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

    var selectedAccount by remember(storedConfig) { mutableStateOf(storedConfig.accountTag) }
    var selectedTheme by remember(storedConfig) { mutableStateOf(storedConfig.themeStyle) }
    var selectedMode by remember(storedConfig) { mutableStateOf(storedConfig.listMode) }
    var selectedScope by remember(storedConfig) { mutableStateOf(storedConfig.villageScope) }
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese
    val names = remember(userItems, zh) { Names.get(context, zh).withUser(userItems.names) }

    val previewModel = remember(accounts, settings, selectedAccount, selectedScope, names, strings) {
        val targetTag = selectedAccount ?: accounts.current
        val targetState = targetTag?.let(accounts.byTag::get) ?: accounts.unsynced
        val effSettings = settings.copy(
            playerName = accounts.displayNameFor(targetTag, settings.displayName(strings)),
            villageScope = selectedScope ?: settings.villageScope,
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
                title = if (zh) "实时预览" else "Live Preview",
                accentColor = ClashGold,
            )
            VisualWidgetPreviewCard(
                model = previewModel,
                themeStyle = selectedTheme,
                countdownStyle = settings.countdownStyle,
                zh = zh,
            )
        }

        ClashCard {
            SectionHeaderRow(
                title = if (zh) "绑定村庄账号" else "Bound village account",
                accentColor = ClashEmerald,
            )
            OptionCardRow(
                label = if (zh) "跟随最近同步的账号（自动）" else "Follow latest synced account (Auto)",
                selected = selectedAccount == null,
                onClick = { selectedAccount = null },
            )
            accounts.all.forEach { (tag, appState) ->
                val th = appState.export?.townHallLevel?.let { if (zh) "${it}本 · " else "TH$it · " } ?: ""
                val customName = accounts.displayNames[tag]?.let { "$it · " } ?: ""
                OptionCardRow(
                    label = "$customName$th$tag",
                    selected = selectedAccount == tag,
                    onClick = { selectedAccount = tag },
                )
            }
        }

        ClashCard {
            SectionHeaderRow(
                title = if (zh) "显示村庄范围" else "Village scope",
                accentColor = ClashBbTop,
            )
            for ((vs, label) in listOf(
                null to (if (zh) "跟随全局设置（默认）" else "Follow global setting (Default)"),
                VillageScope.HOME to (if (zh) "仅家乡" else "Home Village only"),
                VillageScope.BUILDER_BASE to (if (zh) "仅夜世界" else "Builder Base only"),
                VillageScope.MIXED to (if (zh) "双村合并显示" else "Both Villages"),
            )) {
                OptionCardRow(
                    label = label,
                    selected = selectedScope == vs,
                    onClick = { selectedScope = vs },
                )
            }
        }

        ClashCard {
            SectionHeaderRow(
                title = if (zh) "视觉风格与列表模式" else "Theme & List Mode",
                accentColor = ClashGold,
            )
            SegmentedPillBar(
                items = listOf(
                    WidgetThemeStyle.CLASSIC_WOOD to (if (zh) "经典木纹" else "Classic Wood"),
                    WidgetThemeStyle.DARK_SLATE to (if (zh) "深空玄石" else "Obsidian Slate"),
                    WidgetThemeStyle.COMPACT_TOP3 to (if (zh) "紧凑 Top3" else "Top 3"),
                ),
                selected = selectedTheme,
                onSelect = { selectedTheme = it },
            )
            for ((mode, label) in listOf(
                WidgetListMode.FIXED to (if (zh) "固定高度布局" else "Fixed layout (compact summary on small sizes)"),
                WidgetListMode.SCROLLABLE to (if (zh) "可滚动列表（适合极小桌面格子）" else "Scrollable list (ideal for small launcher cells)"),
            )) {
                OptionCardRow(
                    label = label,
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(if (zh) "取消" else "Cancel")
            }
            Button(
                onClick = {
                    val cfg = WidgetConfig(
                        widgetId = widgetId,
                        accountTag = selectedAccount,
                        themeStyle = selectedTheme,
                        listMode = selectedMode,
                        villageScope = selectedScope,
                    )
                    scope.launch {
                        repo.updateWidgetConfigs { it.withConfig(cfg) }
                        WidgetUpdater.updateWidget(context, widgetId, "config")
                        onSaved()
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (zh) "保存并刷新" else "Save")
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
        Text(label, modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
