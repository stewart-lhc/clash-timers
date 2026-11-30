package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.WidgetConfig
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetListMode
import com.kuswa.clashtimer.core.WidgetThemeStyle
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import kotlinx.coroutines.launch

/**
 * Configures a single placed widget instance (#appWidgetId): account binding, visual theme,
 * and Fixed vs Scrollable list mode. Supports both initial placement and reconfiguration.
 */
class WidgetConfigActivity : ComponentActivity() {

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
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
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
    val scope = rememberCoroutineScope()
    val accounts by repo.accounts.collectAsState(Accounts())
    val configs by repo.widgetConfigs.collectAsState(WidgetConfigs())
    val storedConfig = configs.configFor(widgetId)

    var selectedAccount by remember(storedConfig) { mutableStateOf(storedConfig.accountTag) }
    var selectedTheme by remember(storedConfig) { mutableStateOf(storedConfig.themeStyle) }
    var selectedMode by remember(storedConfig) { mutableStateOf(storedConfig.listMode) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Configure Widget #$widgetId", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Text("Bound village account", fontWeight = FontWeight.Bold)
        AccountOptionRow(
            label = "Follow latest synced account (Auto)",
            selected = selectedAccount == null,
            onClick = { selectedAccount = null },
        )
        accounts.all.forEach { (tag, appState) ->
            val th = appState.export?.townHallLevel?.let { "TH$it · " } ?: ""
            val customName = accounts.displayNames[tag]?.let { "$it · " } ?: ""
            AccountOptionRow(
                label = "$customName$th$tag",
                selected = selectedAccount == tag,
                onClick = { selectedAccount = tag },
            )
        }

        Text("Widget style", fontWeight = FontWeight.Bold)
        for ((theme, label) in listOf(
            WidgetThemeStyle.CLASSIC_WOOD to "Classic Clash Wood (Default)",
            WidgetThemeStyle.DARK_SLATE to "Dark Obsidian Slate",
            WidgetThemeStyle.COMPACT_TOP3 to "Compact Top 3 Soonest",
        )) {
            AccountOptionRow(
                label = label,
                selected = selectedTheme == theme,
                onClick = { selectedTheme = theme },
            )
        }

        Text("List mode", fontWeight = FontWeight.Bold)
        for ((mode, label) in listOf(
            WidgetListMode.FIXED to "Fixed layout (compact summary on small sizes)",
            WidgetListMode.SCROLLABLE to "Scrollable list (ideal for small launcher cells)",
        )) {
            AccountOptionRow(
                label = label,
                selected = selectedMode == mode,
                onClick = { selectedMode = mode },
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val cfg = WidgetConfig(
                        widgetId = widgetId,
                        accountTag = selectedAccount,
                        themeStyle = selectedTheme,
                        listMode = selectedMode,
                    )
                    scope.launch {
                        repo.updateWidgetConfigs { it.withConfig(cfg) }
                        WidgetUpdater.updateWidget(context, widgetId, "config")
                        onSaved()
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun AccountOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}
