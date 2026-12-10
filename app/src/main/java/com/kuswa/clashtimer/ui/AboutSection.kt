package com.kuswa.clashtimer.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashTheme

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

private fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
}.getOrDefault("")
