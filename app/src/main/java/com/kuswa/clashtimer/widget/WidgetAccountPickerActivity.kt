package com.kuswa.clashtimer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.kuswa.clashtimer.ui.ClashOutlinedText
import com.kuswa.clashtimer.ui.MicroPill
import com.kuswa.clashtimer.ui.theme.ClashBbTop
import com.kuswa.clashtimer.ui.theme.ClashDisplayFont
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashOak
import com.kuswa.clashtimer.ui.theme.ClashOakDeep
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.ui.theme.ClashTimerTheme
import com.kuswa.clashtimer.ui.theme.ClashWoodBottom
import com.kuswa.clashtimer.ui.theme.ClashWoodTop
import kotlinx.coroutines.launch

/**
 * Floating translucent account picker dialog (fallback launcher / deep-link helper).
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
                val palette = ClashTheme.colors
                val shape = RoundedCornerShape(22.dp)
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
                    Column(
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth()
                            .clip(shape)
                            .background(palette.cardBg)
                            .border(2.dp, palette.heroBorder, shape)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                            ) {},
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(ClashWoodTop, ClashOak, ClashWoodBottom)))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            ClashOutlinedText(
                                text = androidx.compose.ui.res.stringResource(R.string.picker_title),
                                color = ClashGoldBright,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = ClashDisplayFont,
                                    fontSize = 18.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            MicroPill(
                                text = "${pool.size}",
                                bgColor = ClashGoldBright,
                                textColor = ClashOakDeep,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(palette.dockRail),
                        )
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pool.forEach { tag ->
                                val state = accounts.byTag[tag] ?: return@forEach
                                val label = accounts.displayLabel(tag, settings.displayName(strings), strings)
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
                                            if (selected) {
                                                if (palette.isDark) Color(0xFF3A2918) else Color(0xFFFFF1CE)
                                            } else palette.cardInnerBg,
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) ClashGold else palette.slotBorder,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            scope.launch {
                                                repo.updateWidgetConfigs {
                                                    it.withConfig(cfg.withActiveAccount(tag, pool))
                                                }
                                                WidgetUpdater.updateWidget(context, widgetId, "switch")
                                                finish()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary,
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
                                            add(tag)
                                            if (model.idleBuildersCount > 0) {
                                                add(strings.freeBadge(model.idleBuildersCount))
                                            }
                                            if (updateClock != null) {
                                                add(strings.updatedAtLabel(updateClock))
                                            }
                                        }.joinToString(" · ")
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (selected) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ClashEmerald.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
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
