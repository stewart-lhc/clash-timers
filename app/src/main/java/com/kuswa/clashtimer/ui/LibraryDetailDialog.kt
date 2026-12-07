package com.kuswa.clashtimer.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.ArmyReadinessChecker
import com.kuswa.clashtimer.core.BaseLayoutItem
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.ParsedUnit
import com.kuswa.clashtimer.core.ReadinessLevel
import com.kuswa.clashtimer.core.VideoDto
import com.kuswa.clashtimer.core.VillageExport
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.ClashDeepLinkLauncher
import com.kuswa.clashtimer.data.GameCatalogLoader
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryDetailDialog(
    base: BaseLayoutItem? = null,
    army: ArmyCompItem? = null,
    onlinePlayer: OnlinePlayer? = null,
    export: VillageExport? = null,
    gameCatalog: GameCatalog? = null,
    langZh: Boolean,
    isFavorited: Boolean,
    preferCnClient: Boolean,
    settings: OnlineSettings,
    autoPlayVideo: Boolean = false,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (base == null && army == null) return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val palette = ClashTheme.colors
    val scope = rememberCoroutineScope()
    val catalog = remember(context) { ArmyCatalog.get(context) }
    val effectiveCatalog = gameCatalog ?: remember(context) { GameCatalogLoader.get(context) }

    val itemType = if (base != null) "base" else "army"
    val itemId = base?.id ?: army?.id.orEmpty()

    var feedbackBanner by remember(itemId) { mutableStateOf<String?>(null) }
    var reportedBroken by remember(itemId) { mutableStateOf(false) }

    val primaryVideo = base?.primaryVideo ?: army?.primaryVideo
    val videoMatchType = base?.videoMatchType ?: army?.videoMatchType ?: "none"
    val hasExactVideo = primaryVideo != null && videoMatchType == "exact"
    val activeVideo: VideoDto? = if (hasExactVideo) primaryVideo else null
    var inlinePlayerActive by remember(itemId) { mutableStateOf(autoPlayVideo && activeVideo != null) }

    DisposableEffect(Unit) {
        onDispose {
            setFullscreenSystemUi(activity, null, false)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasTop)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Minimal crisp top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.slotBg)
                        .border(0.75.dp, palette.cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "←",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                }
                Text(
                    text = base?.localizedTitle(langZh) ?: army?.localizedTitle(langZh).orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isFavorited) ClashGold.copy(alpha = 0.2f) else palette.slotBg)
                        .border(
                            0.75.dp,
                            if (isFavorited) ClashGold else palette.cardBorder,
                            CircleShape,
                        )
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isFavorited) "★" else "☆",
                        fontSize = 16.sp,
                        color = if (isFavorited) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textPrimary,
                    )
                }
            }
            ClashDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!feedbackBanner.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ClashEmerald.copy(alpha = 0.16f))
                            .border(0.75.dp, ClashEmerald.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = feedbackBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // ── Base Preview Section (Pinch-to-Zoom) ──────────────────────────────────────
                if (base != null) {
                    ZoomableBaseImageCard(
                        imageUrl = base.imageUrl,
                        fallbackImageUrl = base.fallbackImageUrl,
                        thLevel = base.thLevel,
                        region = base.region,
                        category = base.category,
                        langZh = langZh,
                    )

                    if (!base.cnShortCode.isNullOrBlank()) {
                        ClashCard(contentPadding = PaddingValues(12.dp)) {
                            Text(
                                text = if (langZh) "国服阵型口令" else "CN Short Code",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = base.cnShortCode,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ClashButton(
                                    onClick = {
                                        ClashDeepLinkLauncher.copyToClipboard(context, "COC CN Layout", base.cnShortCode)
                                        feedbackBanner = if (langZh) "已复制国服口令" else "Copied CN code"
                                    },
                                    tone = ClashButtonTone.OAK,
                                    compact = true,
                                ) {
                                    Text(if (langZh) "仅复制" else "Copy")
                                }
                            }
                        }
                    }

                    val tier = base.qualityTier
                    if (tier == "pro" || base.sourceLabel.isNotBlank() || base.tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (tier == "pro") {
                                ClashBadge(
                                    text = if (langZh) "★ 职业精选" else "★ Pro",
                                    bgColor = ClashGold.copy(alpha = 0.22f),
                                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                            }
                            if (base.sourceLabel.isNotBlank()) {
                                ClashBadge(
                                    text = base.sourceLabel,
                                    bgColor = ClashRoyalBlue.copy(alpha = 0.14f),
                                    textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                                )
                            }
                            for (tag in base.tags.take(8)) {
                                ClashBadge(
                                    text = "#$tag",
                                    bgColor = palette.slotBg,
                                    textColor = palette.textSecondary,
                                )
                            }
                        }
                    }
                }

                // ── Army Breakdown & Account Readiness ──────────────────────────────────────────
                if (army != null) {
                    val parsed = army.parsedArmy
                    val readiness = remember(parsed, onlinePlayer, export, effectiveCatalog) {
                        if (onlinePlayer != null) {
                            ArmyReadinessChecker.evaluate(parsed, onlinePlayer, effectiveCatalog)
                        } else {
                            ArmyReadinessChecker.evaluateOffline(parsed, export, effectiveCatalog)
                        }
                    }

                    ClashCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            ClashBadge(
                                text = if (langZh) "${army.thLevel}本" else "TH${army.thLevel}",
                                bgColor = ClashGold.copy(alpha = 0.16f),
                                textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                            )
                            if (army.qualityTier == "pro") {
                                ClashBadge(
                                    text = if (langZh) "★ 职业精选" else "★ Pro",
                                    bgColor = ClashGold.copy(alpha = 0.24f),
                                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                            }
                            if (army.housingSpace > 0) {
                                ClashBadge(
                                    text = if (langZh) "${army.housingSpace}人口" else "${army.housingSpace} space",
                                    bgColor = palette.slotBg,
                                    textColor = palette.textPrimary,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            when (readiness.level) {
                                ReadinessLevel.READY -> ClashBadge(
                                    text = if (langZh) "本村兵种/装备齐全" else "Village Ready",
                                    bgColor = ClashEmerald.copy(alpha = 0.16f),
                                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                                )
                                ReadinessLevel.PARTIAL, ReadinessLevel.LOW -> ClashBadge(
                                    text = if (langZh) "缺 ${readiness.missing.size} 项未解锁" else "Missing ${readiness.missing.size}",
                                    bgColor = ClashCrimson.copy(alpha = 0.16f),
                                    textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                )
                                ReadinessLevel.UNKNOWN -> Unit
                            }
                        }

                        if (army.tags.isNotEmpty() || army.sourceLabel.isNotBlank()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (army.sourceLabel.isNotBlank()) {
                                    ClashBadge(
                                        text = army.sourceLabel,
                                        bgColor = ClashRoyalBlue.copy(alpha = 0.14f),
                                        textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                                    )
                                }
                                for (tag in army.tags.take(8)) {
                                    ClashBadge(
                                        text = "#$tag",
                                        bgColor = palette.slotBg,
                                        textColor = palette.textSecondary,
                                    )
                                }
                            }
                        }

                        if (readiness.matchedActiveSuperTroops.isNotEmpty() || readiness.underleveled.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (readiness.matchedActiveSuperTroops.isNotEmpty()) {
                                    ClashBadge(
                                        text = if (langZh) "超级兵已激活" else "Super Troop Active",
                                        bgColor = ClashRoyalBlue.copy(alpha = 0.16f),
                                        textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                                    )
                                }
                                if (readiness.underleveled.isNotEmpty()) {
                                    ClashBadge(
                                        text = if (langZh) "${readiness.underleveled.size}项等级偏低" else "${readiness.underleveled.size} underleveled",
                                        bgColor = ClashGold.copy(alpha = 0.18f),
                                        textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                    )
                                }
                            }
                        }

                        if (readiness.missing.isNotEmpty()) {
                            Text(
                                text = (if (langZh) "待解锁：" else "Missing: ") +
                                    readiness.missing.joinToString(" · ") { catalog.displayName(it.name, langZh) },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                            )
                        }

                        if (readiness.underleveled.isNotEmpty()) {
                            Text(
                                text = (if (langZh) "等级偏低：" else "Underleveled: ") +
                                    readiness.underleveled.joinToString(" · ") { "${catalog.displayName(it.name, langZh)} (${it.reason})" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (palette.isDark) ClashGoldBright else ClashGold,
                            )
                        }

                        if (parsed != null) {
                            if (parsed.troops.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = if (langZh) "部队配比" else "Troops",
                                    units = parsed.troops,
                                    catalog = catalog,
                                    langZh = langZh,
                                )
                            }
                            if (parsed.spells.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = if (langZh) "法术" else "Spells",
                                    units = parsed.spells,
                                    catalog = catalog,
                                    langZh = langZh,
                                )
                            }
                            if (parsed.sieges.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = if (langZh) "攻城机器" else "Siege",
                                    units = parsed.sieges,
                                    catalog = catalog,
                                    langZh = langZh,
                                )
                            }
                            if (parsed.ccTroops.isNotEmpty() || parsed.ccSpells.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = if (langZh) "部落援军" else "Clan Castle",
                                    units = parsed.ccTroops + parsed.ccSpells,
                                    catalog = catalog,
                                    langZh = langZh,
                                )
                            }
                            if (parsed.heroes.isNotEmpty()) {
                                Text(
                                    text = if (langZh) "英雄 · 战宠 · 装备" else "Heroes · Pets · Equipment",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                                for (hero in parsed.heroes) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.slotBg)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        AssetArtworkIcon(
                                            assetName = catalog.iconFor(hero.name) ?: "ic_coc_nav_army",
                                            fallbackRes = R.drawable.ic_coc_nav_army,
                                            size = 26.dp,
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = catalog.displayName(hero.name, langZh),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                            )
                                            val parts = buildList {
                                                hero.petName?.let {
                                                    val petDisplay = catalog.displayName(if (it == "Lassi") "L.A.S.S.I" else it, langZh)
                                                    add((if (langZh) "宠: " else "Pet: ") + petDisplay)
                                                }
                                                if (hero.equipmentNames.isNotEmpty()) {
                                                    add(hero.equipmentNames.joinToString(" + ") { catalog.displayName(it, langZh) })
                                                }
                                            }
                                            if (parts.isNotEmpty()) {
                                                Text(
                                                    text = parts.joinToString(" · "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val summary = army.localizedSummary(langZh)
                    if (summary.isNotBlank()) {
                        ClashCard(contentPadding = PaddingValues(14.dp)) {
                            Text(
                                text = if (langZh) "作者打法说明" else "Attack Guide",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                            )
                        }
                    }
                }

                // ── Video Module: ONLY rendered when a verified exact video exists ────────────
                if (activeVideo != null) {
                    ExactVideoPlayerCard(
                        video = activeVideo,
                        isBase = base != null,
                        inlinePlayerActive = inlinePlayerActive,
                        langZh = langZh,
                        onActivateInline = { inlinePlayerActive = true },
                    )
                }

                // ── Quiet Source Attribution & Broken Report Footer ───────────────────────────
                val sourceDisplay = (base?.sourceLabel ?: army?.sourceLabel).orEmpty()
                val author = (base?.authorName ?: army?.authorName).orEmpty()
                val attribution = when {
                    sourceDisplay.isNotBlank() && author.isNotBlank() && !sourceDisplay.contains(author, ignoreCase = true) ->
                        "$sourceDisplay · $author"
                    sourceDisplay.isNotBlank() -> sourceDisplay
                    else -> author
                }
                val sourceUrl = (base?.sourceUrl ?: army?.sourceUrl).orEmpty()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (langZh) "来源：$attribution" else "Source: $attribution",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (sourceUrl.isNotBlank()) {
                        Text(
                            text = if (langZh) "查看原帖" else "Source",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { ClashDeepLinkLauncher.openExternalUrl(context, sourceUrl) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = if (reportedBroken) (if (langZh) "已反馈" else "Reported") else (if (langZh) "链接失效?" else "Broken?"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reportedBroken) palette.textSecondary else ClashCrimson,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !reportedBroken) {
                                reportedBroken = true
                                scope.launch {
                                    LibraryApiClient.reportEvent(settings, itemType, itemId, "report_broken")
                                }
                                feedbackBanner = if (langZh) "已收到链接失效反馈，谢谢！" else "Broken link reported. Thanks!"
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }

            // Bottom Primary Sticky CTA
            ClashDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.dockTop)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                ClashButton(
                    onClick = {
                        val res = if (base != null) {
                            ClashDeepLinkLauncher.copyAndOpenBase(context, base)
                        } else {
                            ClashDeepLinkLauncher.copyAndOpenArmy(context, army!!, preferCnClient)
                        }
                        feedbackBanner = res.localizedMessage(langZh)
                        scope.launch {
                            LibraryApiClient.reportEvent(settings, itemType, itemId, "copy")
                        }
                    },
                    tone = ClashButtonTone.GOLD,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (base != null) {
                            if (langZh) {
                                if (base.region == "cn") "一键复制国服阵型并打开游戏" else "一键导入国际服阵型"
                            } else {
                                "One-Tap Copy Layout to Clash"
                            }
                        } else {
                            if (langZh) "一键复制排兵布阵到游戏" else "One-Tap Copy Army to Clash"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ExactVideoPlayerCard(
    video: VideoDto,
    isBase: Boolean,
    inlinePlayerActive: Boolean,
    langZh: Boolean,
    onActivateInline: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val palette = ClashTheme.colors
    val embedUrl = remember(video.id, video.embedUrl) { normalizeEmbedUrl(video) }

    var manualFullscreen by remember(video.id) { mutableStateOf(false) }
    var customFullscreenView by remember(video.id) { mutableStateOf<View?>(null) }
    var customViewCallback by remember(video.id) { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webView = remember(video.id, inlinePlayerActive) {
        if (!inlinePlayerActive) {
            null
        } else {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view == null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = callback
                        customFullscreenView = view
                        manualFullscreen = false
                    }

                    override fun onHideCustomView() {
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = null
                        customFullscreenView = null
                        setFullscreenSystemUi(activity, null, false)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val host = request?.url?.host?.lowercase().orEmpty()
                        val allowed = host.endsWith("youtube.com") ||
                            host.endsWith("youtube-nocookie.com") ||
                            host.endsWith("youtu.be") ||
                            host.endsWith("googlevideo.com") ||
                            host.endsWith("bilibili.com") ||
                            host.endsWith("hdslb.com") ||
                            host.endsWith("b23.tv")
                        if (allowed) return false
                        request?.url?.toString()?.let { ClashDeepLinkLauncher.openExternalUrl(context, it) }
                        return true
                    }
                }
                loadUrl(embedUrl)
            }
        }
    }

    DisposableEffect(video.id, webView) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            customFullscreenView = null
            setFullscreenSystemUi(activity, null, false)
            webView?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.loadUrl("about:blank")
                wv.stopLoading()
                wv.clearHistory()
                wv.removeAllViews()
                wv.destroy()
            }
        }
    }

    // Native HTML5 Fullscreen Dialog (triggered by player's own ⛶ button)
    val customView = customFullscreenView
    if (customView != null) {
        Dialog(
            onDismissRequest = {
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                customFullscreenView = null
                setFullscreenSystemUi(activity, null, false)
            },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            ApplyDialogFullscreenEffect(activity = activity)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx -> FrameLayout(ctx) },
                    update = { container -> attachChildView(customView, container) },
                )
                FullscreenExitPill(
                    langZh = langZh,
                    onExit = {
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = null
                        customFullscreenView = null
                        setFullscreenSystemUi(activity, null, false)
                    },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }

    // Dedicated App-level Landscape Fullscreen Dialog (reparents existing WebView seamlessly)
    if (manualFullscreen && webView != null && customFullscreenView == null) {
        Dialog(
            onDismissRequest = {
                manualFullscreen = false
                setFullscreenSystemUi(activity, null, false)
            },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            ApplyDialogFullscreenEffect(activity = activity)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx -> FrameLayout(ctx) },
                    update = { container -> attachChildView(webView, container) },
                )
                FullscreenExitPill(
                    langZh = langZh,
                    onExit = {
                        manualFullscreen = false
                        setFullscreenSystemUi(activity, null, false)
                    },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }

    ClashCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (isBase) {
                    if (langZh) "原阵防守实测视频" else "Base Video Showcase"
                } else {
                    if (langZh) "原打法实测视频" else "Army Walkthrough"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ClashBadge(
                text = if (video.platform == "bilibili") "Bilibili" else "YouTube",
                bgColor = ClashRoyalBlue.copy(alpha = 0.14f),
                textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(video.channelName)
                    if (video.startSec > 0) append(" · ${formatTimeSec(video.startSec)}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }

        if (inlinePlayerActive && webView != null) {
            if (!manualFullscreen && customFullscreenView == null) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    factory = { ctx -> FrameLayout(ctx) },
                    update = { container -> attachChildView(webView, container) },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (langZh) "正在横屏全屏播放…" else "Playing in fullscreen…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.slotBg)
                    .border(0.75.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onActivateInline),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background((if (palette.isDark) ClashGoldBright else ClashGold).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "▶",
                            fontSize = 22.sp,
                            color = if (palette.isDark) ClashGoldBright else ClashGold,
                        )
                    }
                    Text(
                        text = if (langZh) "点击播放实测视频" else "Tap to play video",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ClashButton(
                onClick = {
                    if (!inlinePlayerActive) onActivateInline()
                    manualFullscreen = true
                },
                tone = ClashButtonTone.ROYAL_BLUE,
                compact = true,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (langZh) "⛶ 全屏横屏播放" else "⛶ Fullscreen")
            }
            ClashButton(
                onClick = { ClashDeepLinkLauncher.openExternalUrl(context, video.watchUrl) },
                tone = ClashButtonTone.OAK,
                compact = true,
            ) {
                Text(
                    text = if (video.platform == "bilibili") {
                        if (langZh) "B站打开" else "Bilibili"
                    } else {
                        if (langZh) "YouTube打开" else "YouTube"
                    },
                )
            }
        }
    }
}

@Composable
private fun ApplyDialogFullscreenEffect(activity: Activity?) {
    val view = LocalView.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    DisposableEffect(activity, dialogWindow) {
        setFullscreenSystemUi(activity, dialogWindow, true)
        onDispose {
            setFullscreenSystemUi(activity, dialogWindow, false)
        }
    }
}

@Composable
private fun FullscreenExitPill(
    langZh: Boolean,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(14.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .clickable(onClick = onExit)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = if (langZh) "✕ 退出全屏" else "✕ Exit Fullscreen",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

@Composable
private fun ZoomableBaseImageCard(
    imageUrl: String?,
    fallbackImageUrl: String?,
    thLevel: Int,
    region: String,
    category: String,
    langZh: Boolean,
) {
    val context = LocalContext.current
    val palette = ClashTheme.colors
    var retryNonce by remember(imageUrl, fallbackImageUrl) { mutableIntStateOf(0) }
    var bmp by remember(imageUrl, fallbackImageUrl) {
        mutableStateOf<Bitmap?>(RemoteImageCache.getPreviewMemoryCached(imageUrl, fallbackImageUrl))
    }
    val hasAnyImage = !imageUrl.isNullOrBlank() || !fallbackImageUrl.isNullOrBlank()
    var loading by remember(imageUrl, fallbackImageUrl) { mutableStateOf(hasAnyImage && bmp == null) }
    var failed by remember(imageUrl, fallbackImageUrl) { mutableStateOf(false) }

    LaunchedEffect(imageUrl, fallbackImageUrl, retryNonce) {
        if (imageUrl.isNullOrBlank() && fallbackImageUrl.isNullOrBlank()) {
            loading = false
            failed = false
            return@LaunchedEffect
        }
        if (bmp != null) {
            loading = false
            failed = false
            return@LaunchedEffect
        }
        loading = true
        failed = false
        val loaded = RemoteImageCache.getOrLoadPreview(
            context = context,
            url = imageUrl,
            maxWidthPx = 1080,
            fallbackUrl = fallbackImageUrl,
        )
        bmp = loaded
        loading = false
        failed = loaded == null
    }
    var scale by remember(imageUrl, fallbackImageUrl) { mutableFloatStateOf(1f) }
    var offset by remember(imageUrl, fallbackImageUrl) { mutableStateOf(Offset.Zero) }

    ClashCard(contentPadding = PaddingValues(0.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(palette.slotBg)
                .pointerInput(imageUrl) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                        scale = nextScale
                        offset = if (nextScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            val maxX = size.width * (nextScale - 1f) / 2f
                            val maxY = size.height * (nextScale - 1f) / 2f
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssetArtworkIcon(
                        assetName = ArmyCatalog.townHallIcon(thLevel),
                        fallbackRes = R.drawable.ic_cat_building,
                        size = 52.dp,
                    )
                    when {
                        loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = if (palette.isDark) ClashGoldBright else ClashGold,
                                )
                                Text(
                                    text = if (langZh) "加载高清阵型图…" else "Loading full preview…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        failed -> {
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

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ClashBadge(
                    text = if (langZh) "${thLevel}本" else "TH$thLevel",
                    bgColor = Color.Black.copy(alpha = 0.65f),
                    textColor = ClashGoldBright,
                )
                ClashBadge(
                    text = if (region == "cn") (if (langZh) "国服" else "CN") else (if (langZh) "国际服" else "Global"),
                    bgColor = Color.Black.copy(alpha = 0.65f),
                    textColor = if (region == "cn") ClashEmeraldBright else ClashRoyalBlueBright,
                )
            }

            if (scale > 1.05f) {
                ClashBadge(
                    text = if (langZh) "重置缩放" else "Reset Zoom",
                    bgColor = Color.Black.copy(alpha = 0.72f),
                    textColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clickable {
                            scale = 1f
                            offset = Offset.Zero
                        },
                )
            } else if (bmp != null) {
                ClashBadge(
                    text = if (langZh) "双指捏合放大 · ${detailCategoryLabel(category, langZh)}" else "Pinch to zoom",
                    bgColor = Color.Black.copy(alpha = 0.56f),
                    textColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                )
            }
        }
    }
}

private fun detailCategoryLabel(raw: String, langZh: Boolean): String = when (raw) {
    "war_anti3" -> if (langZh) "部落战防三" else "Anti-3 War"
    "war_anti2" -> if (langZh) "部落战防二" else "Anti-2 War"
    "cwl" -> if (langZh) "联赛阵" else "CWL"
    "trophy" -> if (langZh) "冲杯阵" else "Trophy"
    "farming" -> if (langZh) "护资源" else "Farming"
    "hybrid" -> if (langZh) "万金油" else "Hybrid"
    "progress" -> if (langZh) "种树阵" else "Progress"
    else -> raw
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitTileGridSection(
    label: String,
    units: List<ParsedUnit>,
    catalog: ArmyCatalog,
    langZh: Boolean,
) {
    val palette = ClashTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (u in units) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.width(58.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.slotBg)
                            .border(0.75.dp, palette.slotBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AssetArtworkIcon(
                            assetName = catalog.iconFor(u.name) ?: "ic_coc_nav_army",
                            fallbackRes = if (u.type == "Spell") R.drawable.ic_cat_spell else R.drawable.ic_cat_troop,
                            size = 32.dp,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.74f))
                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = "×${u.count}",
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    Text(
                        text = catalog.displayName(u.name, langZh),
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun normalizeEmbedUrl(video: VideoDto): String {
    val raw = video.embedUrl
    if (video.platform != "youtube") return raw
    val sb = StringBuilder(raw)
    fun ensureParam(k: String, v: String) {
        if (!raw.contains("$k=")) {
            sb.append(if (sb.contains("?")) "&" else "?").append("$k=$v")
        }
    }
    ensureParam("fs", "1")
    ensureParam("playsinline", "1")
    ensureParam("rel", "0")
    return sb.toString()
}

private fun formatTimeSec(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%d:%02d".format(m, s)
}

private fun attachChildView(child: View, container: FrameLayout) {
    if (child.parent !== container) {
        (child.parent as? ViewGroup)?.removeView(child)
        container.removeAllViews()
        container.addView(
            child,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun setFullscreenSystemUi(
    activity: Activity?,
    dialogWindow: android.view.Window?,
    fullscreen: Boolean,
) {
    activity?.requestedOrientation = if (fullscreen) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    listOfNotNull(activity?.window, dialogWindow).forEach { win ->
        WindowCompat.setDecorFitsSystemWindows(win, !fullscreen)
        val controller = WindowInsetsControllerCompat(win, win.decorView)
        if (fullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
