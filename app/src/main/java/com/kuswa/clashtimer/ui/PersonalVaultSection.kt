package com.kuswa.clashtimer.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.FavoriteTacticalMeta
import com.kuswa.clashtimer.core.LibraryShareCardData
import com.kuswa.clashtimer.core.PersonalVault
import com.kuswa.clashtimer.core.PersonalVaultItem
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.VaultItemKind
import com.kuswa.clashtimer.core.VaultLinkDetector
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import java.util.UUID

private enum class VaultFilter { ALL, BASE, ARMY }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalVaultBlock(
    vault: PersonalVault,
    defaultTownHall: Int,
    strings: CoreStrings,
    onUpsertItem: (PersonalVaultItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onRecordWin: (String) -> Unit,
    onRecordLoss: (String) -> Unit,
    onResetRecord: (String) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese

    var filter by remember { mutableStateOf(VaultFilter.ALL) }
    var editingItem by remember { mutableStateOf<PersonalVaultItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var sharePayload by remember { mutableStateOf<ShareCardPayload?>(null) }
    var shareCaption by remember { mutableStateOf<String?>(null) }
    var shareCopyUrl by remember { mutableStateOf<String?>(null) }

    if (sharePayload != null) {
        SharePosterDialog(
            payload = sharePayload!!,
            zh = zh,
            captionText = shareCaption,
            copyLinkUrl = shareCopyUrl,
            onDismiss = { sharePayload = null },
        )
    }

    if (showAddDialog || editingItem != null) {
        AddEditVaultItemDialog(
            initial = editingItem,
            defaultTownHall = defaultTownHall,
            zh = zh,
            onSave = { item ->
                onUpsertItem(item)
                showAddDialog = false
                editingItem = null
            },
            onDismiss = {
                showAddDialog = false
                editingItem = null
            },
        )
    }

    val filtered = remember(vault.items, filter) {
        when (filter) {
            VaultFilter.ALL -> vault.items
            VaultFilter.BASE -> vault.items.filter { it.kind == VaultItemKind.BASE }
            VaultFilter.ARMY -> vault.items.filter { it.kind == VaultItemKind.ARMY }
        }
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.vault_title),
            accentColor = ClashGold,
            assetName = ArmyCatalog.ICON_BOOK_EVERYTHING,
            fallbackIconRes = R.drawable.ic_bookmark,
            badgeText = vault.items.size.toString(),
            badgeColor = ClashGold,
            trailing = {
                ClashButton(
                    onClick = { showAddDialog = true },
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                ) {
                    Text(stringResource(R.string.vault_import_btn), maxLines = 1)
                }
            },
        )

        if (vault.items.isEmpty()) {
            Text(
                text = stringResource(R.string.vault_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ClashChoiceChip(
                label = stringResource(R.string.vault_filter_all),
                selected = filter == VaultFilter.ALL,
                onClick = { filter = VaultFilter.ALL },
                activeTone = ClashButtonTone.GOLD,
            )
            ClashChoiceChip(
                label = stringResource(R.string.vault_filter_bases),
                selected = filter == VaultFilter.BASE,
                onClick = { filter = VaultFilter.BASE },
                activeTone = ClashButtonTone.ROYAL_BLUE,
            )
            ClashChoiceChip(
                label = stringResource(R.string.vault_filter_armies),
                selected = filter == VaultFilter.ARMY,
                onClick = { filter = VaultFilter.ARMY },
                activeTone = ClashButtonTone.EMERALD,
            )
        }

        filtered.forEach { item ->
            VaultItemCard(
                item = item,
                strings = strings,
                onLaunchOrCopy = {
                    val target = item.linkOrCode.trim()
                    ClashDeepLinkLauncher.copyToClipboard(context, item.title, target)
                    if (target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
                        val opened = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                            true
                        }.getOrDefault(false)
                        onFeedback(
                            if (opened) context.getString(R.string.vault_opened_link)
                            else context.getString(R.string.vault_copied_code),
                        )
                    } else {
                        onFeedback(context.getString(R.string.vault_copied_code))
                    }
                },
                onShare = {
                    val kindLabel = if (item.kind == VaultItemKind.BASE) {
                        context.getString(R.string.vault_kind_base)
                    } else {
                        context.getString(R.string.vault_kind_army)
                    }
                    val pills = buildList {
                        add(strings.thShort(item.hallLevel))
                        add(kindLabel)
                        if (item.categoryTag.isNotBlank()) add(item.categoryTag)
                        item.record.winRatePct?.let { pct ->
                            add(if (zh) "胜率 $pct%" else "$pct% WR")
                        }
                    }
                    shareCopyUrl = item.linkOrCode
                    shareCaption = "${item.title}\n${item.linkOrCode}"
                    sharePayload = LibraryShareCardData(
                        isBase = item.kind == VaultItemKind.BASE,
                        title = item.title,
                        hallLevel = item.hallLevel,
                        village = item.village,
                        subtitle = item.note,
                        pills = pills,
                        copyUrl = item.linkOrCode,
                        dateText = ShareCardBuilder.todayDateText(),
                    )
                },
                onEdit = { editingItem = item },
                onDelete = { onDeleteItem(item.id) },
                onWin = { onRecordWin(item.id) },
                onLoss = { onRecordLoss(item.id) },
                onResetRecord = { onResetRecord(item.id) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultItemCard(
    item: PersonalVaultItem,
    strings: CoreStrings,
    onLaunchOrCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onWin: () -> Unit,
    onLoss: () -> Unit,
    onResetRecord: () -> Unit,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val isBase = item.kind == VaultItemKind.BASE
    val kindColor = if (isBase) {
        if (palette.isDark) ClashGoldBright else ClashGold
    } else {
        if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue
    }
    val emerald = if (palette.isDark) ClashEmeraldBright else ClashEmerald
    val crimson = if (palette.isDark) ClashCrimsonBright else ClashCrimson

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardInnerBg)
            .border(0.75.dp, palette.cardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MicroPill(
                text = stringResource(if (isBase) R.string.vault_kind_base else R.string.vault_kind_army),
                bgColor = kindColor.copy(alpha = 0.16f),
                textColor = kindColor,
            )
            MicroPill(
                text = strings.thShort(item.hallLevel),
                bgColor = palette.slotBg,
                textColor = palette.textPrimary,
                assetName = ArmyCatalog.townHallIcon(item.hallLevel),
                iconRes = R.drawable.ic_cat_building,
            )
            if (item.categoryTag.isNotBlank()) {
                MicroPill(
                    text = item.categoryTag,
                    bgColor = ClashEmerald.copy(alpha = 0.14f),
                    textColor = emerald,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.vault_edit),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
            Text(
                text = stringResource(R.string.vault_delete),
                style = MaterialTheme.typography.labelSmall,
                color = crimson,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }

        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (item.note.isNotBlank()) {
            Text(
                text = item.note,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Win / loss battle record strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.slotBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            val rec = item.record
            val rateStr = rec.winRatePct?.let { pct ->
                if (isBase) {
                    stringResource(R.string.vault_def_rate_fmt, pct, rec.wins, rec.losses)
                } else {
                    stringResource(R.string.vault_atk_rate_fmt, pct, rec.wins, rec.losses)
                }
            } ?: stringResource(R.string.vault_record_empty)
            Text(
                text = rateStr,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (rec.winRatePct != null && rec.winRatePct!! >= 50) emerald else palette.textSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (rec.total > 0) {
                Text(
                    text = if (zh) "清零" else "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onResetRecord)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            ClashChoiceChip(
                label = stringResource(if (isBase) R.string.vault_plus_def_win else R.string.vault_plus_atk_win),
                selected = true,
                onClick = onWin,
                activeTone = ClashButtonTone.EMERALD,
            )
            ClashChoiceChip(
                label = stringResource(if (isBase) R.string.vault_plus_def_loss else R.string.vault_plus_atk_loss),
                selected = false,
                onClick = onLoss,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ClashButton(
                onClick = onLaunchOrCopy,
                tone = ClashButtonTone.GOLD,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.vault_open_copy), maxLines = 1)
            }
            ClashButton(
                onClick = onShare,
                tone = ClashButtonTone.OAK,
                compact = true,
            ) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.share_poster_btn), maxLines = 1)
            }
        }
    }
}

@Composable
fun FavoriteTacticalMetaStrip(
    itemId: String,
    isBase: Boolean,
    meta: FavoriteTacticalMeta?,
    zh: Boolean,
    onWin: () -> Unit,
    onLoss: () -> Unit,
    onSaveNote: (String) -> Unit,
) {
    val palette = ClashTheme.colors
    val emerald = if (palette.isDark) ClashEmeraldBright else ClashEmerald
    val rec = meta?.record ?: com.kuswa.clashtimer.core.BattleRecord()
    var showNoteDialog by remember(itemId) { mutableStateOf(false) }

    if (showNoteDialog) {
        var noteText by remember(itemId) { mutableStateOf(meta?.note.orEmpty()) }
        ClashDialog(
            onDismissRequest = { showNoteDialog = false },
            title = stringResource(R.string.vault_note_label),
            confirmButton = {
                ClashButton(
                    onClick = {
                        onSaveNote(noteText)
                        showNoteDialog = false
                    },
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            },
            dismissButton = {
                ClashButton(
                    onClick = { showNoteDialog = false },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        ) {
            ClashTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = stringResource(R.string.vault_note_placeholder),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val rateStr = rec.winRatePct?.let { pct ->
                if (isBase) stringResource(R.string.vault_def_rate_fmt, pct, rec.wins, rec.losses)
                else stringResource(R.string.vault_atk_rate_fmt, pct, rec.wins, rec.losses)
            } ?: stringResource(R.string.vault_record_empty)
            Text(
                text = rateStr,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (rec.winRatePct != null && rec.winRatePct!! >= 50) emerald else palette.textSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ClashChoiceChip(
                label = stringResource(if (isBase) R.string.vault_plus_def_win else R.string.vault_plus_atk_win),
                selected = true,
                onClick = onWin,
                activeTone = ClashButtonTone.EMERALD,
            )
            ClashChoiceChip(
                label = stringResource(if (isBase) R.string.vault_plus_def_loss else R.string.vault_plus_atk_loss),
                selected = false,
                onClick = onLoss,
            )
            Text(
                text = if (meta?.note.isNullOrBlank()) (if (zh) "写备注" else "Note") else (if (zh) "改备注" else "Edit note"),
                style = MaterialTheme.typography.labelSmall,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showNoteDialog = true }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
        if (!meta?.note.isNullOrBlank()) {
            Text(
                text = meta!!.note,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditVaultItemDialog(
    initial: PersonalVaultItem?,
    defaultTownHall: Int,
    zh: Boolean,
    onSave: (PersonalVaultItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors

    var kind by remember(initial) { mutableStateOf(initial?.kind ?: VaultItemKind.BASE) }
    var linkOrCode by remember(initial) { mutableStateOf(initial?.linkOrCode.orEmpty()) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var hallLevel by remember(initial) { mutableIntStateOf((initial?.hallLevel ?: defaultTownHall).coerceIn(2, 20)) }
    var categoryTag by remember(initial) { mutableStateOf(initial?.categoryTag.orEmpty()) }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }

    fun applySmartDetect(rawText: String) {
        val extracted = VaultLinkDetector.extractFirstUrlOrCode(rawText)
        linkOrCode = extracted
        kind = VaultLinkDetector.detectKind(rawText)
        VaultLinkDetector.extractThHint(rawText)?.let { hallLevel = it }
    }

    val quickTags = if (kind == VaultItemKind.BASE) {
        if (zh) listOf("防三星", "联赛阵", "冲杯", "护黑", "日常")
        else listOf("Anti-3", "CWL", "Trophy", "Farming", "Hybrid")
    } else {
        if (zh) listOf("地面流", "空军流", "矿猪", "暴力平推", "打鱼")
        else listOf("Ground", "Air", "Hybrid", "Smash", "Farming")
    }

    ClashDialog(
        onDismissRequest = onDismiss,
        title = stringResource(if (initial == null) R.string.vault_dialog_add_title else R.string.vault_dialog_edit_title),
        confirmButton = {
            ClashButton(
                onClick = {
                    val finalLink = linkOrCode.trim()
                    if (finalLink.isEmpty()) return@ClashButton
                    val now = System.currentTimeMillis() / 1000
                    val finalTitle = title.trim().ifBlank {
                        val prefix = if (kind == VaultItemKind.BASE) {
                            if (zh) "自藏阵型" else "Saved Base"
                        } else {
                            if (zh) "自藏配兵" else "Saved Army"
                        }
                        "$prefix TH$hallLevel"
                    }
                    onSave(
                        PersonalVaultItem(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            kind = kind,
                            title = finalTitle,
                            hallLevel = hallLevel,
                            village = initial?.village ?: "home",
                            linkOrCode = finalLink,
                            categoryTag = categoryTag.trim(),
                            note = note.trim(),
                            record = initial?.record ?: com.kuswa.clashtimer.core.BattleRecord(),
                            createdAt = initial?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
                enabled = linkOrCode.isNotBlank(),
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
                Text(stringResource(R.string.btn_cancel))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClashChoiceChip(
                    label = stringResource(R.string.vault_kind_base),
                    selected = kind == VaultItemKind.BASE,
                    onClick = { kind = VaultItemKind.BASE },
                    activeTone = ClashButtonTone.GOLD,
                )
                ClashChoiceChip(
                    label = stringResource(R.string.vault_kind_army),
                    selected = kind == VaultItemKind.ARMY,
                    onClick = { kind = VaultItemKind.ARMY },
                    activeTone = ClashButtonTone.ROYAL_BLUE,
                )
                Spacer(Modifier.weight(1f))
                ClashButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clipText.isNullOrBlank()) {
                            applySmartDetect(clipText)
                        }
                    },
                    tone = ClashButtonTone.OAK,
                    compact = true,
                ) {
                    Text(stringResource(R.string.vault_paste_clipboard), maxLines = 1)
                }
            }

            ClashTextField(
                value = linkOrCode,
                onValueChange = { raw ->
                    if (raw.length > linkOrCode.length + 10) {
                        applySmartDetect(raw)
                    } else {
                        linkOrCode = raw
                    }
                },
                label = stringResource(R.string.vault_link_label),
                placeholder = stringResource(R.string.vault_link_placeholder),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )

            ClashTextField(
                value = title,
                onValueChange = { title = it },
                label = stringResource(R.string.vault_name_label),
                placeholder = stringResource(R.string.vault_name_placeholder),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.vault_th_label, hallLevel),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                ClashChoiceChip("−", selected = false, onClick = { if (hallLevel > 2) hallLevel-- })
                ClashChoiceChip("+", selected = false, onClick = { if (hallLevel < 20) hallLevel++ })
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickTags.forEach { tag ->
                    ClashChoiceChip(
                        label = tag,
                        selected = categoryTag == tag,
                        onClick = { categoryTag = if (categoryTag == tag) "" else tag },
                        activeTone = ClashButtonTone.EMERALD,
                    )
                }
            }

            ClashTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.vault_note_label),
                placeholder = stringResource(R.string.vault_note_placeholder),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
