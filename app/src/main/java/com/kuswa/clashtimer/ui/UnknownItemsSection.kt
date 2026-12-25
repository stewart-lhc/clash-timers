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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.painterResource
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
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import com.kuswa.clashtimer.widget.WidgetIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun rememberUnknownItemsCount(
    exports: List<VillageExport>,
    user: UserItems,
): Int {
    val context = LocalContext.current
    val icons = remember { WidgetIcons.get(context) }
    val items = remember(exports, user, context) {
        UnknownItems.find(
            exports,
            Names.get(context, LocaleController.resolvedLanguage(context)),
            { icons.hasBundled(it.toString()) },
            user,
        )
    }
    return if (exports.isEmpty()) 0 else items.size
}

@Composable
fun UnknownItemsSheet(
    exports: List<VillageExport>,
    user: UserItems,
    onlineSettings: OnlineSettings = OnlineSettings(),
    refreshNonce: Int = 0,
    onDismiss: () -> Unit,
) {
    ClashBottomSheet(
        title = stringResource(R.string.unknown_items_title),
        subtitle = stringResource(R.string.unknown_items_desc),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UnknownItemsContent(
                exports = exports,
                user = user,
                onlineSettings = onlineSettings,
                refreshNonce = refreshNonce,
            )
        }
    }
}

@Composable
fun UnknownItemsSection(
    exports: List<VillageExport>,
    user: UserItems,
    onlineSettings: OnlineSettings = OnlineSettings(),
    refreshNonce: Int = 0,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val icons = remember { WidgetIcons.get(context) }
    val items = remember(exports, user, context) {
        UnknownItems.find(
            exports,
            Names.get(context, LocaleController.resolvedLanguage(context)),
            { icons.hasBundled(it.toString()) },
            user,
        )
    }
    if (exports.isEmpty() || items.isEmpty()) return

    val brandGold = if (palette.isDark) ClashGoldBright else ClashGold
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.unknown_items_title),
            accentColor = brandGold,
            fallbackIconRes = R.drawable.ic_info,
            badgeText = "${items.size}",
            badgeColor = brandGold,
        )
        Text(stringResource(R.string.unknown_items_desc), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        UnknownItemsContent(
            exports = exports,
            user = user,
            onlineSettings = onlineSettings,
            refreshNonce = refreshNonce,
        )
    }
}

@Composable
private fun UnknownItemsContent(
    exports: List<VillageExport>,
    user: UserItems,
    onlineSettings: OnlineSettings,
    refreshNonce: Int,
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

    val missingIds = remember(items) { items.filter { it.missingName }.map { it.item.dataId }.distinct() }

    var pickingFor by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var lookingUp by remember { mutableStateOf(false) }

    LaunchedEffect(missingIds, onlineSettings.enabled, refreshNonce) {
        if (!onlineSettings.enabled || missingIds.isEmpty()) return@LaunchedEffect
        lookingUp = true
        runCatching {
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
                        SyncRunner.refreshWidgets(context, "app")
                    }
                }
        }
        lookingUp = false
    }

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
            SyncRunner.refreshWidgets(context, "app")
        }
    }

    if (lookingUp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sync),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.loading_short),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ClashGold, fontWeight = FontWeight.Bold) }
    for (item in items) {
        UnknownItemRow(
            item = item,
            strings = strings,
            preview = remember(item, user) { icons.userIcon(item.item.dataId.toString())?.let { BitmapFactory.decodeFile(it.path) } },
            onSaveName = { name ->
                scope.launch {
                    repo.updateUserItems { it.withName(item.item.dataId, name) }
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
            .clip(RoundedCornerShape(16.dp))
            .background(palette.cardInnerBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (preview != null) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.slotBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(preview.asImageBitmap(), contentDescription = null, modifier = Modifier.size(34.dp))
                }
            } else {
                GameItemIcon(
                    iconIds = listOf(item.item.dataId),
                    fallbackIcon = Fallbacks.icon(item.item.kind, named = !item.missingName),
                    size = 42.dp,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                Text(missing, style = MaterialTheme.typography.labelSmall, color = if (palette.isDark) ClashGoldBright else ClashGold)
            }
            ClashIconButton(
                iconRes = R.drawable.ic_edit,
                contentDescription = stringResource(if (item.hasUserIcon) R.string.btn_change_image else R.string.btn_pick_image),
                onClick = onPick,
                style = ClashIconButtonStyle.TONAL,
                size = 34.dp,
                iconSize = 15.dp,
            )
            if (item.hasUserIcon) {
                ClashIconButton(
                    iconRes = R.drawable.ic_delete,
                    contentDescription = stringResource(R.string.btn_remove_image),
                    onClick = onRemoveIcon,
                    style = ClashIconButtonStyle.DANGER,
                    size = 34.dp,
                    iconSize = 15.dp,
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClashTextField(
                value = name,
                onValueChange = { name = it.take(UserItems.MAX_NAME) },
                label = stringResource(if (item.missingName) R.string.unknown_item_label_name else R.string.unknown_item_label_own),
                modifier = Modifier.weight(1f),
            )
            val saveChanged = name.trim() != (item.userName ?: "")
            ClashIconButton(
                iconRes = R.drawable.ic_check_mono,
                contentDescription = stringResource(R.string.btn_save),
                onClick = { onSaveName(name) },
                enabled = saveChanged,
                style = ClashIconButtonStyle.ACCENT,
                size = 40.dp,
                iconSize = 18.dp,
            )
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
