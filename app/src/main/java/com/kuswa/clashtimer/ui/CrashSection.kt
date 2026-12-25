package com.kuswa.clashtimer.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.crash.CrashActivity
import com.kuswa.clashtimer.crash.CrashReport
import com.kuswa.clashtimer.crash.CrashReporter
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun CrashSection() {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var report by remember { mutableStateOf(CrashReporter.lastReport(context)) }
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (report == null) {
                MicroPill(
                    text = stringResource(R.string.last_crash_none),
                    bgColor = ClashEmerald.copy(alpha = 0.14f),
                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                )
            }
            Spacer(Modifier.weight(1f))
            val r = report
            if (r != null) {
                ClashIconButton(
                    iconRes = R.drawable.ic_copy,
                    contentDescription = stringResource(R.string.btn_copy),
                    onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("CC Buddy crash", r))
                    },
                    style = ClashIconButtonStyle.TONAL,
                    size = 32.dp,
                    iconSize = 15.dp,
                )
                ClashIconButton(
                    iconRes = R.drawable.ic_external_link,
                    contentDescription = stringResource(R.string.btn_open_crash),
                    onClick = { context.startActivity(CrashActivity.intent(context)) },
                    style = ClashIconButtonStyle.TONAL,
                    size = 32.dp,
                    iconSize = 15.dp,
                )
                ClashIconButton(
                    iconRes = R.drawable.ic_delete,
                    contentDescription = stringResource(R.string.btn_clear),
                    onClick = {
                        CrashReporter.clear(context)
                        report = null
                        expanded = false
                    },
                    style = ClashIconButtonStyle.DANGER,
                    size = 32.dp,
                    iconSize = 15.dp,
                )
            }
        }
        val r = report
        if (r != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClashCrimson.copy(alpha = 0.1f))
                    .padding(10.dp),
            ) {
                Text(
                    "${CrashReport.time(r) ?: "?"}\n${CrashReport.summary(r)}",
                    color = ClashCrimson,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            ClashExpandableRow(
                title = stringResource(R.string.btn_open_crash),
                expanded = expanded,
                onToggle = { expanded = !expanded },
            ) {
                SelectionContainer(Modifier.horizontalScroll(rememberScrollState())) {
                    Text(r, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, softWrap = false, color = palette.textPrimary)
                }
            }
        }
        ClashButton(
            onClick = { throw RuntimeException("Test crash from the Diagnostics button (not a real error)") },
            tone = ClashButtonTone.OAK,
            compact = true,
        ) {
            Text(stringResource(R.string.btn_test_crash))
        }
    }
}
