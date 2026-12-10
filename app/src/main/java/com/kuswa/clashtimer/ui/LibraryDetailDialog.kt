package com.kuswa.clashtimer.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.net.URLEncoder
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.ArmyCompItem
import com.kuswa.clashtimer.core.ArmyReadinessChecker
import com.kuswa.clashtimer.core.BaseLayoutItem
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.GameCatalog
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.OnlinePlayer
import com.kuswa.clashtimer.core.OnlineSettings
import com.kuswa.clashtimer.core.ParsedUnit
import com.kuswa.clashtimer.core.ReadinessLevel
import com.kuswa.clashtimer.core.ShareCardBuilder
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.LibraryShareUnit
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
    names: NameMap = NameMap(emptyMap()),
    extraNames: Map<String, String> = emptyMap(),
    resolvedLang: AppLanguage = AppLanguage.EN,
    strings: CoreStrings,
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
    val useZhContent = resolvedLang == AppLanguage.ZH_CN || resolvedLang == AppLanguage.ZH_TW

    val itemType = if (base != null) "base" else "army"
    val itemId = base?.id ?: army?.id.orEmpty()

    var feedbackBanner by remember(itemId) { mutableStateOf<String?>(null) }
    var reportedBroken by remember(itemId) { mutableStateOf(false) }
    var shareLibraryPayload by remember(itemId) { mutableStateOf<ShareCardPayload?>(null) }
    var shareCopyUrl by remember(itemId) { mutableStateOf<String?>(null) }
    var shareCaption by remember(itemId) { mutableStateOf<String?>(null) }

    val resolvedBaseCategory = base?.let { detailCategoryLabel(it.category) } ?: ""
    val resolvedArmyReadiness = remember(army, onlinePlayer, export, effectiveCatalog) {
        val parsed = army?.parsedArmy ?: return@remember null
        if (onlinePlayer != null) ArmyReadinessChecker.evaluate(parsed, onlinePlayer, effectiveCatalog)
        else ArmyReadinessChecker.evaluateOffline(parsed, export, effectiveCatalog)
    }

    if (shareLibraryPayload != null) {
        SharePosterDialog(
            payload = shareLibraryPayload!!,
            zh = useZhContent,
            captionText = shareCaption,
            copyLinkUrl = shareCopyUrl,
            onDismiss = { shareLibraryPayload = null },
        )
    }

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
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.btn_close),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = base?.localizedTitle(useZhContent) ?: army?.localizedTitle(useZhContent).orEmpty(),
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
                        .background(palette.slotBg)
                        .border(0.75.dp, palette.cardBorder, CircleShape)
                        .clickable {
                            if (base != null) {
                                val card = ShareCardBuilder.buildBaseShareCard(
                                    base = base,
                                    zh = useZhContent,
                                    categoryLabel = resolvedBaseCategory,
                                )
                                shareCopyUrl = card.copyUrl
                                shareCaption = buildString {
                                    append(card.title)
                                    card.copyUrl?.let { append("\n").append(it) }
                                }
                                shareLibraryPayload = card
                            } else if (army != null) {
                                val parsed = army.parsedArmy
                                val unitList = buildList {
                                    parsed?.heroes?.forEach { h ->
                                        add(
                                            LibraryShareUnit(
                                                name = catalog.displayName(h.name, names, extraNames, resolvedLang),
                                                iconAsset = catalog.iconFor(h.name),
                                                count = 1,
                                                kind = "hero",
                                            ),
                                        )
                                    }
                                    parsed?.troops?.forEach { u ->
                                        add(
                                            LibraryShareUnit(
                                                name = catalog.displayName(u.name, names, extraNames, resolvedLang),
                                                iconAsset = catalog.iconFor(u.name),
                                                count = u.count,
                                                kind = "troop",
                                            ),
                                        )
                                    }
                                    parsed?.spells?.forEach { u ->
                                        add(
                                            LibraryShareUnit(
                                                name = catalog.displayName(u.name, names, extraNames, resolvedLang),
                                                iconAsset = catalog.iconFor(u.name),
                                                count = u.count,
                                                kind = "spell",
                                            ),
                                        )
                                    }
                                    parsed?.sieges?.forEach { u ->
                                        add(
                                            LibraryShareUnit(
                                                name = catalog.displayName(u.name, names, extraNames, resolvedLang),
                                                iconAsset = catalog.iconFor(u.name),
                                                count = u.count,
                                                kind = "siege",
                                            ),
                                        )
                                    }
                                }
                                val card = ShareCardBuilder.buildArmyShareCard(
                                    army = army,
                                    zh = useZhContent,
                                    styleLabel = army.style,
                                    units = unitList.take(12),
                                    readiness = resolvedArmyReadiness,
                                )
                                shareCopyUrl = card.copyUrl
                                shareCaption = buildString {
                                    append(card.title)
                                    card.copyUrl?.let { append("\n").append(it) }
                                }
                                shareLibraryPayload = card
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = stringResource(R.string.share_poster_btn),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                }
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
                    Icon(
                        painter = painterResource(if (isFavorited) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
                        contentDescription = null,
                        tint = if (isFavorited) (if (palette.isDark) ClashGoldBright else ClashGold) else palette.textPrimary,
                        modifier = Modifier.size(17.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ClashEmerald.copy(alpha = 0.16f))
                            .border(0.75.dp, ClashEmerald.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = feedbackBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (base != null) {
                    ZoomableBaseImageCard(
                        imageUrl = base.imageUrl,
                        fallbackImageUrl = base.fallbackImageUrl,
                        thLevel = base.thLevel,
                        village = base.village,
                        region = base.region,
                        category = base.category,
                        strings = strings,
                    )

                    if (!base.cnShortCode.isNullOrBlank()) {
                        val copiedCodeMsg = stringResource(R.string.lib_cn_code_copied)
                        ClashCard(contentPadding = PaddingValues(12.dp)) {
                            Text(
                                text = stringResource(R.string.lib_cn_code_title),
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
                                        feedbackBanner = copiedCodeMsg
                                    },
                                    tone = ClashButtonTone.OAK,
                                    compact = true,
                                ) {
                                    Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.lib_copy_only))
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
                                    text = stringResource(R.string.lib_pro_badge),
                                    bgColor = ClashGold.copy(alpha = 0.22f),
                                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                    leadingIconRes = R.drawable.ic_trophy,
                                    assetName = ArmyCatalog.ICON_TROPHY,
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
                                text = strings.thShort(army.thLevel),
                                bgColor = ClashGold.copy(alpha = 0.16f),
                                textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                leadingIconRes = R.drawable.ic_cat_building,
                                assetName = ArmyCatalog.townHallIcon(army.thLevel),
                            )
                            if (army.qualityTier == "pro") {
                                ClashBadge(
                                    text = stringResource(R.string.lib_pro_badge),
                                    bgColor = ClashGold.copy(alpha = 0.24f),
                                    textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                    leadingIconRes = R.drawable.ic_trophy,
                                    assetName = ArmyCatalog.ICON_TROPHY,
                                )
                            }
                            if (army.housingSpace > 0) {
                                ClashBadge(
                                    text = stringResource(R.string.lib_housing_space, army.housingSpace),
                                    bgColor = palette.slotBg,
                                    textColor = palette.textPrimary,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            when (readiness.level) {
                                ReadinessLevel.READY -> ClashBadge(
                                    text = stringResource(R.string.lib_ready),
                                    bgColor = ClashEmerald.copy(alpha = 0.16f),
                                    textColor = if (palette.isDark) ClashEmeraldBright else ClashEmerald,
                                    leadingIconRes = R.drawable.ic_check,
                                )
                                ReadinessLevel.PARTIAL, ReadinessLevel.LOW -> ClashBadge(
                                    text = stringResource(R.string.lib_missing_long, readiness.missing.size),
                                    bgColor = ClashCrimson.copy(alpha = 0.16f),
                                    textColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson,
                                    leadingIconRes = R.drawable.ic_warning,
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
                                        text = stringResource(R.string.lib_super_on),
                                        bgColor = ClashRoyalBlue.copy(alpha = 0.16f),
                                        textColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                                        leadingIconRes = R.drawable.ic_flame,
                                        assetName = ArmyCatalog.ICON_SUPER_POTION,
                                    )
                                }
                                if (readiness.underleveled.isNotEmpty()) {
                                    ClashBadge(
                                        text = stringResource(R.string.lib_low_long, readiness.underleveled.size),
                                        bgColor = ClashGold.copy(alpha = 0.18f),
                                        textColor = if (palette.isDark) ClashGoldBright else ClashGold,
                                        leadingIconRes = R.drawable.ic_warning,
                                    )
                                }
                            }
                        }

                        if (readiness.missing.isNotEmpty()) {
                            val missColor = if (palette.isDark) ClashCrimsonBright else ClashCrimson
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = stringResource(R.string.lib_missing_prefix).trimEnd(':', '：', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = missColor,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    readiness.missing.forEach { entry ->
                                        ClashBadge(
                                            text = catalog.displayName(entry.name, names, extraNames, resolvedLang),
                                            bgColor = ClashCrimson.copy(alpha = 0.14f),
                                            textColor = missColor,
                                            leadingIconRes = R.drawable.ic_warning,
                                            assetName = catalog.iconFor(entry.name),
                                        )
                                    }
                                }
                            }
                        }

                        if (readiness.underleveled.isNotEmpty()) {
                            val lowColor = if (palette.isDark) ClashGoldBright else ClashGold
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = stringResource(R.string.lib_low_prefix).trimEnd(':', '：', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lowColor,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    readiness.underleveled.forEach { entry ->
                                        ClashBadge(
                                            text = catalog.displayName(entry.name, names, extraNames, resolvedLang),
                                            bgColor = ClashGold.copy(alpha = 0.14f),
                                            textColor = lowColor,
                                            leadingIconRes = R.drawable.ic_warning,
                                            assetName = catalog.iconFor(entry.name),
                                        )
                                    }
                                }
                            }
                        }

                        if (parsed != null) {
                            if (parsed.troops.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = stringResource(R.string.lib_troops),
                                    units = parsed.troops,
                                    catalog = catalog,
                                    names = names,
                                    extraNames = extraNames,
                                    resolvedLang = resolvedLang,
                                )
                            }
                            if (parsed.spells.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = stringResource(R.string.lib_spells),
                                    units = parsed.spells,
                                    catalog = catalog,
                                    names = names,
                                    extraNames = extraNames,
                                    resolvedLang = resolvedLang,
                                )
                            }
                            if (parsed.sieges.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = stringResource(R.string.lib_siege),
                                    units = parsed.sieges,
                                    catalog = catalog,
                                    names = names,
                                    extraNames = extraNames,
                                    resolvedLang = resolvedLang,
                                )
                            }
                            if (parsed.ccTroops.isNotEmpty() || parsed.ccSpells.isNotEmpty()) {
                                UnitTileGridSection(
                                    label = stringResource(R.string.lib_clan_castle),
                                    units = parsed.ccTroops + parsed.ccSpells,
                                    catalog = catalog,
                                    names = names,
                                    extraNames = extraNames,
                                    resolvedLang = resolvedLang,
                                )
                            }
                            if (parsed.heroes.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.lib_heroes_pets_gear),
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
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = catalog.displayName(hero.name, names, extraNames, resolvedLang),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                            )
                                            if (hero.petName != null || hero.equipmentNames.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    hero.petName?.let { pet ->
                                                        val petKey = if (pet == "Lassi") "L.A.S.S.I" else pet
                                                        ClashBadge(
                                                            text = catalog.displayName(petKey, names, extraNames, resolvedLang),
                                                            bgColor = palette.cardInnerBg,
                                                            textColor = palette.textSecondary,
                                                            leadingIconRes = R.drawable.ic_cat_pet,
                                                            assetName = catalog.iconFor(petKey),
                                                        )
                                                    }
                                                    hero.equipmentNames.forEach { eqName ->
                                                        ClashBadge(
                                                            text = catalog.displayName(eqName, names, extraNames, resolvedLang),
                                                            bgColor = palette.cardInnerBg,
                                                            textColor = palette.textPrimary,
                                                            leadingIconRes = R.drawable.ic_sword,
                                                            assetName = catalog.iconFor(eqName),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val summary = army.localizedSummary(useZhContent)
                    if (summary.isNotBlank()) {
                        ClashCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_book),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.lib_attack_guide),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                            )
                        }
                    }
                }

                if (activeVideo != null) {
                    ExactVideoPlayerCard(
                        video = activeVideo,
                        isBase = base != null,
                        inlinePlayerActive = inlinePlayerActive,
                        onActivateInline = { inlinePlayerActive = true },
                    )
                } else {
                    val searchFallback = (base?.searchFallbackUrl ?: army?.searchFallbackUrl).orEmpty()
                    if (searchFallback.isNotBlank()) {
                        ClashCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_video),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (useZhContent) "暂无精确匹配的实战视频" else "No exact matching strategy video",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            ClashButton(
                                onClick = { ClashDeepLinkLauncher.openExternalUrl(context, searchFallback) },
                                tone = ClashButtonTone.OAK,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (useZhContent) "去搜索该打法攻略视频" else "Search matching strategy guides",
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                val sourceDisplay = (base?.sourceLabel ?: army?.sourceLabel).orEmpty()
                val author = (base?.authorName ?: army?.authorName).orEmpty()
                val attribution = when {
                    sourceDisplay.isNotBlank() && author.isNotBlank() && !sourceDisplay.contains(author, ignoreCase = true) ->
                        "$sourceDisplay · $author"
                    sourceDisplay.isNotBlank() -> sourceDisplay
                    else -> author
                }
                val sourceUrl = (base?.sourceUrl ?: army?.sourceUrl).orEmpty()
                val reportedMsg = stringResource(R.string.lib_reported_msg)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.lib_source_fmt, attribution),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (sourceUrl.isNotBlank()) {
                        val linkColor = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { ClashDeepLinkLauncher.openExternalUrl(context, sourceUrl) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_external_link),
                                contentDescription = null,
                                tint = linkColor,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = stringResource(R.string.lib_open_source),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = linkColor,
                            )
                        }
                    }
                    val brokenColor = if (reportedBroken) palette.textSecondary else ClashGold
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !reportedBroken) {
                                reportedBroken = true
                                scope.launch {
                                    LibraryApiClient.reportEvent(settings, itemType, itemId, "report_broken")
                                }
                                feedbackBanner = reportedMsg
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (reportedBroken) R.drawable.ic_check else R.drawable.ic_warning),
                            contentDescription = null,
                            tint = brokenColor,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(if (reportedBroken) R.string.lib_reported else R.string.lib_report_broken),
                            style = MaterialTheme.typography.labelSmall,
                            color = brokenColor,
                        )
                    }
                }
            }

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
                        feedbackBanner = res.message
                        scope.launch {
                            LibraryApiClient.reportEvent(settings, itemType, itemId, "copy")
                        }
                    },
                    tone = ClashButtonTone.GOLD,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            base == null -> stringResource(R.string.lib_cta_army)
                            base.region == "cn" -> stringResource(R.string.lib_cta_cn_base)
                            else -> stringResource(R.string.lib_cta_global_base)
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private const val YOUTUBE_EMBED_ORIGIN = "https://ccbuddy.app"

