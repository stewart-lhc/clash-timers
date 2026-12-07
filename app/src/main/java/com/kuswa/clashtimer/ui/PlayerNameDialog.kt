package com.kuswa.clashtimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.ui.theme.ClashTheme

@Composable
fun PlayerNameDialog(
    current: String?,
    firstLaunch: Boolean,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
    accountTag: String? = null,
    isNewAccount: Boolean = false,
    onlineName: String? = null,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val defaultName = remember(context) { LocaleController.coreStrings(context).defaultPlayerName }
    var text by remember(current, accountTag) { mutableStateOf(current.orEmpty()) }
    val save = { onDone(AppSettings.cleanName(text)) }

    val title = stringResource(if (firstLaunch) R.string.dialog_welcome_title else R.string.dialog_name_title)
    val prompt = if (isNewAccount && !accountTag.isNullOrBlank()) {
        stringResource(R.string.dialog_new_account_name_prompt, accountTag)
    } else {
        stringResource(R.string.dialog_name_prompt, defaultName)
    }

    ClashDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmButton = {
            ClashButton(
                onClick = save,
                tone = ClashButtonTone.GOLD,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            ClashButton(
                onClick = onDismiss,
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(if (firstLaunch || isNewAccount) R.string.btn_skip else R.string.btn_cancel))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (!accountTag.isNullOrBlank() && !isNewAccount) {
                ClashBadge(
                    text = accountTag,
                    bgColor = palette.slotBg,
                    textColor = palette.textSecondary,
                    borderColor = palette.slotBorder,
                )
            }
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
            ClashTextField(
                value = text,
                onValueChange = { text = it.take(AppSettings.MAX_PLAYER_NAME) },
                placeholder = if (isNewAccount) stringResource(R.string.dialog_account_name_hint) else defaultName,
                supportingText = "${text.length}/${AppSettings.MAX_PLAYER_NAME}",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            val cleanOnline = onlineName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanOnline != null && !current.isNullOrBlank()) {
                ClashButton(
                    onClick = { onDone("") },
                    tone = ClashButtonTone.ROYAL_BLUE,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.btn_restore_online_name, cleanOnline))
                }
            }
        }
    }
}
