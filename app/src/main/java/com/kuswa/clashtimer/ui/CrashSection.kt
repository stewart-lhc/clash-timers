package com.kuswa.clashtimer.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun CrashSection() {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var report by remember { mutableStateOf(CrashReporter.lastReport(context)) }
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.last_crash_title),
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (report == null) {
                MicroPill(
                    text = stringResource(R.string.last_crash_none),
                    bgColor = ClashEmerald.copy(alpha = 0.14f),
                    textColor = ClashEmerald,
                )
            }
        }
        val r = report
        if (r != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ClashCrimson.copy(alpha = 0.1f))
                    .padding(10.dp),
            ) {
                Text(
                    "${CrashReport.time(r) ?: "?"}\n${CrashReport.summary(r)}",
                    color = ClashCrimson,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClashButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("CC Buddy crash", r))
                }, tone = ClashButtonTone.OAK, compact = true) { Text(stringResource(R.string.btn_copy)) }
                ClashButton(onClick = { expanded = !expanded }, tone = ClashButtonTone.OAK, compact = true) {
                    Text(stringResource(if (expanded) R.string.btn_hide else R.string.btn_show))
                }
                ClashButton(onClick = {
                    CrashReporter.clear(context)
                    report = null
                    expanded = false
                }, tone = ClashButtonTone.CRIMSON, compact = true) { Text(stringResource(R.string.btn_clear)) }
            }
            if (expanded) {
                SelectionContainer(Modifier.horizontalScroll(rememberScrollState())) {
                    Text(r, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, softWrap = false, color = palette.textPrimary)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r != null) {
                ClashButton(onClick = { context.startActivity(CrashActivity.intent(context)) }, tone = ClashButtonTone.OAK, compact = true) {
                    Text(stringResource(R.string.btn_open_crash))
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
}
