package com.kuswa.clashtimer.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.ArmyReadinessChecker
import com.kuswa.clashtimer.core.BaseLayoutItem
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.GameCatalogLoader
import com.kuswa.clashtimer.core.LibraryFavorites
import com.kuswa.clashtimer.core.LibraryMetaResponse
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.ReadinessLevel
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.data.LibraryApiClient
import com.kuswa.clashtimer.data.RemoteImageCache
import com.kuswa.clashtimer.ui.theme.ClashCrimson
import com.kuswa.clashtimer.ui.theme.ClashCrimsonBright
import com.kuswa.clashtimer.ui.theme.ClashEmerald
import com.kuswa.clashtimer.ui.theme.ClashEmeraldBright
import com.kuswa.clashtimer.ui.theme.ClashGold
import com.kuswa.clashtimer.ui.theme.ClashGoldBright
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlue
import com.kuswa.clashtimer.ui.theme.ClashRoyalBlueBright
import com.kuswa.clashtimer.ui.theme.ClashTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class LibrarySubTab { BASES, ARMIES, SAVED }

private data class DetailTarget(
    val base: BaseLayoutItem? = null,
    val army: ArmyCompItem? = null,
    val autoPlayVideo: Boolean = false,
)

@Composable
fun LibrarySection(
    accounts: Accounts,
    state: AppState?,
    settings: AppSettings,
    favorites: LibraryFavorites,
    langZh: Boolean,
    onToggleFavoriteBase: (BaseLayoutItem) -> Unit,
    onToggleFavoriteArmy: (ArmyCompItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    val catalog = remember(context) { ArmyCatalog.get(context) }

    val onlinePlayer = state?.online?.player
    val export = state?.export
    val gameCatalog = remember(context) { GameCatalogLoader.get(context) }
    val playerHomeTh = onlinePlayer?.townHallLevel ?: export?.townHallLevel
    val playerBuilderBh = onlinePlayer?.builderHallLevel ?: export?.builderHallLevel
    val defaultRegion = remember(context, langZh) { ClashDeepLinkLauncher.defaultRegion(context, langZh) }

    var subTab by rememberSaveable { mutableStateOf(LibrarySubTab.BASES) }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        delay(320)
        debouncedQuery = searchQuery.trim()
    }

    // Track active account changes to auto-initialize TH filter once per account switch
    var lastAccountTag by rememberSaveable { mutableStateOf<String?>(null) }
    var baseVillage by rememberSaveable { mutableStateOf("home") }
    var baseRegion by rememberSaveable { mutableStateOf(defaultRegion) }
    var baseThFilter by rememberSaveable { mutableIntStateOf(playerHomeTh ?: 0) }
    var baseCategory by rememberSaveable { mutableStateOf("all") }
    var baseTag by rememberSaveable { mutableStateOf("all") }
    var baseProOnly by rememberSaveable { mutableStateOf(false) }
    var baseSort by rememberSaveable { mutableStateOf("recommended") }
    var baseHasVideo by rememberSaveable { mutableStateOf(false) }

    var armyThFilter by rememberSaveable { mutableIntStateOf(playerHomeTh ?: 0) }
    var armyStyle by rememberSaveable { mutableStateOf("all") }
    var armyScenario by rememberSaveable { mutableStateOf("all") }
    var armyDifficulty by rememberSaveable { mutableIntStateOf(0) }
    var armyUnit by rememberSaveable { mutableStateOf("all") }
    var armyProOnly by rememberSaveable { mutableStateOf(false) }
    var armySort by rememberSaveable { mutableStateOf("recommended") }
    var armyHasVideo by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(accounts.current, playerHomeTh) {
        if (accounts.current != lastAccountTag) {
            lastAccountTag = accounts.current
            if (playerHomeTh != null && playerHomeTh >= 4) {
                baseThFilter = if (baseVillage == "builder") (playerBuilderBh ?: 0) else playerHomeTh
                armyThFilter = playerHomeTh
            }
        }
    }

    var meta by remember { mutableStateOf<LibraryMetaResponse?>(null) }
    var bases by remember { mutableStateOf<List<BaseLayoutItem>>(emptyList()) }
    var basesHasMore by remember { mutableStateOf(false) }
    var basesOffset by remember { mutableIntStateOf(0) }
    var basesLoading by remember { mutableStateOf(false) }
    var basesError by remember { mutableStateOf<String?>(null) }

    var armies by remember { mutableStateOf<List<ArmyCompItem>>(emptyList()) }
    var armiesHasMore by remember { mutableStateOf(false) }
    var armiesOffset by remember { mutableIntStateOf(0) }
    var armiesLoading by remember { mutableStateOf(false) }
    var armiesError by remember { mutableStateOf<String?>(null) }

    var refreshNonce by remember { mutableIntStateOf(0) }
    var forceRefreshNext by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var activeDetail by remember { mutableStateOf<DetailTarget?>(null) }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(3600)
            feedbackBanner = null
        }
    }

    LaunchedEffect(refreshNonce) {
        LibraryApiClient.fetchMeta(
            context = context,
            settings = settings.online,
            forceRefresh = forceRefreshNext,
        ).onSuccess { meta = it }
    }

    // Fetch Bases when on BASES tab or filters change
    LaunchedEffect(
        subTab,
        baseThFilter,
        baseVillage,
        baseRegion,
        baseCategory,
        baseTag,
        baseProOnly,
        debouncedQuery,
        baseHasVideo,
        baseSort,
        langZh,
        refreshNonce,
    ) {
        if (subTab != LibrarySubTab.BASES) return@LaunchedEffect
        basesLoading = true
        basesError = null
        val force = forceRefreshNext
        forceRefreshNext = false
        LibraryApiClient.fetchBases(
            context = context,
            settings = settings.online,
            th = baseThFilter.takeIf { it > 0 },
            village = baseVillage,
            region = baseRegion,
            category = baseCategory.takeIf { it != "all" },
            tag = baseTag.takeIf { it != "all" },
            tier = if (baseProOnly) "pro" else null,
            q = debouncedQuery.takeIf { it.isNotEmpty() },
            hasVideo = baseHasVideo,
            sort = baseSort,
            lang = if (langZh) "zh" else "en",
            limit = 20,
            offset = 0,
            forceRefresh = force,
        ).onSuccess { res ->
            bases = res.items
            basesHasMore = res.hasMore
            basesOffset = res.nextOffset
        }.onFailure { err ->
            basesError = err.message ?: "Network error"
        }
        basesLoading = false
    }

    // Fetch Armies when on ARMIES tab or filters change
    LaunchedEffect(
        subTab,
        armyThFilter,
        armyStyle,
        armyScenario,
        armyDifficulty,
        armyUnit,
        armyProOnly,
        debouncedQuery,
        armyHasVideo,
        armySort,
        langZh,
        refreshNonce,
    ) {
        if (subTab != LibrarySubTab.ARMIES) return@LaunchedEffect
        armiesLoading = true
        armiesError = null
        val force = forceRefreshNext
        forceRefreshNext = false
        LibraryApiClient.fetchArmies(
            context = context,
            settings = settings.online,
            th = armyThFilter.takeIf { it > 0 },
            style = armyStyle.takeIf { it != "all" },
            scenario = armyScenario.takeIf { it != "all" },
            difficulty = armyDifficulty.takeIf { it in 1..3 },
            unit = armyUnit.takeIf { it != "all" },
            tier = if (armyProOnly) "pro" else null,
            q = debouncedQuery.takeIf { it.isNotEmpty() },
            hasVideo = armyHasVideo,
            sort = armySort,
            lang = if (langZh) "zh" else "en",
            limit = 20,
            offset = 0,
            forceRefresh = force,
        ).onSuccess { res ->
            armies = res.items
            armiesHasMore = res.hasMore
            armiesOffset = res.nextOffset
        }.onFailure { err ->
            armiesError = err.message ?: "Network error"
        }
        armiesLoading = false
    }

    activeDetail?.let { target ->
        LibraryDetailDialog(
            base = target.base,
            army = target.army,
            onlinePlayer = onlinePlayer,
            export = export,
            gameCatalog = gameCatalog,
            langZh = langZh,
            isFavorited = when {
                target.base != null -> favorites.isBaseFavorited(target.base.id)
                target.army != null -> favorites.isArmyFavorited(target.army.id)
                else -> false
            },
            preferCnClient = baseRegion == "cn",
            settings = settings.online,
            autoPlayVideo = target.autoPlayVideo,
            onToggleFavorite = {
                target.base?.let(onToggleFavoriteBase)
                target.army?.let(onToggleFavoriteArmy)
            },
            onDismiss = { activeDetail = null },
        )
    }

    val activeSecondaryCount = if (subTab == LibrarySubTab.BASES) {
        listOf(
            baseVillage != "home",
            baseCategory != "all",
            baseTag != "all",
            baseSort != "recommended",
        ).count { it }
    } else if (subTab == LibrarySubTab.ARMIES) {
        listOf(
            armyStyle != "all",
            armyScenario != "all",
            armyDifficulty != 0,
            armyUnit != "all",
            armySort != "recommended",
        ).count { it }
    } else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val savedCount = favorites.baseIds.size + favorites.armyIds.size
                val savedTitle = if (savedCount > 0) {
                    "${stringResource(R.string.library_title_saved)} ($savedCount)"
                } else {
                    stringResource(R.string.library_title_saved)
                }
                ClashSegmentedBar(
                    items = listOf(
                        LibrarySubTab.BASES to stringResource(R.string.library_title_bases),
                        LibrarySubTab.ARMIES to stringResource(R.string.library_title_armies),
                        LibrarySubTab.SAVED to savedTitle,
                    ),
                    selected = subTab,
                    onSelect = { subTab = it },
                )

                if (!feedbackBanner.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ClashEmerald.copy(alpha = 0.16f))
                            .border(0.75.dp, ClashEmerald.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = feedbackBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                        )
                    }
                }
            }
        }

        if (subTab != LibrarySubTab.SAVED) {
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Single compact search + filter + refresh toolbar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompactSearchBar(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = if (subTab == LibrarySubTab.BASES) {
                                if (langZh) "搜索阵型、防三、作者…" else "Search bases, tags, author…"
                            } else {
                                if (langZh) "搜索配兵、根蔓、飞艇、龙…" else "Search armies, Root Rider…"
                            },
                            modifier = Modifier.weight(1f),
                        )

                        val filterActive = filtersExpanded || activeSecondaryCount > 0
                        val filterLabel = when {
                            activeSecondaryCount > 0 -> if (langZh) "筛选·$activeSecondaryCount" else "Filter·$activeSecondaryCount"
                            else -> if (langZh) "筛选" else "Filter"
                        }
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (filterActive) {
                                        (if (palette.isDark) ClashGoldBright else ClashGold).copy(alpha = 0.18f)
                                    } else {
                                        palette.cardBg
                                    },
                                )
                                .border(
                                    width = 0.75.dp,
                                    color = if (filterActive) {
                                        (if (palette.isDark) ClashGoldBright else ClashGold).copy(alpha = 0.5f)
                                    } else {
                                        palette.cardBorder
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { filtersExpanded = !filtersExpanded }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = filterLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (filterActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (filterActive) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textPrimary,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardBg)
                                .border(0.75.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    forceRefreshNext = true
                                    refreshNonce += 1
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "↻",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                            )
                        }
                    }

                    // Single sleek horizontal quick-filter rail
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (subTab == LibrarySubTab.BASES) {
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "国服" else "CN",
                                    selected = baseRegion == "cn",
                                    onClick = { baseRegion = "cn" },
                                    activeTone = ClashButtonTone.EMERALD,
                                )
                            }
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "国际服" else "Global",
                                    selected = baseRegion == "global",
                                    onClick = { baseRegion = "global" },
                                    activeTone = ClashButtonTone.ROYAL_BLUE,
                                )
                            }
                            item {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(16.dp)
                                        .background(palette.cardBorder),
                                )
                            }
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "★ 职业精选" else "★ Pro",
                                    selected = baseProOnly,
                                    onClick = { baseProOnly = !baseProOnly },
                                    activeTone = ClashButtonTone.GOLD,
                                )
                            }
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "有视频" else "Video",
                                    selected = baseHasVideo,
                                    onClick = { baseHasVideo = !baseHasVideo },
                                    activeTone = ClashButtonTone.ROYAL_BLUE,
                                )
                            }
                            val thOptions = if (baseVillage == "builder") {
                                listOf(0, 10, 9, 8, 7, 6, 5, 4)
                            } else {
                                listOf(0, 19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4)
                            }
                            items(thOptions) { th ->
                                val label = when {
                                    th == 0 -> if (langZh) "全部" else "All"
                                    baseVillage == "builder" -> if (langZh) "${th}夜" else "BH$th"
                                    else -> if (langZh) "${th}本" else "TH$th"
                                }
                                ClashChoiceChip(
                                    label = label,
                                    selected = baseThFilter == th,
                                    onClick = { baseThFilter = th },
                                )
                            }
                        } else {
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "★ 职业精选" else "★ Pro",
                                    selected = armyProOnly,
                                    onClick = { armyProOnly = !armyProOnly },
                                    activeTone = ClashButtonTone.GOLD,
                                )
                            }
                            item {
                                ClashChoiceChip(
                                    label = if (langZh) "有视频" else "Video",
                                    selected = armyHasVideo,
                                    onClick = { armyHasVideo = !armyHasVideo },
                                    activeTone = ClashButtonTone.ROYAL_BLUE,
                                )
                            }
                            val thOptions = listOf(0, 19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5)
                            items(thOptions) { th ->
                                ClashChoiceChip(
                                    label = if (th == 0) (if (langZh) "全部" else "All") else (if (langZh) "${th}本" else "TH$th"),
                                    selected = armyThFilter == th,
                                    onClick = { armyThFilter = th },
                                )
                            }
                        }
                    }

                    // Collapsible secondary filter drawer
                    AnimatedVisibility(visible = filtersExpanded) {
                        ClashCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (langZh) "精细筛选" else "Advanced Filters",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                )
                                if (activeSecondaryCount > 0 || baseProOnly || armyProOnly || baseHasVideo || armyHasVideo) {
                                    Text(
                                        text = if (langZh) "重置筛选" else "Reset",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (palette.isDark) ClashGoldBright else ClashGold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                if (subTab == LibrarySubTab.BASES) {
                                                    baseVillage = "home"
                                                    baseCategory = "all"
                                                    baseTag = "all"
                                                    baseProOnly = false
                                                    baseHasVideo = false
                                                    baseSort = "recommended"
                                                } else {
                                                    armyStyle = "all"
                                                    armyScenario = "all"
                                                    armyDifficulty = 0
                                                    armyUnit = "all"
                                                    armyProOnly = false
                                                    armyHasVideo = false
                                                    armySort = "recommended"
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            if (subTab == LibrarySubTab.BASES) {
                                Text(
                                    text = if (langZh) "村庄与排序" else "Village & Sort",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "家乡" else "Home",
                                            selected = baseVillage == "home",
                                            onClick = {
                                                baseVillage = "home"
                                                baseThFilter = playerHomeTh ?: 0
                                            },
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "夜世界" else "BH",
                                            selected = baseVillage == "builder",
                                            onClick = {
                                                baseVillage = "builder"
                                                baseThFilter = playerBuilderBh ?: 0
                                            },
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "权威推荐" else "Recommended",
                                            selected = baseSort == "recommended",
                                            onClick = { baseSort = "recommended" },
                                            activeTone = ClashButtonTone.GOLD,
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "最新" else "Newest",
                                            selected = baseSort == "newest",
                                            onClick = { baseSort = "newest" },
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "热门" else "Popular",
                                            selected = baseSort == "hot",
                                            onClick = { baseSort = "hot" },
                                        )
                                    }
                                }

                                Text(
                                    text = if (langZh) "用途场景" else "Base Purpose",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                val categories = listOf(
                                    "all" to (if (langZh) "全部场景" else "All Types"),
                                    "war_anti3" to (if (langZh) "防三星" else "Anti-3"),
                                    "war_anti2" to (if (langZh) "防二星" else "Anti-2"),
                                    "cwl" to (if (langZh) "联赛" else "CWL"),
                                    "trophy" to (if (langZh) "冲杯" else "Trophy"),
                                    "farming" to (if (langZh) "护资源" else "Farming"),
                                    "hybrid" to (if (langZh) "万金油" else "Hybrid"),
                                    "progress" to (if (langZh) "种树" else "Progress"),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(categories) { (key, label) ->
                                        ClashChoiceChip(
                                            label = label,
                                            selected = baseCategory == key,
                                            onClick = { baseCategory = key },
                                            activeTone = ClashButtonTone.ROYAL_BLUE,
                                        )
                                    }
                                }

                                Text(
                                    text = if (langZh) "战术特征" else "Tactical Traits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                val tacticalTags = listOf(
                                    "all" to (if (langZh) "全部特征" else "Any Trait"),
                                    "防飞龙" to (if (langZh) "防飞龙" else "Anti-Dragon"),
                                    "防根蔓" to (if (langZh) "防根蔓" else "Anti-Root"),
                                    "防电龙" to (if (langZh) "防电龙" else "Anti-EDrag"),
                                    "回字阵" to (if (langZh) "回字阵" else "Ring"),
                                    "引导阵" to (if (langZh) "引导阵" else "Teaser"),
                                    "孤岛阵" to (if (langZh) "孤岛阵" else "Island"),
                                    "双毒塔" to (if (langZh) "双毒塔" else "Poison"),
                                    "隐身塔" to (if (langZh) "隐身塔" else "Invis"),
                                    "护黑水" to (if (langZh) "护黑水" else "Dark Elixir"),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(tacticalTags) { (key, label) ->
                                        ClashChoiceChip(
                                            label = label,
                                            selected = baseTag == key,
                                            onClick = { baseTag = key },
                                            activeTone = ClashButtonTone.EMERALD,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (langZh) "排序与场景" else "Sort & Scenario",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "权威推荐" else "Recommended",
                                            selected = armySort == "recommended",
                                            onClick = { armySort = "recommended" },
                                            activeTone = ClashButtonTone.GOLD,
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "最新" else "Newest",
                                            selected = armySort == "newest",
                                            onClick = { armySort = "newest" },
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "最热" else "Popular",
                                            selected = armySort == "hot",
                                            onClick = { armySort = "hot" },
                                        )
                                    }
                                    val scenarios = listOf(
                                        "all" to (if (langZh) "全部场景" else "Any Mode"),
                                        "war" to (if (langZh) "部落战" else "War"),
                                        "trophy" to (if (langZh) "冲杯" else "Trophy"),
                                        "farming" to (if (langZh) "打鱼" else "Farming"),
                                    )
                                    items(scenarios) { (key, label) ->
                                        ClashChoiceChip(
                                            label = label,
                                            selected = armyScenario == key,
                                            onClick = { armyScenario = key },
                                        )
                                    }
                                }

                                Text(
                                    text = if (langZh) "进攻流派" else "Attack Style",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                val styles = listOf(
                                    "all" to (if (langZh) "全部流派" else "All Styles"),
                                    "air" to (if (langZh) "空军" else "Air"),
                                    "spam" to (if (langZh) "平推" else "Spam"),
                                    "smash" to (if (langZh) "推进" else "Smash"),
                                    "blimp" to (if (langZh) "飞艇" else "Blimp"),
                                    "queen_charge" to (if (langZh) "天女" else "Queen Charge"),
                                    "hybrid" to (if (langZh) "矿猪" else "Hybrid"),
                                    "ground" to (if (langZh) "地面" else "Ground"),
                                    "farming" to (if (langZh) "打鱼" else "Farming"),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(styles) { (key, label) ->
                                        ClashChoiceChip(
                                            label = label,
                                            selected = armyStyle == key,
                                            onClick = { armyStyle = key },
                                            activeTone = ClashButtonTone.ROYAL_BLUE,
                                        )
                                    }
                                }

                                Text(
                                    text = if (langZh) "核心兵种与上手难度" else "Core Unit & Difficulty",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                val units = listOf(
                                    "all" to (if (langZh) "全部兵种" else "Any Unit"),
                                    "Dragon" to (if (langZh) "飞龙" else "Dragon"),
                                    "Root Rider" to (if (langZh) "根蔓" else "Root Rider"),
                                    "Electro Dragon" to (if (langZh) "雷龙" else "EDrag"),
                                    "Yeti" to (if (langZh) "雪怪" else "Yeti"),
                                    "Thrower" to (if (langZh) "巨矛" else "Thrower"),
                                    "Witch" to (if (langZh) "女巫" else "Witch"),
                                    "Hog Rider" to (if (langZh) "野猪" else "Hog"),
                                    "Miner" to (if (langZh) "矿工" else "Miner"),
                                    "Balloon" to (if (langZh) "气球" else "Loon"),
                                    "Goblin" to (if (langZh) "哥布林" else "Goblin"),
                                    "P.E.K.K.A" to (if (langZh) "皮卡" else "PEKKA"),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(units) { (key, label) ->
                                        ClashChoiceChip(
                                            label = label,
                                            selected = armyUnit == key,
                                            onClick = { armyUnit = key },
                                            activeTone = ClashButtonTone.GOLD,
                                        )
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "全部难度" else "Any Diff",
                                            selected = armyDifficulty == 0,
                                            onClick = { armyDifficulty = 0 },
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "上手 ★" else "Easy ★",
                                            selected = armyDifficulty == 1,
                                            onClick = { armyDifficulty = 1 },
                                            activeTone = ClashButtonTone.EMERALD,
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "常规 ★★" else "Med ★★",
                                            selected = armyDifficulty == 2,
                                            onClick = { armyDifficulty = 2 },
                                            activeTone = ClashButtonTone.EMERALD,
                                        )
                                    }
                                    item {
                                        ClashChoiceChip(
                                            label = if (langZh) "进阶 ★★★" else "Hard ★★★",
                                            selected = armyDifficulty == 3,
                                            onClick = { armyDifficulty = 3 },
                                            activeTone = ClashButtonTone.EMERALD,
                                        )
                                    }
                                }
                            }

                            meta?.let { m ->
                                Text(
                                    text = if (langZh) {
                                        "库内 ${m.totalBases} 阵型（国服 ${m.cnBases} / 国际 ${m.globalBases}）· ${m.totalArmies} 配兵 · ${m.totalVideos} 原视频"
                                    } else {
                                        "${m.totalBases} bases (${m.cnBases} CN / ${m.globalBases} Global) · ${m.totalArmies} armies · ${m.totalVideos} videos"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        when (subTab) {
            LibrarySubTab.BASES -> {
                if (basesLoading && bases.isEmpty()) {
                    item(key = "bases_loading") { LoadingCard(langZh) }
                } else if (basesError != null && bases.isEmpty()) {
                    item(key = "bases_err") {
                        ErrorRetryCard(
                            error = basesError!!,
                            langZh = langZh,
                            onRetry = {
                                forceRefreshNext = true
                                refreshNonce += 1
                            },
                        )
                    }
                } else if (bases.isEmpty()) {
                    item(key = "bases_empty") {
                        ClashCard {
                            Text(
                                text = if (baseRegion == "cn") {
                                    if (langZh) "国服暂未收录当前条件下的阵型（如低本/夜世界），国际服已有完整数据。" else "No CN bases match current filters; switch to Global to see more."
                                } else {
                                    if (langZh) "当前筛选下暂无阵型，试试放宽条件或重置筛选" else "No bases match current filters."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                            if (baseRegion == "cn") {
                                ClashButton(
                                    onClick = { baseRegion = "global" },
                                    tone = ClashButtonTone.ROYAL_BLUE,
                                    compact = true,
                                ) {
                                    Text(if (langZh) "切换到国际服查看" else "Switch to Global")
                                }
                            }
                        }
                    }
                } else {
                    items(bases, key = { it.id }) { item ->
                        BaseCard(
                            item = item,
                            langZh = langZh,
                            isFavorited = favorites.isBaseFavorited(item.id),
                            onOpenDetail = { autoVideo ->
                                activeDetail = DetailTarget(base = item, autoPlayVideo = autoVideo)
                            },
                            onCopyLayout = {
                                val res = ClashDeepLinkLauncher.copyAndOpenBase(context, item)
                                feedbackBanner = res.localizedMessage(langZh)
                                scope.launch {
                                    LibraryApiClient.reportEvent(settings.online, "base", item.id, "copy")
                                }
                            },
                            onToggleFavorite = { onToggleFavoriteBase(item) },
                        )
                    }
                    if (basesHasMore) {
                        item(key = "bases_more") {
                            LoadMoreButton(
                                loading = basesLoading,
                                langZh = langZh,
                                onClick = {
                                    scope.launch {
                                        basesLoading = true
                                        LibraryApiClient.fetchBases(
                                            context = context,
                                            settings = settings.online,
                                            th = baseThFilter.takeIf { it > 0 },
                                            village = baseVillage,
                                            region = baseRegion,
                                            category = baseCategory.takeIf { it != "all" },
                                            tag = baseTag.takeIf { it != "all" },
                                            tier = if (baseProOnly) "pro" else null,
                                            q = debouncedQuery.takeIf { it.isNotEmpty() },
                                            hasVideo = baseHasVideo,
                                            sort = baseSort,
                                            lang = if (langZh) "zh" else "en",
                                            limit = 20,
                                            offset = basesOffset,
                                        ).onSuccess { res ->
                                            val existing = bases.map { it.id }.toSet()
                                            bases = bases + res.items.filter { it.id !in existing }
                                            basesHasMore = res.hasMore
                                            basesOffset = res.nextOffset
                                        }
                                        basesLoading = false
                                    }
                                },
                            )
                        }
                    }
                }
            }

            LibrarySubTab.ARMIES -> {
                if (armiesLoading && armies.isEmpty()) {
                    item(key = "armies_loading") { LoadingCard(langZh) }
                } else if (armiesError != null && armies.isEmpty()) {
                    item(key = "armies_err") {
                        ErrorRetryCard(
                            error = armiesError!!,
                            langZh = langZh,
                            onRetry = {
                                forceRefreshNext = true
                                refreshNonce += 1
                            },
                        )
                    }
                } else if (armies.isEmpty()) {
                    item(key = "armies_empty") {
                        EmptyStateCard(
                            message = if (langZh) "当前筛选下暂无配兵方案，试试切换「全部」或放宽流派筛选" else "No armies match current filters.",
                        )
                    }
                } else {
                    items(armies, key = { it.id }) { item ->
                        ArmyCard(
                            item = item,
                            onlinePlayer = onlinePlayer,
                            export = export,
                            catalog = catalog,
                            gameCatalog = gameCatalog,
                            langZh = langZh,
                            isFavorited = favorites.isArmyFavorited(item.id),
                            onOpenDetail = { autoVideo ->
                                activeDetail = DetailTarget(army = item, autoPlayVideo = autoVideo)
                            },
                            onCopyArmy = {
                                val res = ClashDeepLinkLauncher.copyAndOpenArmy(context, item, baseRegion == "cn")
                                feedbackBanner = res.localizedMessage(langZh)
                                scope.launch {
                                    LibraryApiClient.reportEvent(settings.online, "army", item.id, "copy")
                                }
                            },
                            onToggleFavorite = { onToggleFavoriteArmy(item) },
                        )
                    }
                    if (armiesHasMore) {
                        item(key = "armies_more") {
                            LoadMoreButton(
                                loading = armiesLoading,
                                langZh = langZh,
                                onClick = {
                                    scope.launch {
                                        armiesLoading = true
                                        LibraryApiClient.fetchArmies(
                                            context = context,
                                            settings = settings.online,
                                            th = armyThFilter.takeIf { it > 0 },
                                            style = armyStyle.takeIf { it != "all" },
                                            scenario = armyScenario.takeIf { it != "all" },
                                            difficulty = armyDifficulty.takeIf { it in 1..3 },
                                            unit = armyUnit.takeIf { it != "all" },
                                            tier = if (armyProOnly) "pro" else null,
                                            q = debouncedQuery.takeIf { it.isNotEmpty() },
                                            hasVideo = armyHasVideo,
                                            sort = armySort,
                                            lang = if (langZh) "zh" else "en",
                                            limit = 20,
                                            offset = armiesOffset,
                                        ).onSuccess { res ->
                                            val existing = armies.map { it.id }.toSet()
                                            armies = armies + res.items.filter { it.id !in existing }
                                            armiesHasMore = res.hasMore
                                            armiesOffset = res.nextOffset
                                        }
                                        armiesLoading = false
                                    }
                                },
                            )
                        }
                    }
                }
            }

            LibrarySubTab.SAVED -> {
                if (favorites.savedBases.isEmpty() && favorites.savedArmies.isEmpty()) {
                    item(key = "saved_empty") {
                        EmptyStateCard(
                            message = if (langZh) "还没有收藏阵型或配兵，点击卡片上的「☆」即可离线保存。" else "No saved bases or armies yet. Tap ☆ on any card to save it offline.",
                        )
                    }
                } else {
                    if (favorites.savedBases.isNotEmpty()) {
                        item(key = "saved_bases_hdr") {
                            SectionHeaderRow(
                                title = if (langZh) "已收藏阵型" else "Saved Bases",
                                badgeText = favorites.savedBases.size.toString(),
                                fallbackIconRes = R.drawable.ic_cat_building,
                            )
                        }
                        items(favorites.savedBases, key = { "saved_b_${it.id}" }) { item ->
                            BaseCard(
                                item = item,
                                langZh = langZh,
                                isFavorited = true,
                                onOpenDetail = { autoVideo ->
                                    activeDetail = DetailTarget(base = item, autoPlayVideo = autoVideo)
                                },
                                onCopyLayout = {
                                    val res = ClashDeepLinkLauncher.copyAndOpenBase(context, item)
                                    feedbackBanner = res.localizedMessage(langZh)
                                },
                                onToggleFavorite = { onToggleFavoriteBase(item) },
                            )
                        }
                    }
                    if (favorites.savedArmies.isNotEmpty()) {
                        item(key = "saved_armies_hdr") {
                            SectionHeaderRow(
                                title = if (langZh) "已收藏配兵" else "Saved Armies",
                                badgeText = favorites.savedArmies.size.toString(),
                                fallbackIconRes = R.drawable.ic_coc_nav_army,
                            )
                        }
                        items(favorites.savedArmies, key = { "saved_a_${it.id}" }) { item ->
                            ArmyCard(
                                item = item,
                                onlinePlayer = onlinePlayer,
                                export = export,
                                catalog = catalog,
                                gameCatalog = gameCatalog,
                                langZh = langZh,
                                isFavorited = true,
                                onOpenDetail = { autoVideo ->
                                    activeDetail = DetailTarget(army = item, autoPlayVideo = autoVideo)
                                },
                                onCopyArmy = {
                                    val res = ClashDeepLinkLauncher.copyAndOpenArmy(context, item, baseRegion == "cn")
                                    feedbackBanner = res.localizedMessage(langZh)
                                },
                                onToggleFavorite = { onToggleFavoriteArmy(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val palette = ClashTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardBg)
            .border(0.75.dp, palette.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                ),
                cursorBrush = SolidColor(if (palette.isDark) ClashGoldBright else ClashGold),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Text(
                text = "✕",
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onValueChange("") }
                    .padding(4.dp),
            )
        }
    }
}

@Composable
private fun BaseCard(
    item: BaseLayoutItem,
    langZh: Boolean,
    isFavorited: Boolean,
    onOpenDetail: (Boolean) -> Unit,
    onCopyLayout: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    val hasExactVideo = item.primaryVideo != null && item.videoMatchType == "exact"

    var retryNonce by remember(item.imageUrl, item.fallbackImageUrl) { mutableIntStateOf(0) }
    var previewBmp by remember(item.imageUrl, item.fallbackImageUrl) {
        mutableStateOf<Bitmap?>(RemoteImageCache.getPreviewMemoryCached(item.imageUrl, item.fallbackImageUrl))
    }
    val hasAnyImage = !item.imageUrl.isNullOrBlank() || !item.fallbackImageUrl.isNullOrBlank()
    var imageLoading by remember(item.imageUrl, item.fallbackImageUrl) {
        mutableStateOf(hasAnyImage && previewBmp == null)
    }
    var imageFailed by remember(item.imageUrl, item.fallbackImageUrl) { mutableStateOf(false) }

    LaunchedEffect(item.imageUrl, item.fallbackImageUrl, retryNonce) {
        val url = item.imageUrl
        val fallbackUrl = item.fallbackImageUrl
        if (url.isNullOrBlank() && fallbackUrl.isNullOrBlank()) {
            imageLoading = false
            imageFailed = false
            return@LaunchedEffect
        }
        if (previewBmp != null) {
            imageLoading = false
            imageFailed = false
            return@LaunchedEffect
        }
        imageLoading = true
        imageFailed = false
        val loaded = RemoteImageCache.getOrLoadPreview(
            context = context,
            url = url,
            maxWidthPx = 960,
            fallbackUrl = fallbackUrl,
        )
        previewBmp = loaded
        imageLoading = false
        imageFailed = loaded == null
    }

    ClashCard(
        modifier = Modifier.clickable { onOpenDetail(false) },
        contentPadding = PaddingValues(0.dp),
    ) {
        // Full-bleed edge-to-edge 16:9 base preview image
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(palette.slotBg),
            contentAlignment = Alignment.Center,
        ) {
            if (previewBmp != null) {
                Image(
                    bitmap = previewBmp!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                            ),
                        ),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.townHallIcon(item.thLevel),
                        fallbackRes = R.drawable.ic_cat_building,
                        size = 44.dp,
                    )
                    when {
                        imageLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                                Text(
                                    text = if (langZh) "加载阵型图…" else "Loading preview…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        imageFailed -> {
                            ClashBadge(
                                text = if (langZh) "点击重试加载图片" else "Tap to retry image",
                                bgColor = ClashCrimson.copy(alpha = 0.22f),
                                textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                modifier = Modifier.clickable { retryNonce += 1 },
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Top-left compact TH + Region pills
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ClashBadge(
                    text = if (item.village == "builder") "BH${item.thLevel}" else (if (langZh) "${item.thLevel}本" else "TH${item.thLevel}"),
                    bgColor = Color.Black.copy(alpha = 0.64f),
                    textColor = ClashGoldBright,
                )
                ClashBadge(
                    text = if (item.region == "cn") (if (langZh) "国服" else "CN") else (if (langZh) "国际服" else "Global"),
                    bgColor = Color.Black.copy(alpha = 0.64f),
                    textColor = if (item.region == "cn") ClashEmeraldBright else ClashRoyalBlueBright,
                )
                if (item.qualityTier == "pro") {
                    ClashBadge(
                        text = if (langZh) "★ 职业精选" else "★ Pro",
                        bgColor = ClashGold.copy(alpha = 0.88f),
                        textColor = Color.Black,
                    )
                }
            }

            // Top-right circular favorite button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isFavorited) "★" else "☆",
                    fontSize = 15.sp,
                    color = if (isFavorited) ClashGoldBright else Color.White,
                )
            }

            // Bottom-left verified video pill ONLY when exact video exists
            if (hasExactVideo) {
                ClashBadge(
                    text = if (langZh) "▶ 实测视频" else "▶ Video",
                    bgColor = ClashRoyalBlue.copy(alpha = 0.88f),
                    textColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clickable { onOpenDetail(true) },
                )
            }
        }

        // Card body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.localizedTitle(langZh),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val dateStr = formatPublishedMonth(item.publishedAt)
                val sourceDisplay = item.sourceLabel.ifBlank { item.authorName }
                val baseMetaText = buildString {
                    append(categoryLabel(item.category, langZh))
                    append(" · ")
                    append(sourceDisplay)
                    if (dateStr.isNotEmpty()) {
                        append(" · ")
                        append(dateStr)
                    }
                }
                Text(
                    text = baseMetaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.tags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(item.tags.take(3)) { tag ->
                            ClashBadge(
                                text = tag,
                                bgColor = palette.slotBg,
                                textColor = palette.textSecondary,
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ClashButton(
                    onClick = onCopyLayout,
                    tone = ClashButtonTone.GOLD,
                    compact = true,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (langZh) "一键复制阵型" else "Copy Base",
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (hasExactVideo) {
                    ClashButton(
                        onClick = { onOpenDetail(true) },
                        tone = ClashButtonTone.ROYAL_BLUE,
                        compact = true,
                    ) {
                        Text(if (langZh) "▶ 看视频" else "▶ Video")
                    }
                }
            }
        }
    }
}

@Composable
private fun ArmyCard(
    item: ArmyCompItem,
    onlinePlayer: OnlinePlayer?,
    export: VillageExport? = null,
    catalog: ArmyCatalog,
    gameCatalog: GameCatalog? = null,
    langZh: Boolean,
    isFavorited: Boolean,
    onOpenDetail: (Boolean) -> Unit,
    onCopyArmy: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val palette = ClashTheme.colors
    val parsed = item.parsedArmy
    val readiness = remember(parsed, onlinePlayer, export, gameCatalog) {
        if (onlinePlayer != null) {
            ArmyReadinessChecker.evaluate(parsed, onlinePlayer, gameCatalog)
        } else {
            ArmyReadinessChecker.evaluateOffline(parsed, export, gameCatalog ?: GameCatalog.EMPTY)
        }
    }
    val hasExactArmyVideo = item.primaryVideo != null && item.videoMatchType == "exact"

    ClashCard(
        modifier = Modifier.clickable { onOpenDetail(false) },
        contentPadding = PaddingValues(14.dp),
    ) {
        // Header Badges Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ClashBadge(
                text = if (langZh) "${item.thLevel}本" else "TH${item.thLevel}",
                bgColor = ClashGold.copy(alpha = 0.16f),
                textColor = if (palette.isDark) ClashGoldBright else ClashGold,
            )
            ClashBadge(
                text = styleLabel(item.style, langZh),
                bgColor = ClashRoyalBlue.copy(alpha = 0.14f),
                textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
            )
            if (item.qualityTier == "pro") {
                ClashBadge(
                    text = if (langZh) "★ 职业" else "★ Pro",
                    bgColor = ClashGold.copy(alpha = 0.24f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                )
            }
            if (item.housingSpace > 0) {
                Text(
                    text = if (langZh) "${item.housingSpace}人口" else "${item.housingSpace}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
            Spacer(Modifier.weight(1f))
            when (readiness.level) {
                ReadinessLevel.READY -> ClashBadge(
                    text = if (langZh) "已就绪" else "Ready",
                    bgColor = ClashEmerald.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                )
                ReadinessLevel.PARTIAL -> ClashBadge(
                    text = if (langZh) "缺${readiness.missing.size}项" else "Miss ${readiness.missing.size}",
                    bgColor = ClashGold.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                )
                ReadinessLevel.LOW -> ClashBadge(
                    text = if (langZh) "缺${readiness.missing.size}项" else "Low",
                    bgColor = ClashCrimson.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                )
                ReadinessLevel.UNKNOWN -> Unit
            }
            if (readiness.matchedActiveSuperTroops.isNotEmpty()) {
                ClashBadge(
                    text = if (langZh) "超级兵已开" else "Super On",
                    bgColor = ClashRoyalBlue.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                )
            }
            if (readiness.underleveled.isNotEmpty()) {
                ClashBadge(
                    text = if (langZh) "${readiness.underleveled.size}低级" else "${readiness.underleveled.size} low",
                    bgColor = ClashGold.copy(alpha = 0.16f),
                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(palette.slotBg)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isFavorited) "★" else "☆",
                    fontSize = 14.sp,
                    color = if (isFavorited) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textSecondary,
                )
            }
        }

        // Title + concise summary
        val cleanTitle = item.localizedTitle(langZh)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val summary = item.localizedSummary(langZh)
            if (summary.isNotBlank() && !summary.equals(cleanTitle, ignoreCase = true)) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.tags.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(item.tags.take(3)) { tag ->
                        ClashBadge(
                            text = tag,
                            bgColor = palette.slotBg,
                            textColor = palette.textSecondary,
                        )
                    }
                }
            }
        }

        // Clash-style Square Unit Tiles
        val previewUnits = remember(parsed) {
            if (parsed == null) emptyList() else (parsed.troops + parsed.spells + parsed.sieges).take(10)
        }
        if (previewUnits.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(previewUnits) { u ->
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.slotBg)
                            .border(0.75.dp, palette.slotBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AssetArtworkIcon(
                            assetName = catalog.iconFor(u.name) ?: "ic_coc_nav_army",
                            fallbackRes = if (u.type == "Spell") R.drawable.ic_cat_spell else R.drawable.ic_cat_troop,
                            size = 28.dp,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 3.5.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = "×${u.count}",
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Footer row: author + actions
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val dateStr = formatPublishedMonth(item.publishedAt)
            val sourceDisplay = item.sourceLabel.ifBlank { item.authorName }
            val armyMetaText = buildString {
                append(sourceDisplay)
                append(" · ")
                append(difficultyLabel(item.difficulty, langZh))
                if (dateStr.isNotEmpty()) {
                    append(" · ")
                    append(dateStr)
                }
            }
            Text(
                text = armyMetaText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (hasExactArmyVideo) {
                ClashButton(
                    onClick = { onOpenDetail(true) },
                    tone = ClashButtonTone.ROYAL_BLUE,
                    compact = true,
                ) {
                    Text(if (langZh) "▶ 视频" else "▶ Video")
                }
            }
            ClashButton(
                onClick = onCopyArmy,
                tone = ClashButtonTone.GOLD,
                compact = true,
            ) {
                Text(
                    text = if (langZh) "一键复制" else "Copy Army",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LoadingCard(langZh: Boolean) {
    val palette = ClashTheme.colors
    ClashCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = if (palette.isDark) ClashGoldBright else ClashGold,
            )
            Text(
                text = if (langZh) "正在加载战术库…" else "Loading tactical library…",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun ErrorRetryCard(error: String, langZh: Boolean, onRetry: () -> Unit) {
    ClashCard {
        Text(
            text = if (langZh) "加载失败：$error" else "Load failed: $error",
            style = MaterialTheme.typography.bodySmall,
            color = ClashCrimson,
        )
        ClashButton(
            onClick = onRetry,
            tone = ClashButtonTone.OAK,
            compact = true,
        ) {
            Text(if (langZh) "重试" else "Retry")
        }
    }
}

@Composable
private fun EmptyStateCard(message: String) {
    val palette = ClashTheme.colors
    ClashCard {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun LoadMoreButton(loading: Boolean, langZh: Boolean, onClick: () -> Unit) {
    ClashButton(
        onClick = onClick,
        enabled = !loading,
        tone = ClashButtonTone.OAK,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (loading) (if (langZh) "加载中…" else "Loading…") else (if (langZh) "加载更多" else "Load More"))
    }
}

private fun difficultyLabel(diff: Int, langZh: Boolean): String = when (diff.coerceIn(1, 3)) {
    1 -> if (langZh) "上手难度 ★" else "Easy"
    3 -> if (langZh) "进阶操作 ★★★" else "Hard"
    else -> if (langZh) "常规操作 ★★" else "Medium"
}

private fun categoryLabel(raw: String, langZh: Boolean): String = when (raw) {
    "war_anti3" -> if (langZh) "部落战防三" else "Anti-3 War"
    "war_anti2" -> if (langZh) "部落战防二" else "Anti-2 War"
    "cwl" -> if (langZh) "联赛阵" else "CWL"
    "trophy" -> if (langZh) "冲杯阵" else "Trophy"
    "farming" -> if (langZh) "护资源" else "Farming"
    "hybrid" -> if (langZh) "万金油" else "Hybrid"
    "progress" -> if (langZh) "种树阵" else "Progress"
    "builder" -> if (langZh) "夜世界" else "Builder"
    else -> raw
}

private fun formatPublishedMonth(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val fmt = SimpleDateFormat("yyyy-MM", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(epochSec * 1000L))
}

private fun styleLabel(raw: String, langZh: Boolean): String = when (raw) {
    "air" -> if (langZh) "空军" else "Air"
    "spam" -> if (langZh) "平推" else "Spam"
    "smash" -> if (langZh) "暴力推进" else "Smash"
    "blimp" -> if (langZh) "飞艇" else "Blimp"
    "queen_charge" -> if (langZh) "天女" else "Queen Charge"
    "hybrid" -> if (langZh) "矿猪" else "Hybrid"
    "farming" -> if (langZh) "打鱼" else "Farming"
    else -> if (langZh) "地面" else "Ground"
}
