package com.kuswa.clashtimer.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.InsightsClanHistoryItem
import com.kuswa.clashtimer.core.OnlineClan
import com.kuswa.clashtimer.core.OnlineCwlPlayerStats
import com.kuswa.clashtimer.core.OnlineRaidSnapshot
import com.kuswa.clashtimer.core.OnlineWarSnapshot
import com.kuswa.clashtimer.core.PinnedWarClan
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ExtraNames
import com.kuswa.clashtimer.data.OnlineApiClient
import com.kuswa.clashtimer.data.OnlineSyncManager
import com.kuswa.clashtimer.ui.theme.ClashAmberWarn
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashTheme
import java.text.NumberFormat
import java.util.Locale

enum class WarSubTab { LIVE_WAR, CWL_RAID, CLAN_LOG }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WarTab(
    accounts: Accounts,
    state: AppState,
    settings: AppSettings,
    strings: CoreStrings,
    extraNames: Map<String, String> = emptyMap(),
    now: Long,
    verifiedTags: Set<String> = emptySet(),
    subTab: WarSubTab = WarSubTab.LIVE_WAR,
    onSelectSubTab: (WarSubTab) -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    refreshNonce: Int = 0,
    refreshing: Boolean,
    onRefreshOnline: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenSettings: () -> Unit = {},
    onUpdateExtraWarClans: (List<PinnedWarClan>) -> Unit = {},
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    val snap = state.online
    val currentClanTag = snap?.player?.clan?.tag
    val currentClanName = snap?.player?.clan?.name

    var selectedWarClanTag by remember(currentClanTag) { mutableStateOf<String?>(null) }
    var customWarsByTag by remember(snap?.player?.tag) { mutableStateOf<Map<String, OnlineWarSnapshot>>(emptyMap()) }
    var customWarLoadingTag by remember { mutableStateOf<String?>(null) }
    var customWarErrorTag by remember { mutableStateOf<String?>(null) }
    var lastHandledRefreshNonce by remember { mutableIntStateOf(refreshNonce) }
    var showClanPickerDialog by remember { mutableStateOf(false) }
    var recentClanHistory by remember(snap?.player?.tag) { mutableStateOf<List<InsightsClanHistoryItem>>(emptyList()) }

    // Fetch player's recent clan-hop history (cached 15m) so CWL hopping clans show up as 1-tap suggestions
    LaunchedEffect(snap?.player?.tag, settings.online.enabled) {
        val pTag = snap?.player?.tag ?: return@LaunchedEffect
        if (!settings.online.enabled) return@LaunchedEffect
        OnlineApiClient.fetchPlayerInsights(context, pTag, settings.online)
            .onSuccess { res -> recentClanHistory = res.clanHistory }
    }

    // Fetch war/CWL snapshot only on cache miss/TTL expiry or explicit manual refresh on the active extra clan
    LaunchedEffect(selectedWarClanTag, snap?.player?.tag, refreshNonce) {
        val isManualRefresh = refreshNonce != lastHandledRefreshNonce
        lastHandledRefreshNonce = refreshNonce
        val targetClan = selectedWarClanTag
        if (targetClan == null) {
            customWarLoadingTag = null
            customWarErrorTag = null
            return@LaunchedEffect
        }
        val cacheKey = targetClan.trim().uppercase()
        if (isManualRefresh || customWarsByTag[cacheKey] == null) {
            customWarLoadingTag = cacheKey
        }
        customWarErrorTag = null
        OnlineApiClient.fetchClanWar(
            context = context,
            clanTag = targetClan,
            playerTag = snap?.player?.tag,
            settings = settings.online,
            forceRefresh = isManualRefresh,
        ).onSuccess { res ->
            customWarsByTag = customWarsByTag + (cacheKey to res.war)
            customWarErrorTag = null
            val resolvedName = res.war.clanName?.trim().orEmpty()
            if (resolvedName.isNotEmpty()) {
                val existing = settings.extraWarClans
                val updated = existing.map { pin ->
                    if (pin.tag.equals(targetClan, ignoreCase = true) && pin.name != resolvedName) {
                        pin.copy(name = resolvedName)
                    } else pin
                }
                if (updated != existing) {
                    onUpdateExtraWarClans(updated)
                }
            }
        }.onFailure {
            customWarErrorTag = cacheKey
        }
        if (customWarLoadingTag == cacheKey) {
            customWarLoadingTag = null
        }
    }

    fun removePinnedClan(tag: String) {
        val normKey = tag.trim().uppercase()
        val updated = settings.extraWarClans.filterNot { it.tag.equals(tag, ignoreCase = true) }
        onUpdateExtraWarClans(updated)
        customWarsByTag = customWarsByTag - normKey
        if (selectedWarClanTag?.equals(tag, ignoreCase = true) == true) {
            selectedWarClanTag = null
        }
    }

    if (showClanPickerDialog) {
        ExtraWarClanDialog(
            zh = zh,
            currentClanTag = currentClanTag,
            pinnedClans = settings.extraWarClans,
            accountClans = accounts.byTag.values.mapNotNull { it.online?.player?.clan },
            historyClans = recentClanHistory,
            onSelectClan = { tag ->
                selectedWarClanTag = if (tag != null && tag.equals(currentClanTag, ignoreCase = true)) null else tag
                showClanPickerDialog = false
            },
            onRemovePinnedClan = ::removePinnedClan,
            onSavePinnedClans = onUpdateExtraWarClans,
            onDismiss = { showClanPickerDialog = false },
        )
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefreshOnline,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.online == null || state.onlineSyncError != null) {
                OnlineStatusCard(
                    error = state.onlineSyncError,
                    hasCachedData = state.online != null,
                )
            }

            if (snap != null) {
                SegmentedIconPillBar(
                    items = listOf(
                        SegmentedTabItem(WarSubTab.LIVE_WAR, stringResource(R.string.war_sub_live), R.drawable.ic_sword, ArmyCatalog.ICON_CLAN_WAR),
                        SegmentedTabItem(WarSubTab.CWL_RAID, stringResource(R.string.war_sub_cwl_raid), R.drawable.ic_trophy, ArmyCatalog.ICON_CWL),
                        SegmentedTabItem(WarSubTab.CLAN_LOG, stringResource(R.string.war_sub_clan_log), R.drawable.ic_people, ArmyCatalog.ICON_CAPITAL_HALL),
                    ),
                    selected = subTab,
                    onSelect = onSelectSubTab,
                )

                if (subTab == WarSubTab.LIVE_WAR || subTab == WarSubTab.CWL_RAID) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val homeLabel = if (currentClanName != null) {
                            if (zh) "当前 · $currentClanName" else "Current · $currentClanName"
                        } else {
                            if (zh) "当前部落" else "Current Clan"
                        }
                        ClashChoiceChip(
                            label = homeLabel,
                            selected = selectedWarClanTag == null,
                            onClick = { selectedWarClanTag = null },
                            activeTone = ClashButtonTone.GOLD,
                            assetName = ArmyCatalog.ICON_CLAN_WAR,
                        )
                        settings.extraWarClans.forEach { pin ->
                            val isSel = selectedWarClanTag?.equals(pin.tag, ignoreCase = true) == true
                            ClashChoiceChip(
                                label = pin.name.ifBlank { pin.tag },
                                selected = isSel,
                                onClick = { selectedWarClanTag = pin.tag },
                                activeTone = ClashButtonTone.ROYAL_BLUE,
                                assetName = ArmyCatalog.ICON_CWL,
                                onRemove = { removePinnedClan(pin.tag) },
                            )
                        }
                        ClashChoiceChip(
                            label = if (zh) "+ 联赛/其他部落" else "+ Other Clan",
                            selected = false,
                            onClick = { showClanPickerDialog = true },
                            activeTone = ClashButtonTone.EMERALD,
                            leadingIconRes = R.drawable.ic_people,
                        )
                    }
                }

                val isViewingExtra = selectedWarClanTag != null
                val selectedCacheKey = selectedWarClanTag?.trim()?.uppercase()
                val customWar = selectedCacheKey?.let { customWarsByTag[it] }
                val customWarLoading = selectedCacheKey != null && customWarLoadingTag == selectedCacheKey
                val customWarError = selectedCacheKey != null && customWarErrorTag == selectedCacheKey
                val selectedPin = settings.extraWarClans.firstOrNull { it.tag.equals(selectedWarClanTag, ignoreCase = true) }
                val activeWar = if (isViewingExtra) (customWar ?: OnlineWarSnapshot()) else snap.war
                val activeClanName = if (isViewingExtra) {
                    activeWar.clanName?.ifBlank { null } ?: selectedPin?.name?.ifBlank { null } ?: selectedWarClanTag
                } else {
                    currentClanName
                }
                val activeClanBadge = if (isViewingExtra) activeWar.clanBadgeUrl else snap.player.clan?.badgeUrl
                val activeClanTag = if (isViewingExtra) selectedWarClanTag else currentClanTag

                if (isViewingExtra && customWarError && customWar == null) {
                    FriendlyNetworkNoticeCard(
                        title = if (zh) "未能读取该部落战况" else "Could not load clan war",
                        body = if (zh) "请检查部落标签是否正确（$selectedWarClanTag），或下拉刷新重试。" else "Check clan tag ($selectedWarClanTag) or pull down to retry.",
                    )
                }

                when (subTab) {
                    WarSubTab.LIVE_WAR -> {
                        WarBattleCard(
                            war = activeWar,
                            fallbackClanName = activeClanName,
                            fallbackClanBadge = activeClanBadge,
                            settings = settings,
                            strings = strings,
                            now = now,
                            refreshNonce = refreshNonce,
                            isLoading = isViewingExtra && customWarLoading && customWar == null,
                            onSwitchClan = { showClanPickerDialog = true },
                        )
                    }
                    WarSubTab.CWL_RAID -> {
                        CwlStandingsCard(
                            season = activeWar.cwlSeason,
                            warLeagueName = if (isViewingExtra) null else snap.player.clan?.warLeague,
                            standings = activeWar.cwlStandings,
                            bonusCandidates = activeWar.cwlBonusCandidates,
                            strings = strings,
                            extraNames = extraNames,
                            activeClanName = activeClanName,
                            playerTag = snap.player.tag,
                            verifiedTags = verifiedTags,
                            cwlPlayerStats = activeWar.cwlPlayerStats,
                            isLoading = isViewingExtra && customWarLoading && customWar == null,
                            onSwitchCwlClan = { showClanPickerDialog = true },
                        )
                        if (!isViewingExtra) {
                            CapitalRaidCard(
                                raid = snap.raid,
                                strings = strings,
                                extraNames = extraNames,
                                now = now,
                            )
                        }
                    }
                    WarSubTab.CLAN_LOG -> {
                        ClanWarLogCard(
                            clanTag = activeClanTag,
                            settings = settings.online,
                            strings = strings,
                            refreshNonce = refreshNonce,
                        )
                        ClanGamesTrackerCard(
                            clanTag = currentClanTag,
                            settings = settings.online,
                            strings = strings,
                            refreshNonce = refreshNonce,
                        )
                        ClanInfoCard(
                            clan = snap.player.clan,
                            strings = strings,
                            extraNames = extraNames,
                        )
                        ClanRosterAndExternalCard(
                            clan = snap.player.clan,
                            strings = strings,
                            extraNames = extraNames,
                            verifiedTags = verifiedTags,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtraWarClanDialog(
    zh: Boolean,
    currentClanTag: String?,
    pinnedClans: List<PinnedWarClan>,
    accountClans: List<OnlineClan>,
    historyClans: List<InsightsClanHistoryItem>,
    onSelectClan: (String?) -> Unit,
    onRemovePinnedClan: (String) -> Unit,
    onSavePinnedClans: (List<PinnedWarClan>) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = ClashTheme.colors
    var inputTag by remember { mutableStateOf("") }
    var inputName by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun normalizeClanTag(raw: String): String? {
        val clean = raw.trim().removePrefix("#").uppercase().replace('O', '0')
        if (!Regex("^[0289PYLQGRJCUV]{3,15}$").matches(clean)) return null
        return "#$clean"
    }

    fun pinAndOpen(tag: String, name: String) {
        val norm = normalizeClanTag(tag)
        if (norm == null) {
            errorMsg = if (zh) "请输入有效的部落标签（例如 #2PP）" else "Enter a valid clan #TAG"
            return
        }
        if (norm.equals(currentClanTag, ignoreCase = true)) {
            onSelectClan(null)
            return
        }
        val cleanedName = name.trim()
        val updated = (pinnedClans.filterNot { it.tag.equals(norm, ignoreCase = true) } + PinnedWarClan(norm, cleanedName)).takeLast(8)
        onSavePinnedClans(updated)
        onSelectClan(norm)
    }

    // Build deduplicated suggestions from other accounts + recent clan hops
    val suggestions = remember(accountClans, historyClans, currentClanTag, pinnedClans) {
        val seen = linkedMapOf<String, String>()
        val excluded = (pinnedClans.map { it.tag.uppercase() } + listOfNotNull(currentClanTag?.uppercase())).toSet()
        accountClans.forEach { c ->
            val t = c.tag.trim().uppercase()
            if (t.isNotEmpty() && t !in excluded) seen.putIfAbsent(t, c.name)
        }
        historyClans.forEach { h ->
            val t = h.clanTag.trim().uppercase()
            if (t.isNotEmpty() && t !in excluded) seen.putIfAbsent(t, h.clanName)
        }
        seen.entries.map { PinnedWarClan(it.key, it.value) }.take(6)
    }

    ClashDialog(
        onDismissRequest = onDismiss,
        title = if (zh) "切换 / 添加联赛与部落战部落" else "Switch / Pin War & CWL Clan",
        dismissButton = {
            ClashButton(
                onClick = onDismiss,
                tone = ClashButtonTone.OAK,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.btn_close))
            }
        },
        confirmButton = {
            ClashButton(
                onClick = { pinAndOpen(inputTag, inputName) },
                tone = ClashButtonTone.GOLD,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (zh) "添加并查看" else "Add & View")
            }
        },
    ) {
        Text(
            text = if (zh) "如果在分部或其他部落打联赛/部落战，添加该部落 #TAG 后即可直接切换查看实时战况、小组积分榜和出图。" else "Pin another clan's #TAG to inspect its live War, CWL standings, and generate share posters even if you left or used another clan.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        ClashTextField(
            value = inputTag,
            onValueChange = { inputTag = it; errorMsg = null },
            label = if (zh) "部落标签 (#TAG)" else "Clan #TAG",
            placeholder = "#2P8Q...",
        )
        ClashTextField(
            value = inputName,
            onValueChange = { inputName = it },
            label = if (zh) "备注名称（可选，拉取后自动补全）" else "Label (optional)",
            placeholder = if (zh) "例如：联赛分部" else "e.g. CWL Clan",
        )
        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.labelSmall,
                color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
            )
        }
        if (suggestions.isNotEmpty()) {
            ClashDivider()
            Text(
                text = if (zh) "近期去过 / 关联部落（点击直达）" else "Recent / Linked Clans (Tap to Open)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                suggestions.forEach { sug ->
                    ClashChoiceChip(
                        label = "${sug.name.ifBlank { sug.tag }} (${sug.tag})",
                        selected = false,
                        onClick = { pinAndOpen(sug.tag, sug.name) },
                        activeTone = ClashButtonTone.ROYAL_BLUE,
                    )
                }
            }
        }
        if (pinnedClans.isNotEmpty()) {
            ClashDivider()
            Text(
                text = if (zh) "已固定部落" else "Pinned Clans",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                pinnedClans.forEach { pin ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardInnerBg)
                            .clickable { onSelectClan(pin.tag) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${pin.name.ifBlank { pin.tag }} · ${pin.tag}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        ClashButton(
                            onClick = { onRemovePinnedClan(pin.tag) },
                            tone = ClashButtonTone.CRIMSON,
                            compact = true,
                        ) {
                            Text(if (zh) "移除" else "Remove", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnlineStatusCard(
    error: String?,
    hasCachedData: Boolean,
) {
    val palette = ClashTheme.colors
    val apiKeyPrefix = "${OnlineSyncManager.ERROR_CODE_API_KEY_NOT_CONFIGURED}:"
    val (title, desc, accent) = when {
        error != null && error.startsWith(apiKeyPrefix) -> Triple(
            stringResource(R.string.online_api_key_needed_title),
            stringResource(R.string.online_api_key_needed_desc),
            ClashAmberWarn,
        )
        error == OnlineSyncManager.ERROR_CODE_CN_NOT_FOUND -> Triple(
            stringResource(R.string.online_cn_not_found_title),
            stringResource(R.string.online_cn_not_found_desc),
            ClashRoyalBlue,
        )
        error == OnlineSyncManager.ERROR_CODE_MAINTENANCE -> Triple(
            stringResource(R.string.online_maintenance_title),
            stringResource(R.string.online_maintenance_desc),
            ClashAmberWarn,
        )
        error != null -> Triple(
            if (hasCachedData) stringResource(R.string.online_network_cached_title)
            else stringResource(R.string.online_network_title),
            stringResource(R.string.online_network_desc),
            if (palette.isDark) ClashGoldBright else ClashGold,
        )
        else -> Triple(
            stringResource(R.string.online_not_synced_title),
            stringResource(R.string.online_not_synced_desc),
            ClashGold,
        )
    }

    ClashCard {
        SectionHeaderRow(
            title = title,
            accentColor = accent,
            assetName = ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = if (error != null) stringResource(R.string.info_badge) else null,
            badgeColor = accent,
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun WarBattleCard(
    war: OnlineWarSnapshot,
    fallbackClanName: String?,
    fallbackClanBadge: String?,
    settings: AppSettings,
    strings: CoreStrings,
    now: Long,
    refreshNonce: Int,
    isLoading: Boolean = false,
    onSwitchClan: (() -> Unit)? = null,
) {
    val palette = ClashTheme.colors
    val zh = strings.isChinese
    var shareWarPayload by remember { mutableStateOf<ShareCardPayload?>(null) }

    if (shareWarPayload != null) {
        SharePosterDialog(
            payload = shareWarPayload!!,
            zh = zh,
            onDismiss = { shareWarPayload = null },
        )
    }

    val stateLabel = when (war.state) {
        "inWar" -> stringResource(R.string.war_state_inwar)
        "preparation" -> stringResource(R.string.war_state_prep)
        "warEnded" -> stringResource(R.string.war_state_ended)
        "privateWarLog" -> stringResource(R.string.war_state_private_log)
        else -> stringResource(R.string.war_state_not_in_war)
    }
    val stateColor = when (war.state) {
        "inWar" -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
        "preparation" -> if (palette.isDark) ClashGoldBright else ClashAmberWarn
        "warEnded" -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        else -> palette.textSecondary
    }

    val hasWarContent = (war.isActive || war.state == "warEnded") &&
        (war.clanName != null || war.opponentName != null || war.teamSize > 0)
    val countdownText = when (war.state) {
        "inWar" -> war.endTime?.let { end ->
            val left = end - now
            if (left > 0) stringResource(R.string.war_ends_prefix, strings.formatShortTimeLeft(left)) else null
        }
        "preparation" -> (war.startTime ?: war.endTime)?.let { target ->
            val left = target - now
            if (left > 0) stringResource(R.string.war_starts_prefix, strings.formatShortTimeLeft(left)) else null
        }
        else -> null
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.war_battle_title),
            accentColor = stateColor,
            assetName = if (war.isCwl) ArmyCatalog.ICON_CWL else ArmyCatalog.ICON_CLAN_WAR,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = stateLabel,
            badgeColor = stateColor,
            trailing = if (hasWarContent) {
                {
                    ClashButton(
                        onClick = {
                            shareWarPayload = ShareCardBuilder.buildWarReminder(
                                war = war,
                                fallbackClanName = fallbackClanName,
                                fallbackClanBadge = fallbackClanBadge,
                                timeLeftText = countdownText,
                                zh = zh,
                            )
                        },
                        tone = ClashButtonTone.GOLD,
                        compact = true,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.share_poster_war_btn), maxLines = 1)
                    }
                }
            } else null,
        )

        if (!hasWarContent) {
            Text(
                text = if (isLoading) {
                    if (zh) "正在读取该部落的实时对战…" else "Loading war status for this clan…"
                } else {
                    stateLabel
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            if (!isLoading && onSwitchClan != null) {
                ClashButton(
                    onClick = onSwitchClan,
                    tone = ClashButtonTone.OAK,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_people),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (zh) "切换 / 添加其他部落查看战况" else "Switch / Pin Another Clan", maxLines = 1)
                }
            }
            return@ClashCard
        }

        // Metadata line: CWL round / team size + live countdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val typeLabel = when {
                war.isCwl -> stringResource(R.string.war_type_cwl, war.cwlRound ?: 1)
                war.teamSize > 0 -> stringResource(R.string.war_type_regular, war.teamSize)
                else -> ""
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                val mod = war.battleModifier?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
                if (mod != null) {
                    val modText = if (mod.contains("hard", ignoreCase = true)) {
                        stringResource(R.string.war_hard_mode)
                    } else mod
                    MicroPill(
                        text = modText,
                        bgColor = (if (palette.isDark) ClashCrimsonBright else ClashCrimson).copy(alpha = 0.16f),
                        textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                        iconRes = R.drawable.ic_flame,
                    )
                }
            }

            if (countdownText != null) {
                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (war.state == "inWar") {
                        if (palette.isDark) ClashCrimsonBright else ClashCrimson
                    } else {
                        if (palette.isDark) ClashGoldBright else ClashGold
                    },
                )
            }
        }

        // Clean borderless VS Scoreboard
        WarVsScoreboard(
            war = war,
            fallbackClanName = fallbackClanName,
            fallbackClanBadge = fallbackClanBadge,
        )

        ClashDivider()

        // My attacks section
        if (!war.playerInWar) {
            Text(
                text = stringResource(R.string.war_not_in_roster),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        } else {
            val rem = war.remainingAttacks
            val myToneColor = when {
                rem <= 0 -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
                war.isBattleDay -> if (palette.isDark) ClashCrimsonBright else ClashCrimson
                else -> if (palette.isDark) ClashGoldBright else ClashGold
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MicroPill(
                    text = stringResource(R.string.war_my_attacks, war.playerAttacksUsed, war.playerAttacksTotal),
                    bgColor = myToneColor.copy(alpha = 0.14f),
                    textColor = myToneColor,
                    iconRes = R.drawable.ic_sword,
                )
                if (war.playerBestStars > 0) {
                    Text(
                        text = "★".repeat(war.playerBestStars.coerceIn(0, 3)),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                    )
                }
            }

            if (war.playerAttacks.isEmpty()) {
                Text(
                    text = if (war.isBattleDay) {
                        stringResource(R.string.war_no_attacks_battle)
                    } else {
                        stringResource(R.string.war_no_attacks_prep)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    war.playerAttacks.forEach { atk ->
                        val starsStr = "★".repeat(atk.stars.coerceIn(0, 3)) +
                            "☆".repeat((3 - atk.stars).coerceIn(0, 3))
                        val defLabel = buildString {
                            append(atk.defenderName?.takeIf { it.isNotBlank() } ?: atk.defenderTag)
                            atk.defenderTownHall?.let { append(" (${strings.thShort(it)})") }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.cardInnerBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            atk.defenderTownHall?.let { th ->
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.townHallIcon(th),
                                    fallbackRes = R.drawable.ic_cat_building,
                                    size = 20.dp,
                                )
                            }
                            Text(
                                text = defLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = starsStr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (palette.isDark) ClashGoldBright else ClashGold,
                            )
                            Text(
                                text = "${formatPct(atk.destructionPercentage)}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Collapsible unattacked clanmates
        if (war.unattackedMembers.isNotEmpty()) {
            ClashDivider()
            var expanded by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_people),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.war_unattacked_toggle, war.unattackedMembers.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(if (expanded) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        war.unattackedMembers.forEachIndexed { idx, m ->
                            val zeroUsed = m.attacksUsed == 0
                            val toneColor = if (zeroUsed) {
                                if (palette.isDark) ClashCrimsonBright else ClashCrimson
                            } else {
                                if (palette.isDark) ClashGoldBright else ClashAmberWarn
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AssetArtworkIcon(
                                    assetName = ArmyCatalog.townHallIcon(m.townHallLevel),
                                    fallbackRes = R.drawable.ic_cat_building,
                                    size = 18.dp,
                                )
                                Text(
                                    text = "#${m.mapPosition} · ${m.name} (${strings.thShort(m.townHallLevel)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${m.attacksUsed}/${m.attacksTotal}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = toneColor,
                                )
                            }
                            if (idx < war.unattackedMembers.lastIndex) ClashDivider()
                        }
                    }
                }
            }
        }

        if (war.opponentMembers.isNotEmpty()) {
            ClashDivider()
            EnemyCleanupBoardSection(
                enemyBases = war.opponentMembers,
                strings = strings,
            )
        }

        if (!war.opponentTag.isNullOrBlank()) {
            ClashDivider()
            OpponentScoutSection(
                opponentTag = war.opponentTag,
                opponentName = war.opponentName,
                settings = settings.online,
                strings = strings,
                refreshNonce = refreshNonce,
            )
        }
    }
}

@Composable
private fun WarVsScoreboard(
    war: OnlineWarSnapshot,
    fallbackClanName: String?,
    fallbackClanBadge: String?,
) {
    val palette = ClashTheme.colors
    val maxClanAttacks = if (war.teamSize > 0) war.teamSize * war.attacksPerMember else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WarSideColumn(
            badgeUrl = war.clanBadgeUrl ?: fallbackClanBadge,
            clanName = war.clanName ?: fallbackClanName ?: "-",
            stars = war.clanStars,
            destruction = war.clanDestruction,
            attacksUsed = war.clanAttacksUsed,
            maxAttacks = maxClanAttacks,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = stringResource(R.string.war_vs),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        WarSideColumn(
            badgeUrl = war.opponentBadgeUrl,
            clanName = war.opponentName ?: "-",
            stars = war.opponentStars,
            destruction = war.opponentDestruction,
            attacksUsed = war.opponentAttacksUsed,
            maxAttacks = maxClanAttacks,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WarSideColumn(
    badgeUrl: String?,
    clanName: String,
    stars: Int,
    destruction: Double,
    attacksUsed: Int,
    maxAttacks: Int,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        RemoteBadgeImage(
            url = badgeUrl,
            assetFallbackName = GameIds.TOWN_HALL.toString(),
            fallbackRes = R.drawable.ic_shield,
            size = 44.dp,
        )
        Text(
            text = clanName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AssetArtworkIcon(
                assetName = ArmyCatalog.ICON_WAR_STAR,
                fallbackRes = R.drawable.ic_spark,
                size = 15.dp,
            )
            Text(
                text = stars.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
        }
        val atkText = if (maxAttacks > 0) "$attacksUsed/$maxAttacks" else "$attacksUsed"
        Text(
            text = "${formatPct(destruction)}% · $atkText",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CapitalRaidCard(
    raid: OnlineRaidSnapshot,
    strings: CoreStrings,
    extraNames: Map<String, String>,
    now: Long,
) {
    val palette = ClashTheme.colors
    val participatedHistory = remember(raid.recentSeasons) {
        raid.recentSeasons.filter { it.playerAttacksUsed > 0 }
    }
    if (!raid.isOngoing && raid.playerAttacksUsed == 0) {
        if (participatedHistory.isEmpty()) return
        ClashCard {
            SectionHeaderRow(
                title = stringResource(R.string.raid_title),
                accentColor = palette.textSecondary,
                assetName = ArmyCatalog.ICON_RAID_ATTACK,
                fallbackIconRes = R.drawable.ic_coc_nav_war,
            )
            RaidDistrictsAndHistorySection(
                currentDistricts = emptyList(),
                recentSeasons = participatedHistory,
                strings = strings,
                extraNames = extraNames,
            )
        }
        return
    }

    val stateLabel = when (raid.state) {
        "ongoing" -> stringResource(R.string.raid_state_ongoing)
        "ended" -> stringResource(R.string.raid_state_ended)
        else -> stringResource(R.string.raid_state_none)
    }
    val stateColor = when (raid.state) {
        "ongoing" -> if (palette.isDark) ClashEmeraldBright else ClashEmerald
        "ended" -> if (palette.isDark) ClashGoldBright else ClashGold
        else -> palette.textSecondary
    }

    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.raid_title),
            accentColor = stateColor,
            assetName = ArmyCatalog.ICON_RAID_ATTACK,
            fallbackIconRes = R.drawable.ic_coc_nav_war,
            badgeText = stateLabel,
            badgeColor = stateColor,
        )

        if (raid.state == "none") {
            Text(
                text = stringResource(R.string.raid_state_none),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            if (participatedHistory.isNotEmpty()) {
                RaidDistrictsAndHistorySection(
                    currentDistricts = emptyList(),
                    recentSeasons = participatedHistory,
                    strings = strings,
                    extraNames = extraNames,
                )
            }
            return@ClashCard
        }

        if (raid.isOngoing && raid.endTime != null && raid.endTime > now) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_clock),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.raid_time_left),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
                Text(
                    text = strings.formatShortTimeLeft(raid.endTime - now),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                )
            }
        }

        val total = maxOf(raid.playerAttacksTotal, raid.playerAttacksUsed)
        val bonusCount = (raid.playerBonusAttackLimit ?: 0).coerceAtLeast(0)
        val lootText = strings.formatCompactNumber(raid.playerLooted)

        if (total > 0) {
            val progress = (raid.playerAttacksUsed.toFloat() / total).coerceIn(0f, 1f)
            val done = raid.playerAttacksUsed >= total
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.raid_my_progress, raid.playerAttacksUsed, total, lootText),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (bonusCount > 0) {
                        val bonusColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald
                        MicroPill(
                            text = stringResource(R.string.raid_bonus_attacks, bonusCount),
                            bgColor = bonusColor.copy(alpha = 0.14f),
                            textColor = bonusColor,
                            iconRes = R.drawable.ic_spark,
                        )
                    }
                }
                ClashProgressBar(
                    progress = progress,
                    topColor = if (done) {
                        if (palette.isDark) ClashEmeraldBright else ClashEmerald
                    } else {
                        if (palette.isDark) ClashGoldBright else ClashGold
                    },
                    height = 6.dp,
                )
            }
        } else {
            Text(
                text = if (raid.isOngoing) {
                    stringResource(R.string.raid_no_attacks_ongoing)
                } else {
                    stringResource(R.string.raid_did_not_participate)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }

        Text(
            text = stringResource(
                R.string.raid_clan_summary,
                raid.raidsCompleted,
                raid.enemyDistrictsDestroyed,
                strings.formatCompactNumber(raid.capitalTotalLoot),
            ),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
        )

        if (raid.estimatedMedals > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardInnerBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssetArtworkIcon(
                    assetName = ArmyCatalog.ICON_RAID_MEDALS,
                    fallbackRes = R.drawable.ic_spark,
                    size = 18.dp,
                )
                Text(
                    text = stringResource(R.string.raid_est_medals, raid.estimatedMedals),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                    modifier = Modifier.weight(1f),
                )
                if (raid.participantsCount > 0) {
                    Text(
                        text = stringResource(R.string.raid_raiders_count, raid.participantsCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                    )
                }
            }
        }

        RaidDistrictsAndHistorySection(
            currentDistricts = raid.currentDistricts,
            recentSeasons = participatedHistory,
            strings = strings,
            extraNames = extraNames,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClanInfoCard(
    clan: OnlineClan?,
    strings: CoreStrings,
    extraNames: Map<String, String>,
) {
    val palette = ClashTheme.colors
    ClashCard {
        SectionHeaderRow(
            title = stringResource(R.string.clan_card_title),
            accentColor = ClashRoyalBlue,
            assetName = ArmyCatalog.ICON_LEAGUE_MEDALS,
            fallbackIconRes = R.drawable.ic_shield,
        )
        if (clan == null) {
            Text(
                text = stringResource(R.string.clan_none),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            return@ClashCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RemoteBadgeImage(
                url = clan.badgeUrl,
                assetFallbackName = GameIds.TOWN_HALL.toString(),
                fallbackRes = R.drawable.ic_shield,
                size = 42.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = clan.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val role = clan.roleLabel(strings)
                val sub = listOfNotNull(
                    clan.tag,
                    stringResource(R.string.player_lv_fmt, clan.level),
                    role.takeIf { it.isNotEmpty() },
                ).joinToString(" · ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val localizedLeague = clan.warLeague?.let { ExtraNames.resolve(extraNames, it) }
        val stats: List<Triple<String, String, Pair<Int, String?>>> = listOfNotNull(
            localizedLeague?.let { Triple(stringResource(R.string.clan_stat_league), it, R.drawable.ic_trophy to ArmyCatalog.ICON_CWL) },
            clan.membersCount?.let { Triple(stringResource(R.string.clan_stat_members), "$it / 50", R.drawable.ic_people to ArmyCatalog.ICON_XP) },
            clan.warWinStreak?.let { streak ->
                val txt = if (clan.warWins != null) {
                    stringResource(R.string.clan_stat_streak_wins, streak, clan.warWins)
                } else streak.toString()
                Triple(stringResource(R.string.clan_stat_streak), txt, R.drawable.ic_flame to ArmyCatalog.ICON_WAR_STAR)
            },
            clan.capitalHallLevel?.let {
                Triple(stringResource(R.string.clan_stat_capital), stringResource(R.string.player_lv_fmt, it), R.drawable.ic_shield to ArmyCatalog.ICON_CAPITAL_HALL)
            },
        )
        if (stats.isNotEmpty()) {
            ClashDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { (k, v, iconPair) ->
                            StatMiniBox(
                                label = k,
                                value = v,
                                iconRes = iconPair.first,
                                assetName = iconPair.second,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    assetName: String? = null,
) {
    val palette = ClashTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardInnerBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (assetName != null) {
                AssetArtworkIcon(
                    assetName = assetName,
                    fallbackRes = iconRes ?: R.drawable.ic_info,
                    size = 15.dp,
                    tintFallback = palette.textSecondary,
                )
            } else if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatPct(value: Double): String {
    val clamped = value.coerceIn(0.0, 100.0)
    return if (clamped % 1.0 == 0.0) clamped.toInt().toString()
    else String.format(Locale.US, "%.1f", clamped)
}

internal fun formatNumber(value: Number): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)
