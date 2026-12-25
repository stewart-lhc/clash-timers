package com.kuswa.clashtimer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AccountChronicle
import com.kuswa.clashtimer.core.ChronicleSnapshot
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun VillageChronicleCard(
    chronicle: AccountChronicle?,
    currentExport: VillageExport?,
    strings: CoreStrings,
    onRecordTodayNow: (() -> Unit)? = null,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val goldColor = if (palette.isDark) ClashGoldBright else ClashGold
    val emeraldColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald

    val todayKey = remember(currentExport) {
        AccountChronicle.dayKeyOf(System.currentTimeMillis() / 1000)
    }
    val hasToday = chronicle?.snapshots?.any { it.dayKey == todayKey } == true

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.chronicle_title),
            accentColor = goldColor,
            assetName = ArmyCatalog.ICON_GOLD_PASS,
            fallbackIconRes = R.drawable.ic_chart,
            badgeText = chronicle?.let {
                if (it.snapshots.isNotEmpty()) "${it.snapshots.size}d" else null
            },
            badgeColor = goldColor,
            trailing = if (currentExport != null && !hasToday && onRecordTodayNow != null) {
                {
                    ClashIconButton(
                        iconRes = R.drawable.ic_check_mono,
                        contentDescription = stringResource(R.string.chronicle_record_now),
                        onClick = onRecordTodayNow,
                        style = ClashIconButtonStyle.ACCENT,
                        size = 34.dp,
                        iconSize = 16.dp,
                    )
                }
            } else null,
        )

        if (chronicle == null || chronicle.snapshots.isEmpty()) {
            Text(
                text = stringResource(R.string.chronicle_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        val summary = remember(chronicle) { chronicle.summarize() }

        // 4-Tile KPI Grid
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = stringResource(R.string.chronicle_streak),
                value = if (zh) "${summary.currentStreakDays} 天 (最高${summary.bestStreakDays})" else "${summary.currentStreakDays}d (Best ${summary.bestStreakDays})",
                iconRes = R.drawable.ic_flame,
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = stringResource(R.string.chronicle_builder_util),
                value = "${summary.avgBuilderUtilPct}%",
                iconRes = R.drawable.ic_clock_mono,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatMiniBox(
                label = stringResource(R.string.chronicle_days_recorded),
                value = "${summary.totalDaysRecorded} (${summary.totalSyncCount} syncs)",
                iconRes = R.drawable.ic_calendar,
                modifier = Modifier.weight(1f),
            )
            StatMiniBox(
                label = stringResource(R.string.chronicle_maxing_delta),
                value = "+${summary.overallDeltaPct}%",
                iconRes = R.drawable.ic_spark,
                modifier = Modifier.weight(1f),
            )
        }

        // Sparkline chart across latest 30 snapshots
        val chartPoints = remember(chronicle.snapshots) {
            chronicle.snapshots.takeLast(30)
        }
        if (chartPoints.isNotEmpty()) {
            ClashDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.chronicle_chart_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
                Text(
                    text = "${chartPoints.first().overallPct}% → ${chartPoints.last().overallPct}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = emeraldColor,
                )
            }
            ChronicleSparkline(
                snapshots = chartPoints,
                lineColor = goldColor,
                dotColor = emeraldColor,
                gridColor = palette.cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = chartPoints.first().dayKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Text(
                    text = chartPoints.last().dayKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        }

        // Town Hall Milestones
        if (chronicle.milestones.isNotEmpty()) {
            ClashDivider()
            Text(
                text = stringResource(R.string.chronicle_milestones_title),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
            )
            chronicle.milestones.sortedByDescending { it.townHallLevel }.forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardInnerBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.townHallIcon(m.townHallLevel),
                        fallbackRes = R.drawable.ic_cat_building,
                        size = 20.dp,
                    )
                    Text(
                        text = strings.thShort(m.townHallLevel),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = goldColor,
                    )
                    Text(
                        text = m.reachedDayKey,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    m.daysAtPreviousTh?.let { days ->
                        MicroPill(
                            text = stringResource(R.string.chronicle_days_prev_th, days),
                            bgColor = goldColor.copy(alpha = 0.14f),
                            textColor = goldColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChronicleSparkline(
    snapshots: List<ChronicleSnapshot>,
    lineColor: Color,
    dotColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || snapshots.isEmpty()) return@Canvas

        // Subtle horizontal baseline & midline
        drawLine(
            color = gridColor.copy(alpha = 0.45f),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1.dp.toPx(),
        )

        val minPct = (snapshots.minOf { it.overallPct } - 3).coerceAtLeast(0)
        val maxPct = (snapshots.maxOf { it.overallPct } + 3).coerceAtMost(100)
        val span = (maxPct - minPct).coerceAtLeast(5).toFloat()

        val pts = if (snapshots.size == 1) {
            val y = h - ((snapshots[0].overallPct - minPct) / span) * h
            listOf(Offset(w * 0.1f, y), Offset(w * 0.9f, y))
        } else {
            snapshots.mapIndexed { idx, snap ->
                val x = (idx.toFloat() / (snapshots.size - 1)) * w
                val y = h - (((snap.overallPct - minPct) / span) * h).coerceIn(4f, h - 4f)
                Offset(x, y)
            }
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x, pts[i].y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, h)
            lineTo(pts.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f)),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        pts.forEachIndexed { idx, p ->
            val r = if (idx == pts.lastIndex) 4.5.dp.toPx() else 2.5.dp.toPx()
            drawCircle(
                color = if (idx == pts.lastIndex) dotColor else lineColor,
                radius = r,
                center = p,
            )
        }
    }
}
