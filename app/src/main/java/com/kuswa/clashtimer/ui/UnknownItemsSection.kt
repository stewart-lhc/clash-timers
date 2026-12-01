package com.kuswa.clashtimer.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.Fallbacks
import com.kuswa.clashtimer.core.UnknownItem
import com.kuswa.clashtimer.core.UnknownItems
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.widget.WidgetIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UnknownItemsSection(exports: List<VillageExport>, user: UserItems) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { StateRepository(context) }
    val icons = remember { WidgetIcons.get(context) }
    val strings = remember(context) { LocaleController.coreStrings(context) }
    val zh = strings.isChinese
    val items = remember(exports, user, context) {
        UnknownItems.find(
            exports,
            Names.get(context, LocaleController.resolvedLanguage(context)),
            { icons.hasBundled(it.toString()) },
            user,
        )
    }
    if (exports.isEmpty() || items.isEmpty()) return

    val badgeComplete = stringResource(R.string.done_short)

    var pickingFor by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = pickingFor ?: return@rememberLauncherForActivityResult
        pickingFor = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { decodeSmall(context, uri)?.let { icons.saveUserIcon(id, it) } ?: false }.getOrDefault(false)
            }
            if (ok) repo.updateUserItems { it.copy(icons = it.icons + id) }
            message = if (ok) context.getString(R.string.msg_image_saved, id) else context.getString(R.string.msg_image_failed)
            repo.log("app", if (ok) null else false, if (ok) "Own icon set for $id" else "Own icon for $id failed")
            SyncRunner.refreshWidgets(context, "app")
        }
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.unknown_items_title),
            accentColor = ClashAmberWarn,
            badgeText = if (exports.isEmpty()) null else if (items.isEmpty()) badgeComplete else "${items.size}",
            badgeColor = if (items.isEmpty()) ClashEmerald else ClashAmberWarn,
        )
        if (exports.isEmpty()) {
            Text(stringResource(R.string.unknown_items_sync_first), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@ClashCard
        }
        if (items.isEmpty()) {
            Text(stringResource(R.string.unknown_items_all_known), style = MaterialTheme.typography.bodySmall, color = ClashEmerald)
            return@ClashCard
        }
        Text(stringResource(R.string.unknown_items_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        for (item in items) {
            UnknownItemRow(
                item = item,
                strings = strings,
                preview = remember(item, user) { icons.userIcon(item.item.dataId.toString())?.let { BitmapFactory.decodeFile(it.path) } },
                onSaveName = { name ->
                    scope.launch {
                        repo.updateUserItems { it.withName(item.item.dataId, name) }
                        repo.log("app", null, "Own name for ${item.item.dataId}: ${name.trim().ifEmpty { "(removed)" }}")
                        SyncRunner.refreshWidgets(context, "app")
                    }
                },
                onPick = {
                    pickingFor = item.item.dataId
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveIcon = {
                    scope.launch {
                        withContext(Dispatchers.IO) { icons.deleteUserIcon(item.item.dataId) }
                        repo.updateUserItems { it.copy(icons = it.icons - item.item.dataId) }
                        SyncRunner.refreshWidgets(context, "app")
                    }
                },
            )
        }
    }
}

@Composable
private fun UnknownItemRow(
    item: UnknownItem,
    strings: CoreStrings,
    preview: Bitmap?,
    onSaveName: (String) -> Unit,
    onPick: () -> Unit,
    onRemoveIcon: () -> Unit,
) {
    var name by remember(item.item.dataId, item.userName) { mutableStateOf(item.userName ?: "") }
    val missing = listOfNotNull(
        stringResource(R.string.unknown_item_missing_name).takeIf { item.missingName },
        stringResource(R.string.unknown_item_missing_icon).takeIf { item.missingIcon },
    ).joinToString(", ")
    val label = if (item.missingName) {
        "${Fallbacks.kindLabel(item.item.kind, strings)} · ${strings.unknownItemWithId(item.item.dataId)}"
    } else {
        "${Fallbacks.kindLabel(item.item.kind, strings)} #${item.item.dataId}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (preview != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(preview.asImageBitmap(), contentDescription = null, modifier = Modifier.size(34.dp))
                }
            } else {
                GameItemIcon(
                    iconIds = listOf(item.item.dataId),
                    fallbackIcon = Fallbacks.icon(item.item.kind, named = !item.missingName),
                    size = 40.dp,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text(missing, style = MaterialTheme.typography.labelSmall, color = ClashAmberWarn)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(UserItems.MAX_NAME) },
                singleLine = true,
                label = { Text(stringResource(if (item.missingName) R.string.unknown_item_label_name else R.string.unknown_item_label_own)) },
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onSaveName(name) }, enabled = name.trim() != (item.userName ?: "")) {
                Text(stringResource(R.string.btn_save))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPick) {
                Text(stringResource(if (item.hasUserIcon) R.string.btn_change_image else R.string.btn_pick_image))
            }
            if (item.hasUserIcon) TextButton(onClick = onRemoveIcon) { Text(stringResource(R.string.btn_remove_image)) }
        }
    }
}

private const val MAX_IMAGE_SIDE = 1024

private fun decodeSmall(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    if (longest <= 0) return null
    var sample = 1
    while (longest / sample > MAX_IMAGE_SIDE) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}
