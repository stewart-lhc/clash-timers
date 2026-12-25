package com.kuswa.clashtimer.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun AboutSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val version = remember { appVersionName(context).removeSuffix("-custom").ifEmpty { "" } }
    var showDiagnostics by remember { mutableStateOf(false) }

    ClashBottomSheet(
        title = stringResource(R.string.about_title),
        subtitle = version.takeIf { it.isNotEmpty() }?.let { "v$it" },
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardInnerBg)
                    .padding(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(brandGold.copy(alpha = if (palette.isDark) 0.16f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_brand_crest),
                        contentDescription = null,
                        tint = brandGold,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                    if (version.isNotEmpty()) {
                        Text(
                            text = "v$version",
                            style = MaterialTheme.typography.labelMedium,
                            color = brandGold,
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.about_offline_v2_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
            Text(
                text = stringResource(R.string.about_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            ClashDivider()
            ClashExpandableRow(
                title = stringResource(R.string.last_crash_title),
                expanded = showDiagnostics,
                onToggle = { showDiagnostics = !showDiagnostics },
                iconRes = R.drawable.ic_tools,
            ) {
                CrashSection()
            }
        }
    }
}

@Composable
fun AboutSection() {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val version = remember { appVersionName(context).removeSuffix("-custom").ifEmpty { "" } }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.about_title),
            accentColor = ClashGold,
            fallbackIconRes = R.drawable.ic_info,
            badgeText = version.takeIf { it.isNotEmpty() }?.let { "v$it" },
            badgeColor = ClashGold,
        )
        Text(
            text = stringResource(R.string.about_offline_v2_desc),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
        )
        Text(
            text = stringResource(R.string.about_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
}.getOrDefault("")
