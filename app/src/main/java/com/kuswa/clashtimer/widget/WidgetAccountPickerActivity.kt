package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.VillageScope
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.WidgetModelBuilder
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.data.Times
import com.kuswa.clashtimer.ui.MicroPill
import com.kuswa.clashtimer.ui.theme.ClashBbTop
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashOakDeep
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import kotlinx.coroutines.launch

/**
 * Floating translucent dropdown picker launched when the user taps the top account title (`▾`)
 * on a multi-account desktop widget. Switches the widget's active account in place and finishes.
 */
class WidgetAccountPickerActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            val context = this
            val repo = remember { StateRepository(context) }
            val times = remember { Times.get(context) }
            val strings = remember { LocaleController.coreStrings(context) }
            val names = remember { Names.get(context, LocaleController.resolvedLanguage(context)) }
            val scope = rememberCoroutineScope()

            val accounts by repo.accounts.collectAsState(Accounts())
            val configs by repo.widgetConfigs.collectAsState(WidgetConfigs())
            val settings by repo.settings.collectAsState(AppSettings())
            val cfg = configs.configFor(widgetId)
            val pool = cfg.resolvedTags(accounts)
            val activeTag = cfg.resolvedActiveTag(accounts)
            val now = remember { System.currentTimeMillis() / 1000 }

            ClashTimerTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { finish() }
                        .padding(horizontal = 24.dp, vertical = 72.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                            ) {},
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 12.dp,
                        border = BorderStroke(1.5.dp, ClashGold.copy(alpha = 0.65f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(R.string.picker_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                MicroPill(
                                    text = "${pool.size}",
                                    bgColor = ClashGold.copy(alpha = 0.16f),
                                    textColor = ClashGold,
                                )
                            }

                            pool.forEach { tag ->
                                val state = accounts.byTag[tag] ?: return@forEach
                                val label = accounts.displayLabel(tag, settings.displayName(strings))
                                val eff = settings.copy(playerName = label, villageScope = VillageScope.MIXED)
                                val model = WidgetModelBuilder.build(state, eff, names, times, now, strings = strings)
                                val selected = tag == activeTag
                                val updateClock = model.exportedAt?.let { WidgetRenderer.formatUpdateClock(it) }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            scope.launch {
                                                repo.updateWidgetConfigs {
                                                    it.withConfig(cfg.copy(activeAccountTag = tag))
                                                }
                                                WidgetUpdater.updateWidget(context, widgetId, "switch")
                                                finish()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            model.townHall?.let { th ->
                                                MicroPill(
                                                    text = strings.thShort(th),
                                                    bgColor = ClashGoldBright,
                                                    textColor = ClashOakDeep,
                                                )
                                            }
                                            if (model.hasBuilderBase) {
                                                model.builderHall?.let { bh ->
                                                    MicroPill(
                                                        text = strings.bhShort(bh),
                                                        bgColor = ClashBbTop,
                                                        textColor = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                        val meta = buildList {
                                            if (label != tag) add(tag)
                                            if (model.idleBuildersCount > 0) {
                                                add(strings.freeBadge(model.idleBuildersCount))
                                            }
                                            if (updateClock != null) {
                                                add(strings.updatedAtLabel(updateClock))
                                            }
                                        }.joinToString(" · ")
                                        if (meta.isNotEmpty()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (selected) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ClashEmerald.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = ClashEmerald,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context, widgetId: Int): Intent =
            Intent(context, WidgetAccountPickerActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
