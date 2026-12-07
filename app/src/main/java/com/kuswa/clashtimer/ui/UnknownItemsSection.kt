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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.UnknownItem
import com.kuswa.clashtimer.core.UnknownItems
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.LocaleController
import com.kuswa.clashtimer.data.Names
import com.kuswa.clashtimer.data.OnlineApiClient
import com.kuswa.clashtimer.data.StateRepository
import com.kuswa.clashtimer.sync.SyncRunner
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.widget.WidgetIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UnknownItemsSection(
    exports: List<VillageExport>,
    user: UserItems,
    onlineSettings: OnlineSettings = OnlineSettings(),
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    val repo = remember { StateRepository(context) }
    val icons = remember { WidgetIcons.get(context) }
    val strings = remember(context) { LocaleController.coreStrings(context) }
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
    var lookingUp by remember { mutableStateOf(false) }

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
        Text(stringResource(R.string.unknown_items_desc), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ClashGold, fontWeight = FontWeight.Bold) }
        val missingIds = remember(items) { items.filter { it.missingName }.map { it.item.dataId }.distinct() }
        if (onlineSettings.enabled && missingIds.isNotEmpty()) {
            ClashButton(
                onClick = {
                    if (!lookingUp) {
                        lookingUp = true
                        scope.launch {
                            OnlineApiClient.lookupStaticIds(missingIds, onlineSettings)
                                .onSuccess { resp ->
                                    if (resp.items.isNotEmpty()) {
                                        repo.updateUserItems { before ->
                                            var cur = before
                                            resp.items.values.forEach { entry ->
                                                cur = cur.withName(entry.id, entry.name)
                                            }
                                            cur
                                        }
                                        repo.log("app", null, "Cloud static lookup identified ${resp.items.size} items")
                                        SyncRunner.refreshWidgets(context, "app")
                                        message = if (strings.isChinese) {
                                            "已从云端自动识别 ${resp.items.size} 项名称"
                                        } else {
                                            "Identified ${resp.items.size} item(s) from cloud"
                                        }
                                    } else {
                                        message = if (strings.isChinese) {
                                            "云端暂未收录这些新 ID"
                                        } else {
                                            "No cloud matches found for these IDs"
                                        }
                                    }
                                }
                                .onFailure { err ->
                                    message = err.message ?: "Lookup failed"
                                }
                            lookingUp = false
                        }
                    }
                },
                tone = ClashButtonTone.ROYAL_BLUE,
                compact = true,
                enabled = !lookingUp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        lookingUp && strings.isChinese -> "正在查询云端目录…"
                        lookingUp -> "Checking cloud catalog…"
                        strings.isChinese -> "云端自动识别 (${missingIds.size})"
                        else -> "Cloud Auto-identify (${missingIds.size})"
                    },
                )
            }
        }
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
    val palette = ClashTheme.colors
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
            .background(palette.cardInnerBg)
            .border(1.dp, palette.slotBorder, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (preview != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.slotBg)
                        .border(1.dp, palette.slotBorder, RoundedCornerShape(10.dp)),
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
                Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                Text(missing, style = MaterialTheme.typography.labelSmall, color = ClashAmberWarn)
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClashTextField(
                value = name,
                onValueChange = { name = it.take(UserItems.MAX_NAME) },
                label = stringResource(if (item.missingName) R.string.unknown_item_label_name else R.string.unknown_item_label_own),
                modifier = Modifier.weight(1f),
            )
            ClashButton(
                onClick = { onSaveName(name) },
                enabled = name.trim() != (item.userName ?: ""),
                tone = ClashButtonTone.EMERALD,
                compact = true,
            ) {
                Text(stringResource(R.string.btn_save))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClashButton(onClick = onPick, tone = ClashButtonTone.OAK, compact = true) {
                Text(stringResource(if (item.hasUserIcon) R.string.btn_change_image else R.string.btn_pick_image))
            }
            if (item.hasUserIcon) {
                ClashButton(onClick = onRemoveIcon, tone = ClashButtonTone.CRIMSON, compact = true) {
                    Text(stringResource(R.string.btn_remove_image))
                }
            }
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
