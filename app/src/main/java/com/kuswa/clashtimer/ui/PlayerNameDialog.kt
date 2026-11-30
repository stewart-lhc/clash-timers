package com.kuswa.clashtimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.data.LocaleController

@Composable
fun PlayerNameDialog(current: String?, firstLaunch: Boolean, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val defaultName = remember(context) { LocaleController.coreStrings(context).defaultPlayerName }
    var text by remember { mutableStateOf(current.orEmpty()) }
    val save = { onDone(AppSettings.cleanName(text)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (firstLaunch) R.string.dialog_welcome_title else R.string.dialog_name_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.dialog_name_prompt, defaultName))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(AppSettings.MAX_PLAYER_NAME) },
                    singleLine = true,
                    placeholder = { Text(defaultName) },
                    supportingText = {
                        Text("${text.length}/${AppSettings.MAX_PLAYER_NAME}", style = MaterialTheme.typography.bodySmall)
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
            }
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(R.string.btn_save)) } },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(if (firstLaunch) R.string.btn_skip else R.string.btn_cancel))
            }
        },
    )
}