private class LockedPlayerWebView(context: Context) : WebView(context) {
    init {
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        setBackgroundColor(android.graphics.Color.BLACK)
    }

    override fun scrollTo(x: Int, y: Int) {
        super.scrollTo(0, 0)
    }

    override fun overScrollBy(
        deltaX: Int,
        deltaY: Int,
        scrollX: Int,
        scrollY: Int,
        scrollRangeX: Int,
        scrollRangeY: Int,
        maxOverScrollX: Int,
        maxOverScrollY: Int,
        isTouchEvent: Boolean,
    ): Boolean = false
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ExactVideoPlayerCard(
    video: VideoDto,
    isBase: Boolean,
    inlinePlayerActive: Boolean,
    onActivateInline: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val palette = ClashTheme.colors
    val embedUrl = remember(video.id, video.externalId, video.startSec, video.embedUrl) { normalizeEmbedUrl(video) }
    val playerBaseUrl = remember(video.platform) {
        if (video.platform == "bilibili") "https://www.bilibili.com/" else "$YOUTUBE_EMBED_ORIGIN/"
    }

    var manualFullscreen by remember(video.id) { mutableStateOf(false) }
    var customFullscreenView by remember(video.id) { mutableStateOf<View?>(null) }
    var customViewCallback by remember(video.id) { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webView = remember(video.id, inlinePlayerActive) {
        if (!inlinePlayerActive) {
            null
        } else {
            LockedPlayerWebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                val targetWebView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(targetWebView, true)
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.setSupportZoom(false)
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = true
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
                        val uri = request?.url ?: return false
                        val host = uri.host?.lowercase().orEmpty()
                        val path = uri.path?.lowercase().orEmpty()
                        val stayInside = host == "ccbuddy.app" ||
                            ((host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")) && path.startsWith("/embed/")) ||
                            host == "player.bilibili.com" ||
                            host.endsWith("googlevideo.com") ||
                            host.endsWith("hdslb.com")
                        if (stayInside) return false
                        ClashDeepLinkLauncher.openExternalUrl(context, uri.toString())
                        return true
                    }
                }
                loadDataWithBaseURL(
                    playerBaseUrl,
                    buildLockedPlayerHtml(embedUrl),
                    "text/html",
                    "utf-8",
                    null,
                )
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
            Icon(
                painter = painterResource(R.drawable.ic_video),
                contentDescription = null,
                tint = if (palette.isDark) ClashRoyalBlueBright else ClashRoyalBlue,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(if (isBase) R.string.lib_base_video else R.string.lib_army_video),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            ClashBadge(
                text = stringResource(if (video.platform == "bilibili") R.string.platform_bilibili else R.string.platform_youtube),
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
                        text = stringResource(R.string.lib_playing_fullscreen),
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
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            tint = if (palette.isDark) ClashGoldBright else ClashGold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.lib_tap_play),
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
                Icon(painterResource(R.drawable.ic_fullscreen), contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.lib_fullscreen_play))
            }
            ClashButton(
                onClick = { ClashDeepLinkLauncher.openExternalUrl(context, video.watchUrl) },
                tone = ClashButtonTone.OAK,
                compact = true,
            ) {
                Icon(painterResource(R.drawable.ic_external_link), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        if (video.platform == "bilibili") R.string.lib_open_bili else R.string.lib_open_yt,
                    ),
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
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .statusBarsPadding()
            .padding(14.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .clickable(onClick = onExit)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.lib_exit_fullscreen),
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
    village: String,
    region: String,
    category: String,
    strings: CoreStrings,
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
                                    text = stringResource(R.string.lib_loading_hd),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                        failed -> {
                            ClashBadge(
                                text = stringResource(R.string.lib_retry_image),
                                bgColor = palette.cardInnerBg,
                                textColor = palette.textSecondary,
                                leadingIconRes = R.drawable.ic_info,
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
                    text = if (village == "builder") strings.bhShort(thLevel) else strings.thShort(thLevel),
                    bgColor = Color.Black.copy(alpha = 0.65f),
                    textColor = ClashGoldBright,
                    leadingIconRes = R.drawable.ic_cat_building,
                    assetName = if (village == "builder") GameIds.BUILDER_HALL.toString() else ArmyCatalog.townHallIcon(thLevel),
                )
                ClashBadge(
                    text = stringResource(if (region == "cn") R.string.lib_region_cn else R.string.lib_region_global),
                    bgColor = Color.Black.copy(alpha = 0.65f),
                    textColor = if (region == "cn") ClashEmeraldBright else ClashRoyalBlueBright,
                    leadingIconRes = R.drawable.ic_globe,
                )
            }

            if (scale > 1.05f) {
                ClashBadge(
                    text = stringResource(R.string.lib_reset_zoom),
                    bgColor = Color.Black.copy(alpha = 0.72f),
                    textColor = Color.White,
                    leadingIconRes = R.drawable.ic_reset,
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
                    text = stringResource(R.string.lib_pinch_zoom, detailCategoryLabel(category)),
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

@Composable
private fun detailCategoryLabel(raw: String): String = when (raw) {
    "war_anti3" -> stringResource(R.string.lib_purpose_anti3)
    "war_anti2" -> stringResource(R.string.lib_purpose_anti2)
    "cwl" -> stringResource(R.string.lib_purpose_cwl)
    "trophy" -> stringResource(R.string.lib_purpose_trophy)
    "farming" -> stringResource(R.string.lib_purpose_farming)
    "hybrid" -> stringResource(R.string.lib_purpose_hybrid)
    "progress" -> stringResource(R.string.lib_purpose_progress)
    "builder" -> stringResource(R.string.lib_village_bh)
    else -> raw
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitTileGridSection(
    label: String,
    units: List<ParsedUnit>,
    catalog: ArmyCatalog,
    names: NameMap,
    extraNames: Map<String, String>,
    resolvedLang: AppLanguage,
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
                                fontSize = 11.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    Text(
                        text = catalog.displayName(u.name, names, extraNames, resolvedLang),
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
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
    if (video.platform != "youtube") return video.embedUrl
    val vid = video.externalId.trim()
    val startSec = video.startSec.coerceAtLeast(0)
    val encodedOrigin = URLEncoder.encode(YOUTUBE_EMBED_ORIGIN, "UTF-8")
    if (vid.isNotEmpty()) {
        return "https://www.youtube.com/embed/$vid?start=$startSec&autoplay=1&playsinline=1&fs=1&rel=0&modestbranding=1&enablejsapi=1&origin=$encodedOrigin"
    }
    val raw = video.embedUrl
    val sb = StringBuilder(raw)
    fun ensureParam(k: String, v: String) {
        if (!sb.contains("$k=")) {
            sb.append(if (sb.contains("?")) "&" else "?").append("$k=$v")
        }
    }
    ensureParam("fs", "1")
    ensureParam("playsinline", "1")
    ensureParam("rel", "0")
    ensureParam("enablejsapi", "1")
    ensureParam("origin", encodedOrigin)
    return sb.toString()
}

private fun buildLockedPlayerHtml(embedUrl: String): String {
    val safeSrc = embedUrl
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    return """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover">
        <style>
        html, body {
          margin: 0;
          padding: 0;
          width: 100vw;
          height: 100vh;
          overflow: hidden;
          position: fixed;
          inset: 0;
          background: #000000;
          overscroll-behavior: none;
          touch-action: manipulation;
        }
        iframe {
          position: fixed;
          inset: 0;
          width: 100%;
          height: 100%;
          border: 0;
          display: block;
          background: #000000;
        }
        </style>
        </head>
        <body>
        <iframe
          src="$safeSrc"
          referrerpolicy="strict-origin-when-cross-origin"
          allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; fullscreen; web-share"
          allowfullscreen>
        </iframe>
        </body>
        </html>
    """.trimIndent()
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
