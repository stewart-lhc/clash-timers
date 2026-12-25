package com.kuswa.clashtimer.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.kuswa.clashtimer.R
import com.kuswa.clashtimer.core.CwlSummaryCardData
import com.kuswa.clashtimer.core.LegendDayCardData
import com.kuswa.clashtimer.core.LibraryShareCardData
import com.kuswa.clashtimer.core.ShareCardPayload
import com.kuswa.clashtimer.core.VillageResumeCardData
import com.kuswa.clashtimer.core.WarReminderCardData
import com.kuswa.clashtimer.core.maskTag
import com.kuswa.clashtimer.data.ArmyCatalog
import com.kuswa.clashtimer.data.RemoteImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

object ShareCardRenderer {
    private const val WIDTH = ShareCardTheme.POSTER_WIDTH
    private const val PAD = ShareCardTheme.OUTER_PAD
    private const val CONTENT_W = ShareCardTheme.CONTENT_WIDTH

    private class Assets(
        val displayTypeface: Typeface,
        val icons: Map<String, Bitmap>,
        val shareArt: Map<String, Bitmap>,
        val remoteImages: Map<String, Bitmap>,
        val villagerBadge: Bitmap?,
    )

    suspend fun render(
        context: Context,
        payload: ShareCardPayload,
        zh: Boolean,
    ): Bitmap {
        val appCtx = context.applicationContext
        val assets = loadAssets(appCtx, payload)
        return withContext(Dispatchers.Default) {
            when (payload) {
                is VillageResumeCardData -> renderVillageResume(payload, assets, zh)
                is WarReminderCardData -> renderWarReminder(payload, assets, zh)
                is CwlSummaryCardData -> renderCwlSummary(payload, assets, zh)
                is LegendDayCardData -> renderLegendDay(payload, assets, zh)
                is LibraryShareCardData -> renderLibraryItem(payload, assets, zh)
            }
        }
    }

    private suspend fun loadAssets(context: Context, payload: ShareCardPayload): Assets {
        val displayTf = runCatching {
            ResourcesCompat.getFont(context, R.font.lilita_one)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val iconKeys = linkedSetOf<String>()
        val artKeys = linkedSetOf(
            ShareCardTheme.ART_CORNER_GOLD,
            ShareCardTheme.ART_QR_GITHUB,
        )
        val remoteUrls = linkedSetOf<String>()

        when (payload) {
            is VillageResumeCardData -> {
                artKeys += ShareCardTheme.ART_BG_VILLAGE
                artKeys += ShareCardTheme.ART_CROWN_GOLD
                artKeys += ShareCardTheme.ART_STAR_GOLD
                iconKeys += ArmyCatalog.townHallIcon(payload.townHallLevel)
                iconKeys += ArmyCatalog.ICON_GOLD_PASS
                iconKeys += ArmyCatalog.ICON_HELPER_HUT
                iconKeys += ArmyCatalog.ICON_TROPHY
                iconKeys += ArmyCatalog.ICON_WAR_STAR
                iconKeys += ArmyCatalog.ICON_XP
                payload.heroes.mapNotNullTo(iconKeys) { it.iconAsset }
                payload.leagueIconUrl?.let { remoteUrls += it }
                payload.clanBadgeUrl?.let { remoteUrls += it }
            }
            is WarReminderCardData -> {
                artKeys += ShareCardTheme.ART_BG_WAR
                artKeys += ShareCardTheme.ART_VS_CLASH
                artKeys += ShareCardTheme.ART_STAR_GOLD
                artKeys += ShareCardTheme.ART_STAR_EMPTY
                artKeys += ShareCardTheme.ART_CROWN_GOLD
                iconKeys += if (payload.isCwl) ArmyCatalog.ICON_CWL else ArmyCatalog.ICON_CLAN_WAR
                iconKeys += ArmyCatalog.ICON_WAR_STAR
                payload.unattackedMembers.forEach { iconKeys += ArmyCatalog.townHallIcon(it.townHallLevel) }
                payload.unTripledTargets.forEach { iconKeys += ArmyCatalog.townHallIcon(it.townHallLevel) }
                payload.clanBadgeUrl?.let { remoteUrls += it }
                payload.opponentBadgeUrl?.let { remoteUrls += it }
            }
            is CwlSummaryCardData -> {
                artKeys += ShareCardTheme.ART_BG_CWL
                artKeys += ShareCardTheme.ART_STAR_GOLD
                artKeys += ShareCardTheme.ART_CROWN_GOLD
                iconKeys += ArmyCatalog.ICON_CWL
                iconKeys += ArmyCatalog.ICON_LEAGUE_MEDALS
                payload.bonusCandidates.forEach { iconKeys += ArmyCatalog.townHallIcon(it.townHallLevel) }
                payload.clanBadgeUrl?.let { remoteUrls += it }
                payload.standings.mapNotNullTo(remoteUrls) { it.badgeUrl }
            }
            is LegendDayCardData -> {
                artKeys += ShareCardTheme.ART_BG_LEGEND
                artKeys += ShareCardTheme.ART_CROWN_GOLD
                artKeys += ShareCardTheme.ART_STAR_GOLD
                iconKeys += ArmyCatalog.townHallIcon(payload.townHallLevel)
                iconKeys += ArmyCatalog.ICON_TROPHY
                payload.leagueIconUrl?.let { remoteUrls += it }
            }
            is LibraryShareCardData -> {
                artKeys += ShareCardTheme.ART_BG_TACTICS
                artKeys += ShareCardTheme.ART_CROWN_GOLD
                payload.hallLevel?.let { lvl ->
                    iconKeys += if (payload.village == "builder") "1000034" else ArmyCatalog.townHallIcon(lvl)
                }
                payload.units.mapNotNullTo(iconKeys) { it.iconAsset }
            }
        }

        val (loadedIcons, loadedArt, villagerBmp) = withContext(Dispatchers.IO) {
            val iMap = HashMap<String, Bitmap>(iconKeys.size)
            for (key in iconKeys) {
                loadAssetBitmap(context, "icons/$key.webp")?.let { iMap[key] = it }
            }
            val aMap = HashMap<String, Bitmap>(artKeys.size)
            for (key in artKeys) {
                loadAssetBitmap(context, "share_art/$key.webp")?.let { aMap[key] = it }
            }
            val villager = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_fg_art)
            }.getOrNull()
            Triple(iMap, aMap, villager)
        }

        val loadedRemotes = HashMap<String, Bitmap>()
        for (url in remoteUrls) {
            if (url.isNotBlank()) {
                RemoteImageCache.getOrLoad(context, url)?.let { loadedRemotes[url] = it }
            }
        }
        if (payload is LibraryShareCardData) {
            val previewKey = payload.previewUrl ?: payload.previewFallbackUrl
            if (!previewKey.isNullOrBlank()) {
                RemoteImageCache.getOrLoadPreview(
                    context = context,
                    url = payload.previewUrl,
                    maxWidthPx = 960,
                    fallbackUrl = payload.previewFallbackUrl,
                )?.let { loadedRemotes["__preview__"] = it }
            }
        }

        return Assets(displayTf, loadedIcons, loadedArt, loadedRemotes, villagerBmp)
    }

    private fun loadAssetBitmap(context: Context, assetPath: String): Bitmap? = runCatching {
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()

    // -------------------------------------------------------------------------
    // 1. WAR REMINDER & CLEANUP POSTER (Vertical Mobile-First)
    // -------------------------------------------------------------------------
    private fun renderWarReminder(
        data: WarReminderCardData,
        assets: Assets,
        zh: Boolean,
    ): Bitmap {
        val hasUnNote = data.totalUnattackedCount > data.unattackedMembers.size
        val unRibbonTop = 486f
        val unPlaqueTop = unRibbonTop + 36f
        val unInnerTop = if (hasUnNote) unPlaqueTop + 74f else unPlaqueTop + 56f
        val unContentH = if (data.unattackedMembers.isEmpty()) 112f else data.unattackedMembers.size * 94f - 12f
        val unPlaqueBottom = unInnerTop + unContentH + 24f

        val hasTgNote = data.totalUnTripledCount > data.unTripledTargets.size
        val tgRibbonTop = unPlaqueBottom + 28f
        val tgPlaqueTop = tgRibbonTop + 36f
        val tgInnerTop = if (hasTgNote) tgPlaqueTop + 74f else tgPlaqueTop + 56f
        val tgContentH = if (data.unTripledTargets.isEmpty()) 112f else data.unTripledTargets.size * 94f - 12f
        val tgPlaqueBottom = tgInnerTop + tgContentH + 24f

        val totalH = (tgPlaqueBottom + ShareCardTheme.FOOTER_HEIGHT).roundToInt()

        val bmp = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val headerTone = when (data.state) {
            "inWar" -> RibbonTone.CRIMSON
            "preparation" -> RibbonTone.GOLD
            else -> RibbonTone.ROYAL_BLUE
        }
        val cornerBmp = assets.shareArt[ShareCardTheme.ART_CORNER_GOLD]
        val goldStar = assets.shareArt[ShareCardTheme.ART_STAR_GOLD]
        val emptyStar = assets.shareArt[ShareCardTheme.ART_STAR_EMPTY]
        val crownBmp = assets.shareArt[ShareCardTheme.ART_CROWN_GOLD]
        val warIcon = assets.icons[if (data.isCwl) ArmyCatalog.ICON_CWL else ArmyCatalog.ICON_CLAN_WAR]

        ShareCardPrimitives.drawClashPosterBoard(c, totalH, headerTone.mid, cornerBmp)
        ShareCardPrimitives.drawHeroStageBackdrop(
            c,
            assets.shareArt[ShareCardTheme.ART_BG_WAR],
            stageHeight = 490f,
            fadeToColor = ShareCardTheme.BOARD_TOP,
        )

        // Top Clash Ribbon Header
        val title = when {
            data.isCwl -> if (zh) "部落对战联赛 · 第 ${data.cwlRound ?: 1} 轮战报" else "CWL Round ${data.cwlRound ?: 1} Briefing"
            data.teamSize > 0 -> if (zh) "部落战 ${data.teamSize}v${data.teamSize} · 战况与催刀" else "Clan War ${data.teamSize}v${data.teamSize} Briefing"
            else -> if (zh) "部落战况简报" else "Clan War Briefing"
        }
        ShareCardPrimitives.drawClashRibbon(
            c = c,
            centerX = WIDTH / 2f,
            topY = 38f,
            width = 880f,
            height = 74f,
            tone = headerTone,
            title = title,
            displayTf = assets.displayTypeface,
            titleSize = 34f,
            leadingIcon = warIcon,
        )

        // Status Gem Pills centered below ribbon
        val stateLabel = when (data.state) {
            "inWar" -> if (zh) "战斗日进行中" else "Battle Day"
            "preparation" -> if (zh) "准备日" else "Preparation"
            "warEnded" -> if (zh) "战斗已结束" else "War Ended"
            else -> data.state
        }
        val statusText = buildString {
            append(stateLabel)
            data.timeLeftText?.takeIf { it.isNotBlank() }?.let { append("  ·  $it") }
        }
        val modLabel = data.battleModifier?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
        val statusW = ShareCardPrimitives.measureGemPillWidth(statusText, 23f, assets.displayTypeface)
        val modW = modLabel?.let { ShareCardPrimitives.measureGemPillWidth(it, 22f, assets.displayTypeface) } ?: 0f
        val totalPillsW = if (modLabel != null) statusW + 12f + modW else statusW
        var pillX = (WIDTH - totalPillsW) / 2f
        pillX += ShareCardPrimitives.drawClashGemPill(
            c, statusText, pillX, 124f, headerTone, assets.displayTypeface, textSize = 23f, height = 44f,
        ) + 12f
        if (modLabel != null) {
            ShareCardPrimitives.drawClashGemPill(
                c, modLabel, pillX, 124f, RibbonTone.ELIXIR, assets.displayTypeface, textSize = 22f, height = 44f,
            )
        }

        // Grand VS Scoreboard Arena (y = 186..458)
        val arenaTop = 186f
        val arenaBottom = 458f
        val plateW = 436f
        val leftX0 = PAD
        val rightX0 = WIDTH - PAD - plateW
        val ourLeading = data.clanStars > data.opponentStars ||
            (data.clanStars == data.opponentStars && data.clanDestruction > data.opponentDestruction)
        val oppLeading = data.opponentStars > data.clanStars ||
            (data.opponentStars == data.clanStars && data.opponentDestruction > data.clanDestruction)

        // Left Allied Plate
        ShareCardPrimitives.drawDarkSculptedPanel(
            c, leftX0, arenaTop, leftX0 + plateW, arenaBottom,
            ShareCardTheme.ARENA_BLUE_TOP, ShareCardTheme.ARENA_BLUE_BOTTOM,
            if (ourLeading) ShareCardTheme.FRAME_GOLD_MID else ShareCardTheme.ARENA_BLUE_BORDER,
            radius = 22f, strokeWidth = 3f,
        )
        val ourBadge = data.clanBadgeUrl?.let { assets.remoteImages[it] } ?: warIcon
        ShareCardPrimitives.drawClashCrest(
            c, ourBadge, leftX0 + 18f, arenaTop + 22f, 96f,
            ringColorTop = ShareCardTheme.FRAME_GOLD_BRIGHT,
            ringColorBottom = ShareCardTheme.FRAME_GOLD_DARK,
        )
        if (ourLeading && crownBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, crownBmp, RectF(leftX0 + 42f, arenaTop - 16f, leftX0 + 90f, arenaTop + 28f))
        }
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(data.clanName, 274f, 31f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(data.clanName, assets.displayTypeface)),
            leftX0 + 128f,
            arenaTop + 62f,
            31f,
            Color.WHITE,
            0xFFE9F2FF.toInt(),
            assets.displayTypeface,
        )
        if (goldStar != null) {
            ShareCardPrimitives.drawBitmapInRect(c, goldStar, RectF(leftX0 + 128f, arenaTop + 78f, leftX0 + 168f, arenaTop + 118f))
        }
        val ourStarsStr = "${data.clanStars}"
        val ourStarsW = ShareCardPrimitives.makePaint(44f, Color.WHITE, bold = true, typeface = assets.displayTypeface).measureText(ourStarsStr)
        ShareCardPrimitives.drawClashText(
            c, ourStarsStr, leftX0 + 176f, arenaTop + 114f, 44f,
            ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface,
        )
        ShareCardPrimitives.drawClashText(
            c, "· ${ShareCardPrimitives.formatPct(data.clanDestruction)}%", leftX0 + 186f + ourStarsW, arenaTop + 110f, 27f,
            Color.WHITE, 0xFFD9E6FF.toInt(), assets.displayTypeface,
        )
        ShareCardPrimitives.drawClashProgressBar(
            c, leftX0 + 20f, arenaTop + 150f, plateW - 40f, 20f,
            (data.clanDestruction / 100.0).toFloat(), RibbonTone.GOLD,
        )
        val ourAtkText = if (zh) "已出 ${data.clanAttacksUsed} 刀" else "${data.clanAttacksUsed} Attacks"
        ShareCardPrimitives.drawClashGemPill(
            c, ourAtkText, leftX0 + 20f, arenaTop + 194f, RibbonTone.ROYAL_BLUE, assets.displayTypeface, textSize = 22f, height = 42f,
        )

        // Right Enemy Plate
        ShareCardPrimitives.drawDarkSculptedPanel(
            c, rightX0, arenaTop, rightX0 + plateW, arenaBottom,
            ShareCardTheme.ARENA_CRIMSON_TOP, ShareCardTheme.ARENA_CRIMSON_BOTTOM,
            if (oppLeading) ShareCardTheme.FRAME_GOLD_MID else ShareCardTheme.ARENA_CRIMSON_BORDER,
            radius = 22f, strokeWidth = 3f,
        )
        val oppBadge = data.opponentBadgeUrl?.let { assets.remoteImages[it] } ?: warIcon
        val oppCrestX = rightX0 + plateW - 18f - 96f
        ShareCardPrimitives.drawClashCrest(
            c, oppBadge, oppCrestX, arenaTop + 22f, 96f,
            ringColorTop = 0xFFFF867A.toInt(),
            ringColorBottom = 0xFF8C1B14.toInt(),
        )
        if (oppLeading && crownBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, crownBmp, RectF(oppCrestX + 24f, arenaTop - 16f, oppCrestX + 72f, arenaTop + 28f))
        }
        val oppTextRight = oppCrestX - 16f
        ShareCardPrimitives.drawClashTextRight(
            c,
            ShareCardPrimitives.ellipsize(data.opponentName, 274f, 31f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(data.opponentName, assets.displayTypeface)),
            oppTextRight,
            arenaTop + 62f,
            31f,
            Color.WHITE,
            0xFFFFE4E0.toInt(),
            assets.displayTypeface,
        )
        val oppPctStr = "· ${ShareCardPrimitives.formatPct(data.opponentDestruction)}%"
        val oppPctW = ShareCardPrimitives.makePaint(27f, Color.WHITE, bold = true, typeface = assets.displayTypeface).measureText(oppPctStr)
        val oppStarsStr = "${data.opponentStars}"
        val oppStarsW = ShareCardPrimitives.makePaint(44f, Color.WHITE, bold = true, typeface = assets.displayTypeface).measureText(oppStarsStr)
        ShareCardPrimitives.drawClashTextRight(
            c, oppPctStr, oppTextRight, arenaTop + 110f, 27f,
            Color.WHITE, 0xFFFFD9D5.toInt(), assets.displayTypeface,
        )
        ShareCardPrimitives.drawClashTextRight(
            c, oppStarsStr, oppTextRight - oppPctW - 10f, arenaTop + 114f, 44f,
            ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface,
        )
        if (goldStar != null) {
            val sx = oppTextRight - oppPctW - 10f - oppStarsW - 46f
            ShareCardPrimitives.drawBitmapInRect(c, goldStar, RectF(sx, arenaTop + 78f, sx + 40f, arenaTop + 118f))
        }
        ShareCardPrimitives.drawClashProgressBar(
            c, rightX0 + 20f, arenaTop + 150f, plateW - 40f, 20f,
            (data.opponentDestruction / 100.0).toFloat(), RibbonTone.CRIMSON,
        )
        val oppAtkText = if (zh) "已出 ${data.opponentAttacksUsed} 刀" else "${data.opponentAttacksUsed} Attacks"
        val oppAtkW = ShareCardPrimitives.measureGemPillWidth(oppAtkText, 22f, assets.displayTypeface)
        ShareCardPrimitives.drawClashGemPill(
            c, oppAtkText, rightX0 + plateW - 20f - oppAtkW, arenaTop + 194f, RibbonTone.CRIMSON, assets.displayTypeface, textSize = 22f, height = 42f,
        )

        // Center VS Crossed Swords Medallion
        val vsSize = 196f
        val vsBmp = assets.shareArt[ShareCardTheme.ART_VS_CLASH]
        if (vsBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, vsBmp, RectF(WIDTH / 2f - vsSize / 2f, 202f, WIDTH / 2f + vsSize / 2f, 202f + vsSize))
        }
        ShareCardPrimitives.drawClashTextCenter(
            c, "VS", WIDTH / 2f, 320f, 54f,
            ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface, strokeWidth = 7.5f,
        )

        // Section 1: Single-Column Full-Width Unattacked Clanmates
        ShareCardPrimitives.drawParchmentPlaque(c, PAD, unPlaqueTop, WIDTH - PAD, unPlaqueBottom)
        val unHeader = if (zh) "未出刀成员 (${data.totalUnattackedCount}人)" else "Unattacked Clanmates (${data.totalUnattackedCount})"
        ShareCardPrimitives.drawClashRibbon(
            c = c,
            centerX = WIDTH / 2f,
            topY = unRibbonTop,
            width = 560f,
            height = 68f,
            tone = RibbonTone.CRIMSON,
            title = unHeader,
            displayTf = assets.displayTypeface,
            titleSize = 31f,
        )
        if (hasUnNote) {
            ShareCardPrimitives.drawInkTextRight(
                c,
                if (zh) "仅显示前 ${data.unattackedMembers.size} 位" else "Showing top ${data.unattackedMembers.size}",
                WIDTH - PAD - 24f,
                unPlaqueTop + 60f,
                22f,
                ShareCardTheme.INK_MUTED,
                bold = true,
            )
        }
        val rowX = PAD + 22f
        val rowW = CONTENT_W - 44f
        if (data.unattackedMembers.isEmpty()) {
            ShareCardPrimitives.drawParchmentSlot(
                c, rowX, unInnerTop + 6f, rowX + rowW, unInnerTop + 98f,
                fillColor = 0xFFE9F7DC.toInt(), borderColor = 0xFF79C44B.toInt(),
            )
            ShareCardPrimitives.drawInkTextCenter(
                c,
                if (zh) "全员已出刀完毕" else "All clanmates have attacked",
                WIDTH / 2f,
                unInnerTop + 62f,
                30f,
                ShareCardTheme.EMERALD_TEXT,
                bold = true,
            )
        } else {
            data.unattackedMembers.forEachIndexed { idx, row ->
                val ry = unInnerTop + idx * 94f
                ShareCardPrimitives.drawParchmentSlot(c, rowX, ry, rowX + rowW, ry + 82f)
                ShareCardPrimitives.drawDarkSculptedPanel(
                    c, rowX + 12f, ry + 18f, rowX + 78f, ry + 64f,
                    0xFF6B4729.toInt(), 0xFF472D18.toInt(), 0xFF2B190B.toInt(), radius = 11f, strokeWidth = 1.8f,
                )
                ShareCardPrimitives.drawInkTextCenter(
                    c, "#${row.mapPosition}", rowX + 45f, ry + 50f, 24f, 0xFFFFECC2.toInt(), bold = true, typeface = assets.displayTypeface,
                )
                val thBmp = assets.icons[ArmyCatalog.townHallIcon(row.townHallLevel)]
                if (thBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, thBmp, RectF(rowX + 90f, ry + 14f, rowX + 144f, ry + 68f))
                }
                val pillText = if (zh) "剩${row.attacksLeft}刀" else "${row.attacksLeft} left"
                val pw = ShareCardPrimitives.measureGemPillWidth(pillText, 24f, assets.displayTypeface)
                val nameMaxW = rowW - 156f - pw - 22f
                ShareCardPrimitives.drawInkText(
                    c,
                    ShareCardPrimitives.ellipsize(row.name, nameMaxW, 30f, bold = true),
                    rowX + 156f,
                    ry + 52f,
                    30f,
                    ShareCardTheme.INK_PRIMARY,
                    bold = true,
                )
                ShareCardPrimitives.drawClashGemPill(
                    c, pillText, rowX + rowW - pw - 14f, ry + 19f, RibbonTone.CRIMSON, assets.displayTypeface, textSize = 24f, height = 44f,
                )
            }
        }

        // Section 2: Single-Column Full-Width Un-tripled Enemy Targets
        ShareCardPrimitives.drawParchmentPlaque(c, PAD, tgPlaqueTop, WIDTH - PAD, tgPlaqueBottom)
        val tgHeader = if (zh) "敌方未三星残局 (${data.totalUnTripledCount}个)" else "Un-tripled Targets (${data.totalUnTripledCount})"
        ShareCardPrimitives.drawClashRibbon(
            c = c,
            centerX = WIDTH / 2f,
            topY = tgRibbonTop,
            width = 560f,
            height = 68f,
            tone = RibbonTone.GOLD,
            title = tgHeader,
            displayTf = assets.displayTypeface,
            titleSize = 31f,
        )
        if (hasTgNote) {
            ShareCardPrimitives.drawInkTextRight(
                c,
                if (zh) "仅显示前 ${data.unTripledTargets.size} 个" else "Showing top ${data.unTripledTargets.size}",
                WIDTH - PAD - 24f,
                tgPlaqueTop + 60f,
                22f,
                ShareCardTheme.INK_MUTED,
                bold = true,
            )
        }
        if (data.unTripledTargets.isEmpty()) {
            ShareCardPrimitives.drawParchmentSlot(
                c, rowX, tgInnerTop + 6f, rowX + rowW, tgInnerTop + 98f,
                fillColor = 0xFFE9F7DC.toInt(), borderColor = 0xFF79C44B.toInt(),
            )
            ShareCardPrimitives.drawInkTextCenter(
                c,
                if (zh) "敌方阵地已全三星平推！" else "All enemy bases tripled!",
                WIDTH / 2f,
                tgInnerTop + 62f,
                30f,
                ShareCardTheme.EMERALD_TEXT,
                bold = true,
            )
        } else {
            data.unTripledTargets.forEachIndexed { idx, row ->
                val ry = tgInnerTop + idx * 94f
                ShareCardPrimitives.drawParchmentSlot(c, rowX, ry, rowX + rowW, ry + 82f)
                ShareCardPrimitives.drawDarkSculptedPanel(
                    c, rowX + 12f, ry + 18f, rowX + 78f, ry + 64f,
                    0xFF6B2824.toInt(), 0xFF471815.toInt(), 0xFF2B0D0B.toInt(), radius = 11f, strokeWidth = 1.8f,
                )
                ShareCardPrimitives.drawInkTextCenter(
                    c, "#${row.mapPosition}", rowX + 45f, ry + 50f, 24f, 0xFFFFE5DC.toInt(), bold = true, typeface = assets.displayTypeface,
                )
                val thBmp = assets.icons[ArmyCatalog.townHallIcon(row.townHallLevel)]
                if (thBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, thBmp, RectF(rowX + 90f, ry + 14f, rowX + 144f, ry + 68f))
                }
                val pctStr = "${row.bestDestruction.toInt()}%"
                val pctColor = if (row.bestStars == 0) ShareCardTheme.CRIMSON_TEXT else ShareCardTheme.INK_PRIMARY
                ShareCardPrimitives.drawInkTextRight(
                    c, pctStr, rowX + rowW - 18f, ry + 52f, 29f, pctColor, bold = true, typeface = assets.displayTypeface,
                )
                val starsWidth = 36f * 3 + 4f * 2 // 116f
                val starsX = rowX + rowW - 102f - starsWidth
                ShareCardPrimitives.drawWarStars(
                    c, row.bestStars, starsX, ry + 41f, starSize = 36f, gap = 4f, goldStarBmp = goldStar, emptyStarBmp = emptyStar,
                )
                val nameMaxW = starsX - (rowX + 156f) - 14f
                ShareCardPrimitives.drawInkText(
                    c,
                    ShareCardPrimitives.ellipsize(row.name, nameMaxW, 30f, bold = true),
                    rowX + 156f,
                    ry + 52f,
                    30f,
                    ShareCardTheme.INK_PRIMARY,
                    bold = true,
                )
            }
        }

        ShareCardPrimitives.drawClashFooter(
            c, totalH, data.dateText, zh, assets.villagerBadge,
            assets.shareArt[ShareCardTheme.ART_QR_GITHUB], assets.displayTypeface,
        )
        return bmp
    }

    // -------------------------------------------------------------------------
    // 2. VILLAGE RESUME (CHIEF DOSSIER - Vertical Portrait Big Font)
    // -------------------------------------------------------------------------
    private fun renderVillageResume(
        data: VillageResumeCardData,
        assets: Assets,
        zh: Boolean,
    ): Bitmap {
        val personaTone = ribbonToneForAccent(data.persona.accentKey)
        val infoX = PAD + 174f
        val pillStartY = 156f
        val pillItems = buildList {
            val thText = buildString {
                append(if (zh) "${data.townHallLevel}本" else "TH${data.townHallLevel}")
                data.townHallWeaponLevel?.takeIf { it > 0 }?.let { append(" ★$it") }
            }
            add(thText to RibbonTone.GOLD)
            data.builderHallLevel?.takeIf { it > 0 }?.let { bh ->
                add((if (zh) "${bh}夜" else "BH$bh") to RibbonTone.ROYAL_BLUE)
            }
            add("Lv.${data.expLevel}" to RibbonTone.BRONZE)
            data.leagueName?.takeIf { it.isNotBlank() }?.let {
                add(it to RibbonTone.ELIXIR)
            }
        }
        val pillPositions = layoutWrappedPills(
            items = pillItems,
            startX = infoX,
            startY = pillStartY,
            maxRight = WIDTH - PAD,
            textSize = 27f,
            pillH = 50f,
            hGap = 10f,
            vGap = 10f,
            displayTf = assets.displayTypeface,
        )
        val pillsBottom = pillPositions.maxOfOrNull { it.y + 50f } ?: (pillStartY + 50f)

        val personaTop = maxOf(212f, pillsBottom + 24f)
        val personaH = 148f
        val kpiTop = personaTop + personaH + 24f
        val kpiH = 152f
        val kpiGap = 16f
        val kpiTotalH = kpiH * 2 + kpiGap

        val catRows = ceil(data.categories.size / 2.0).toInt().coerceAtLeast(1)
        val catRibbonTop = kpiTop + kpiTotalH + 28f
        val catPlaqueTop = catRibbonTop + 36f
        val catPlaqueBottom = catPlaqueTop + 56f + catRows * 116f - 12f + 24f

        val heroes = data.heroes.take(5)
        val hasHeroes = heroes.isNotEmpty()
        val heroRows = if (!hasHeroes) 0 else if (heroes.size <= 3) 1 else 2
        val heroRibbonTop = catPlaqueBottom + 28f
        val heroPlaqueTop = heroRibbonTop + 36f
        val heroPlaqueBottom = if (hasHeroes) heroPlaqueTop + 56f + heroRows * 206f - 12f + 24f else catPlaqueBottom

        val hasCosmetics = !data.cosmeticsText.isNullOrBlank()
        val cosmeticsTop = heroPlaqueBottom + 20f
        val cosmeticsH = if (hasCosmetics) 74f else 0f
        val contentEnd = if (hasCosmetics) cosmeticsTop + cosmeticsH else heroPlaqueBottom
        val totalH = (contentEnd + ShareCardTheme.FOOTER_HEIGHT).roundToInt()

        val bmp = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cornerBmp = assets.shareArt[ShareCardTheme.ART_CORNER_GOLD]
        val crownBmp = assets.shareArt[ShareCardTheme.ART_CROWN_GOLD]
        val starBmp = assets.shareArt[ShareCardTheme.ART_STAR_GOLD]

        ShareCardPrimitives.drawClashPosterBoard(c, totalH, personaTone.mid, cornerBmp)
        ShareCardPrimitives.drawHeroStageBackdrop(
            c, assets.shareArt[ShareCardTheme.ART_BG_VILLAGE], stageHeight = 460f, fadeToColor = ShareCardTheme.BOARD_TOP,
        )

        // Crest + Player Identity
        val thBmp = assets.icons[ArmyCatalog.townHallIcon(data.townHallLevel)]
        val leagueBmp = data.leagueIconUrl?.let { assets.remoteImages[it] }
        ShareCardPrimitives.drawClashCrest(c, leagueBmp ?: thBmp, PAD + 8f, 44f, 144f)
        if (leagueBmp != null && thBmp != null) {
            ShareCardPrimitives.drawClashCrest(c, thBmp, PAD + 102f, 138f, 56f, cornerRadius = 15f)
        }

        val maxInfoW = WIDTH - PAD - infoX - 8f
        drawPlayerNameWithVerifiedBadge(
            c = c,
            playerName = data.playerName,
            x = infoX,
            baselineY = 98f,
            maxWidth = maxInfoW,
            textSize = 50f,
            fillBottom = 0xFFFFECC2.toInt(),
            displayTf = assets.displayTypeface,
            isVerified = data.isVerified,
            zh = zh,
            badgeH = 42f,
            badgeGap = 14f,
        )
        val tagLine = buildString {
            append(maskTag(data.playerTag, data.hideTag))
            data.clanName?.takeIf { it.isNotBlank() }?.let { append("  ·  $it") }
        }
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(tagLine, maxInfoW, 27f, bold = true),
            infoX, 138f, 27f, 0xFFFFE7B8.toInt(), 0xFFD9BE8C.toInt(), assets.displayTypeface, strokeWidth = 3.5f,
        )
        pillPositions.forEach { p ->
            ShareCardPrimitives.drawClashGemPill(c, p.text, p.x, p.y, p.tone, assets.displayTypeface, 27f, 50f)
        }

        // Persona Royal Banner (Stacked Title + Tagline, zero overlap)
        val personaBottom = personaTop + personaH
        ShareCardPrimitives.drawDarkSculptedPanel(
            c, PAD, personaTop, WIDTH - PAD, personaBottom,
            darken(personaTone.bottom, 0.45f), darken(personaTone.lipDark, 0.55f),
            personaTone.top, radius = 22f, strokeWidth = 2.8f,
        )
        if (crownBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, crownBmp, RectF(PAD + 22f, personaTop + 38f, PAD + 94f, personaTop + 110f))
        }
        val pTextX = PAD + 112f
        val pMaxW = WIDTH - PAD - 24f - pTextX
        val badgeW = ShareCardPrimitives.drawClashGemPill(
            c, if (zh) "首领档案" else "CHIEF PROFILE",
            pTextX, personaTop + 18f, personaTone, assets.displayTypeface, textSize = 18f, height = 34f,
        )
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(data.persona.title, pMaxW - badgeW - 18f, 38f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(data.persona.title, assets.displayTypeface)),
            pTextX + badgeW + 16f, personaTop + 50f, 38f, Color.WHITE, personaTone.top, assets.displayTypeface,
        )
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(data.persona.tagline, pMaxW, 26f, bold = true),
            pTextX, personaTop + 116f, 26f, 0xFFFFEED0.toInt(), 0xFFD9C29C.toInt(), assets.displayTypeface, strokeWidth = 3.2f,
        )

        // 2x2 BIG KPI Medallion Grid
        val kpiW = (CONTENT_W - kpiGap) / 2f
        val overallColorTop = if (data.overallPct >= 100) ShareCardTheme.EMERALD_BRIGHT else ShareCardTheme.GOLD_BRIGHT
        val overallColorBot = if (data.overallPct >= 100) 0xFF39A81A.toInt() else ShareCardTheme.GOLD_MID
        val timeText = data.remainingBuilderSec?.let { ShareCardPrimitives.formatDaysHours(it, zh) }
            ?: (data.remainingLabSec?.let { ShareCardPrimitives.formatDaysHours(it, zh) } ?: "${data.donations}")
        val timeLabel = if (data.remainingBuilderSec != null) {
            if (zh) "距满本工期" else "Builder Time"
        } else {
            if (zh) "本季捐兵" else "Donations"
        }
        data class KpiSpec(val label: String, val value: String, val iconKey: String, val topCol: Int, val botCol: Int)
        val kpis = listOf(
            KpiSpec(if (zh) "满本总进度" else "Overall Max", "${data.overallPct}%", ArmyCatalog.ICON_GOLD_PASS, overallColorTop, overallColorBot),
            KpiSpec(timeLabel, timeText, ArmyCatalog.ICON_HELPER_HUT, 0xFF74C2FF.toInt(), 0xFF287BE0.toInt()),
            KpiSpec(if (zh) "当前奖杯" else "Trophies", ShareCardPrimitives.formatComma(data.trophies), ArmyCatalog.ICON_TROPHY, ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID),
            KpiSpec(if (zh) "部落战星" else "War Stars", ShareCardPrimitives.formatComma(data.warStars), ArmyCatalog.ICON_WAR_STAR, 0xFFFF7A6E.toInt(), 0xFFD62B1F.toInt()),
        )
        kpis.forEachIndexed { idx, item ->
            val col = idx % 2
            val row = idx / 2
            val x0 = PAD + col * (kpiW + kpiGap)
            val y0 = kpiTop + row * (kpiH + kpiGap)
            ShareCardPrimitives.drawParchmentPlaque(c, x0, y0, x0 + kpiW, y0 + kpiH, radius = 20f)
            val icon = assets.icons[item.iconKey]
            if (icon != null) {
                ShareCardPrimitives.drawBitmapInRect(c, icon, RectF(x0 + 22f, y0 + 18f, x0 + 70f, y0 + 66f))
            }
            ShareCardPrimitives.drawInkText(c, item.label, x0 + 82f, y0 + 52f, 27f, ShareCardTheme.INK_SECONDARY, bold = true)
            val valStr = ShareCardPrimitives.ellipsize(item.value, kpiW - 44f, 52f, bold = true, typeface = assets.displayTypeface)
            ShareCardPrimitives.drawClashText(
                c, valStr, x0 + 24f, y0 + 126f, 52f, item.topCol, item.botCol, assets.displayTypeface, strokeWidth = 5.5f,
            )
        }

        // 2-Column BIG Category Progress Plaque
        ShareCardPrimitives.drawParchmentPlaque(c, PAD, catPlaqueTop, WIDTH - PAD, catPlaqueBottom)
        ShareCardPrimitives.drawClashRibbon(
            c, WIDTH / 2f, catRibbonTop, 500f, 68f, RibbonTone.GOLD,
            if (zh) "各维度毕业进度" else "CATEGORY COMPLETION", assets.displayTypeface, titleSize = 31f,
        )
        val catGap = 16f
        val catW = (CONTENT_W - 48f - catGap) / 2f
        val catInnerTop = catPlaqueTop + 56f
        data.categories.forEachIndexed { idx, item ->
            val col = idx % 2
            val row = idx / 2
            val cx = PAD + 24f + col * (catW + catGap)
            val cy = catInnerTop + row * 116f
            val isMax = item.pct >= 100
            if (isMax) {
                ShareCardPrimitives.drawParchmentSlot(
                    c, cx, cy, cx + catW, cy + 104f,
                    fillColor = 0xFFEFF9E4.toInt(), borderColor = 0xFF70BA44.toInt(),
                )
            } else {
                ShareCardPrimitives.drawParchmentSlot(c, cx, cy, cx + catW, cy + 104f)
            }
            ShareCardPrimitives.drawInkText(c, item.label, cx + 18f, cy + 44f, 29f, ShareCardTheme.INK_PRIMARY, bold = true)
            val pctRight = if (isMax && starBmp != null) {
                ShareCardPrimitives.drawBitmapInRect(c, starBmp, RectF(cx + catW - 48f, cy + 16f, cx + catW - 16f, cy + 48f))
                cx + catW - 56f
            } else {
                cx + catW - 18f
            }
            ShareCardPrimitives.drawInkTextRight(
                c, "${item.pct}%", pctRight, cy + 46f, 32f,
                if (isMax) ShareCardTheme.EMERALD_TEXT else ShareCardTheme.INK_PRIMARY,
                bold = true, typeface = assets.displayTypeface,
            )
            ShareCardPrimitives.drawClashProgressBar(
                c, cx + 18f, cy + 66f, catW - 36f, 20f,
                item.pct / 100f, if (isMax) RibbonTone.EMERALD else RibbonTone.GOLD,
            )
        }

        // Hero Roster 2-Row BIG Grid
        if (hasHeroes) {
            ShareCardPrimitives.drawParchmentPlaque(c, PAD, heroPlaqueTop, WIDTH - PAD, heroPlaqueBottom)
            ShareCardPrimitives.drawClashRibbon(
                c, WIDTH / 2f, heroRibbonTop, 460f, 68f, RibbonTone.ROYAL_BLUE,
                if (zh) "核心英雄战力" else "HERO ROSTER", assets.displayTypeface, titleSize = 31f,
            )
            val hGap = 14f
            val cardW = (CONTENT_W - 48f - hGap * 2f) / 3f
            val hInnerTop = heroPlaqueTop + 56f
            val topRowCount = minOf(heroes.size, 3)
            val botRowCount = (heroes.size - 3).coerceAtLeast(0)

            heroes.forEachIndexed { idx, hero ->
                val row = if (idx < 3) 0 else 1
                val rowCols = if (row == 0) topRowCount else botRowCount
                val col = if (row == 0) idx else idx - 3
                val rowTotalW = rowCols * cardW + (rowCols - 1).coerceAtLeast(0) * hGap
                val rowStartX = WIDTH / 2f - rowTotalW / 2f
                val hx = rowStartX + col * (cardW + hGap)
                val hy = hInnerTop + row * 206f
                val isMax = hero.maxLevel > 0 && hero.level >= hero.maxLevel

                ShareCardPrimitives.drawDarkSculptedPanel(
                    c, hx, hy, hx + cardW, hy + 194f,
                    0xFF2B231D.toInt(), 0xFF18130F.toInt(),
                    if (isMax) ShareCardTheme.EMERALD_BRIGHT else ShareCardTheme.FRAME_GOLD_MID,
                    radius = 18f, strokeWidth = 2.4f,
                )
                val hBmp = hero.iconAsset?.let { assets.icons[it] }
                if (hBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, hBmp, RectF(hx + (cardW - 88f) / 2f, hy + 12f, hx + (cardW + 88f) / 2f, hy + 100f))
                }
                val lvStr = "${hero.level}/${hero.maxLevel}"
                val pillW = ShareCardPrimitives.measureGemPillWidth(lvStr, 23f, assets.displayTypeface)
                ShareCardPrimitives.drawClashGemPill(
                    c, lvStr, hx + (cardW - pillW) / 2f, hy + 106f,
                    if (isMax) RibbonTone.EMERALD else RibbonTone.GOLD,
                    assets.displayTypeface, textSize = 23f, height = 38f,
                )
                ShareCardPrimitives.drawInkTextCenter(
                    c,
                    ShareCardPrimitives.ellipsize(hero.name, cardW - 18f, 25f, bold = true),
                    hx + cardW / 2f, hy + 176f, 25f, 0xFFF5E2C4.toInt(), bold = true,
                )
            }
        }

        if (hasCosmetics) {
            ShareCardPrimitives.drawHighlightedGoldSlot(c, PAD, cosmeticsTop, WIDTH - PAD, cosmeticsTop + cosmeticsH, radius = 18f)
            ShareCardPrimitives.drawInkTextCenter(
                c,
                ShareCardPrimitives.ellipsize(data.cosmeticsText.orEmpty(), CONTENT_W - 40f, 26f, bold = true),
                WIDTH / 2f, cosmeticsTop + 47f, 26f, ShareCardTheme.INK_PRIMARY, bold = true,
            )
        }

        ShareCardPrimitives.drawClashFooter(
            c, totalH, data.dateText, zh, assets.villagerBadge,
            assets.shareArt[ShareCardTheme.ART_QR_GITHUB], assets.displayTypeface,
        )
        return bmp
    }

    // -------------------------------------------------------------------------
    // 3. CWL STANDINGS & BONUS DISTRIBUTION (Vertical Portrait Big Font)
    // -------------------------------------------------------------------------
    private fun renderCwlSummary(
        data: CwlSummaryCardData,
        assets: Assets,
        zh: Boolean,
    ): Bitmap {
        val pillItems = buildList {
            data.season?.takeIf { it.isNotBlank() }?.let { add(it to RibbonTone.BRONZE) }
            data.warLeagueName?.takeIf { it.isNotBlank() }?.let { add(it to RibbonTone.GOLD) }
            data.clanName?.takeIf { it.isNotBlank() }?.let { add(it to RibbonTone.ROYAL_BLUE) }
        }
        val pillStartX = PAD + 144f
        val pillPositions = layoutWrappedPills(
            items = pillItems,
            startX = pillStartX,
            startY = 118f,
            maxRight = WIDTH - PAD,
            textSize = 27f,
            pillH = 50f,
            hGap = 10f,
            vGap = 10f,
            displayTf = assets.displayTypeface,
        )
        val pillsBottom = pillPositions.maxOfOrNull { it.y + 50f } ?: 168f

        val standingsCount = data.standings.size.coerceAtLeast(1)
        val stRibbonTop = maxOf(196f, pillsBottom + 24f)
        val stPlaqueTop = stRibbonTop + 36f
        val stInnerTop = stPlaqueTop + 88f
        val stPlaqueBottom = stInnerTop + standingsCount * 86f - 10f + 24f

        val hasBonus = data.bonusCandidates.isNotEmpty()
        val bnRibbonTop = stPlaqueBottom + 28f
        val bnPlaqueTop = bnRibbonTop + 36f
        val bnInnerTop = bnPlaqueTop + 56f
        val bnPlaqueBottom = if (hasBonus) bnInnerTop + data.bonusCandidates.size * 92f - 12f + 24f else stPlaqueBottom

        val totalH = (bnPlaqueBottom + ShareCardTheme.FOOTER_HEIGHT).roundToInt()

        val bmp = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cornerBmp = assets.shareArt[ShareCardTheme.ART_CORNER_GOLD]
        val starBmp = assets.shareArt[ShareCardTheme.ART_STAR_GOLD]
        val crownBmp = assets.shareArt[ShareCardTheme.ART_CROWN_GOLD]
        val cwlIcon = assets.icons[ArmyCatalog.ICON_CWL]
        val medalIcon = assets.icons[ArmyCatalog.ICON_LEAGUE_MEDALS]

        ShareCardPrimitives.drawClashPosterBoard(c, totalH, ShareCardTheme.GOLD_MID, cornerBmp)
        ShareCardPrimitives.drawHeroStageBackdrop(
            c, assets.shareArt[ShareCardTheme.ART_BG_CWL], stageHeight = 360f, fadeToColor = ShareCardTheme.BOARD_TOP,
        )

        // Hero Crest + Championship Title + Wrapped Pills
        val crestBmp = data.clanBadgeUrl?.let { assets.remoteImages[it] } ?: cwlIcon
        ShareCardPrimitives.drawClashCrest(c, crestBmp, PAD + 8f, 50f, 114f)
        if (crownBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, crownBmp, RectF(PAD + 40f, 16f, PAD + 92f, 60f))
        }
        val title = if (zh) "部落对战联赛 · 积分与奖励榜" else "Clan War League Summary"
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(title, WIDTH - PAD - pillStartX - 8f, 38f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(title, assets.displayTypeface)),
            pillStartX, 96f, 38f, ShareCardTheme.GOLD_BRIGHT, Color.WHITE, assets.displayTypeface,
        )
        pillPositions.forEach { p ->
            ShareCardPrimitives.drawClashGemPill(c, p.text, p.x, p.y, p.tone, assets.displayTypeface, 27f, 50f)
        }

        // Group Standings Parchment Plaque
        ShareCardPrimitives.drawParchmentPlaque(c, PAD, stPlaqueTop, WIDTH - PAD, stPlaqueBottom)
        ShareCardPrimitives.drawClashRibbon(
            c, WIDTH / 2f, stRibbonTop, 480f, 68f, RibbonTone.GOLD,
            if (zh) "小组积分榜" else "GROUP STANDINGS", assets.displayTypeface, titleSize = 32f,
        )

        val rowLeft = PAD + 22f
        val rowRight = WIDTH - PAD - 22f
        ShareCardPrimitives.drawInkText(c, if (zh) "排名" else "RANK", rowLeft + 14f, stPlaqueTop + 72f, 22f, ShareCardTheme.INK_MUTED, bold = true)
        ShareCardPrimitives.drawInkText(c, if (zh) "部落" else "CLAN", rowLeft + 142f, stPlaqueTop + 72f, 22f, ShareCardTheme.INK_MUTED, bold = true)
        ShareCardPrimitives.drawInkTextRight(c, if (zh) "胜场" else "WINS", rowRight - 252f, stPlaqueTop + 72f, 22f, ShareCardTheme.INK_MUTED, bold = true)
        ShareCardPrimitives.drawInkTextRight(c, if (zh) "总星" else "STARS", rowRight - 124f, stPlaqueTop + 72f, 22f, ShareCardTheme.INK_MUTED, bold = true)
        ShareCardPrimitives.drawInkTextRight(c, if (zh) "摧毁率" else "DESTR.", rowRight - 14f, stPlaqueTop + 72f, 22f, ShareCardTheme.INK_MUTED, bold = true)

        data.standings.forEachIndexed { idx, row ->
            val ry = stInnerTop + idx * 86f
            if (row.isOurClan) {
                ShareCardPrimitives.drawHighlightedGoldSlot(c, rowLeft, ry, rowRight, ry + 76f)
            } else {
                ShareCardPrimitives.drawParchmentSlot(c, rowLeft, ry, rowRight, ry + 76f)
            }
            val isPromo = row.rank <= data.promoCount
            val isDemo = data.standings.size >= 4 && row.rank > data.standings.size - data.demoCount

            val (rTop, rBot, rBorder) = when (row.rank) {
                1 -> Triple(0xFFFFE169.toInt(), 0xFFD9870A.toInt(), 0xFF704003.toInt())
                2 -> Triple(0xFFE6EEF7.toInt(), 0xFF93A5BA.toInt(), 0xFF3E4B59.toInt())
                3 -> Triple(0xFFE8A46B.toInt(), 0xFFA85923.toInt(), 0xFF4F2409.toInt())
                else -> Triple(0xFF6B5542.toInt(), 0xFF453427.toInt(), 0xFF261B12.toInt())
            }
            ShareCardPrimitives.drawDarkSculptedPanel(
                c, rowLeft + 12f, ry + 15f, rowLeft + 70f, ry + 61f, rTop, rBot, rBorder, radius = 11f, strokeWidth = 1.8f,
            )
            val rankTextColor = if (row.rank <= 3) 0xFF241305.toInt() else 0xFFF5E6CF.toInt()
            ShareCardPrimitives.drawInkTextCenter(
                c, "#${row.rank}", rowLeft + 41f, ry + 47f, 24f, rankTextColor, bold = true, typeface = assets.displayTypeface,
            )

            if (isPromo) {
                ShareCardPrimitives.drawInkText(c, "▲", rowLeft + 78f, ry + 46f, 20f, ShareCardTheme.EMERALD_TEXT, bold = true)
            } else if (isDemo) {
                ShareCardPrimitives.drawInkText(c, "▼", rowLeft + 78f, ry + 46f, 20f, ShareCardTheme.CRIMSON_TEXT, bold = true)
            }

            val cBadge = row.badgeUrl?.let { assets.remoteImages[it] } ?: cwlIcon
            if (cBadge != null) {
                ShareCardPrimitives.drawBitmapInRect(c, cBadge, RectF(rowLeft + 106f, ry + 16f, rowLeft + 150f, ry + 60f))
            }
            val nameMaxW = (rowRight - 332f) - (rowLeft + 164f)
            ShareCardPrimitives.drawInkText(
                c,
                ShareCardPrimitives.ellipsize(row.name, nameMaxW, 29f, bold = true),
                rowLeft + 164f, ry + 49f, 29f, ShareCardTheme.INK_PRIMARY, bold = true,
            )

            val winStr = if (zh) "${row.warsWon}胜" else "${row.warsWon}W"
            ShareCardPrimitives.drawInkTextRight(c, winStr, rowRight - 252f, ry + 48f, 25f, ShareCardTheme.INK_SECONDARY, bold = true)

            if (starBmp != null) {
                ShareCardPrimitives.drawBitmapInRect(c, starBmp, RectF(rowRight - 216f, ry + 22f, rowRight - 184f, ry + 54f))
            }
            ShareCardPrimitives.drawClashTextRight(
                c, "${row.stars}", rowRight - 124f, ry + 49f, 32f,
                ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface, strokeWidth = 4f,
            )
            ShareCardPrimitives.drawInkTextRight(
                c, "${row.destruction.toInt()}%", rowRight - 14f, ry + 48f, 25f, ShareCardTheme.INK_PRIMARY, bold = true, typeface = assets.displayTypeface,
            )
        }

        // Single-Column Full-Width Bonus Medal Candidates
        if (hasBonus) {
            ShareCardPrimitives.drawParchmentPlaque(c, PAD, bnPlaqueTop, WIDTH - PAD, bnPlaqueBottom)
            val bonusTitle = if (zh) {
                data.minBonuses?.let { "额外奖励建议榜 (保底 $it 份)" } ?: "额外奖励建议榜"
            } else {
                data.minBonuses?.let { "CWL BONUS CANDIDATES (MIN $it)" } ?: "CWL BONUS CANDIDATES"
            }
            ShareCardPrimitives.drawClashRibbon(
                c, WIDTH / 2f, bnRibbonTop, 640f, 68f, RibbonTone.EMERALD,
                bonusTitle, assets.displayTypeface, titleSize = 29f, leadingIcon = medalIcon,
            )

            val guaranteed = data.minBonuses ?: 0
            data.bonusCandidates.forEachIndexed { idx, m ->
                val ry = bnInnerTop + idx * 92f
                val isGuaranteed = guaranteed > 0 && m.rank <= guaranteed
                if (isGuaranteed) {
                    ShareCardPrimitives.drawHighlightedGoldSlot(c, rowLeft, ry, rowRight, ry + 80f)
                } else {
                    ShareCardPrimitives.drawParchmentSlot(c, rowLeft, ry, rowRight, ry + 80f)
                }
                ShareCardPrimitives.drawDarkSculptedPanel(
                    c, rowLeft + 12f, ry + 17f, rowLeft + 68f, ry + 63f,
                    if (isGuaranteed) 0xFFFFD85E.toInt() else 0xFF6B5542.toInt(),
                    if (isGuaranteed) 0xFFD9870A.toInt() else 0xFF453427.toInt(),
                    0xFF2B190B.toInt(), radius = 11f, strokeWidth = 1.8f,
                )
                ShareCardPrimitives.drawInkTextCenter(
                    c, "${m.rank}", rowLeft + 40f, ry + 49f, 24f,
                    if (isGuaranteed) 0xFF241305.toInt() else 0xFFFFECC2.toInt(),
                    bold = true, typeface = assets.displayTypeface,
                )
                val thBmp = assets.icons[ArmyCatalog.townHallIcon(m.townHallLevel)]
                if (thBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, thBmp, RectF(rowLeft + 80f, ry + 14f, rowLeft + 132f, ry + 66f))
                }
                val statStr = "${m.stars}★  ${m.attacksUsed}/${m.attacksPossible}"
                val sw = ShareCardPrimitives.measureGemPillWidth(statStr, 23f, assets.displayTypeface)
                ShareCardPrimitives.drawInkText(
                    c,
                    ShareCardPrimitives.ellipsize(m.name, (rowRight - rowLeft) - 148f - sw - 24f, 30f, bold = true),
                    rowLeft + 146f, ry + 51f, 30f, ShareCardTheme.INK_PRIMARY, bold = true,
                )
                ShareCardPrimitives.drawClashGemPill(
                    c, statStr, rowRight - sw - 14f, ry + 18f, RibbonTone.EMERALD, assets.displayTypeface, textSize = 23f, height = 44f,
                )
            }
        }

        ShareCardPrimitives.drawClashFooter(
            c, totalH, data.dateText, zh, assets.villagerBadge,
            assets.shareArt[ShareCardTheme.ART_QR_GITHUB], assets.displayTypeface,
        )
        return bmp
    }

    // -------------------------------------------------------------------------
    // 4. LEGEND LEAGUE DAILY BATTLE CARD (TRUE Vertical Portrait ~1080x1580)
    // -------------------------------------------------------------------------
    private fun renderLegendDay(
        data: LegendDayCardData,
        assets: Assets,
        zh: Boolean,
    ): Bitmap {
        val hasSeason = data.seasonAvgOffense != null || data.seasonAvgDefense != null || data.seasonAttackTriples != null
        val trophyBannerTop = 216f
        val trophyBannerBot = 310f
        val heroTop = 334f
        val heroBottom = 848f
        val seasonRibbonTop = heroBottom + 28f
        val seasonPlaqueTop = seasonRibbonTop + 36f
        val seasonPlaqueBottom = if (hasSeason) seasonPlaqueTop + 206f else heroBottom
        val totalH = (seasonPlaqueBottom + ShareCardTheme.FOOTER_HEIGHT).roundToInt()

        val bmp = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cornerBmp = assets.shareArt[ShareCardTheme.ART_CORNER_GOLD]
        val crownBmp = assets.shareArt[ShareCardTheme.ART_CROWN_GOLD]
        val starBmp = assets.shareArt[ShareCardTheme.ART_STAR_GOLD]
        val trophyBmp = assets.icons[ArmyCatalog.ICON_TROPHY]

        ShareCardPrimitives.drawClashPosterBoard(
            c, totalH, ShareCardTheme.LEGEND_BORDER_ELIXIR, cornerBmp,
            boardTop = 0xFF1A1128.toInt(), boardMid = 0xFF231636.toInt(), boardBottom = 0xFF140C20.toInt(),
        )
        ShareCardPrimitives.drawHeroStageBackdrop(
            c, assets.shareArt[ShareCardTheme.ART_BG_LEGEND], stageHeight = 420f, fadeToColor = 0xFF1A1128.toInt(),
        )

        // Header Identity
        val badgeBmp = data.leagueIconUrl?.let { assets.remoteImages[it] } ?: assets.icons[ArmyCatalog.townHallIcon(data.townHallLevel)]
        ShareCardPrimitives.drawClashCrest(
            c, badgeBmp, PAD + 8f, 44f, 132f,
            ringColorTop = 0xFFE38BFF.toInt(), ringColorBottom = 0xFF6B1FA6.toInt(),
            innerBgTop = 0xFF2C1747.toInt(), innerBgBottom = 0xFF180A2B.toInt(),
        )
        val hx = PAD + 160f
        val hMaxW = WIDTH - PAD - hx - 8f
        drawPlayerNameWithVerifiedBadge(
            c = c,
            playerName = data.playerName,
            x = hx,
            baselineY = 92f,
            maxWidth = hMaxW,
            textSize = 46f,
            fillBottom = 0xFFF3E2FF.toInt(),
            displayTf = assets.displayTypeface,
            isVerified = data.isVerified,
            zh = zh,
            badgeH = 38f,
            badgeGap = 12f,
        )
        ShareCardPrimitives.drawClashText(
            c, "${maskTag(data.playerTag, data.hideTag)}  ·  ${data.day}",
            hx, 130f, 26f, 0xFFE5D2FF.toInt(), 0xFFC2A3EB.toInt(), assets.displayTypeface, strokeWidth = 3.2f,
        )
        ShareCardPrimitives.drawClashGemPill(
            c, if (zh) "今日传奇战报" else "LEGEND DAY REPORT",
            hx, 148f, RibbonTone.ELIXIR, assets.displayTypeface, textSize = 27f, height = 50f,
        )

        // Dedicated Golden Current-Trophy Banner
        ShareCardPrimitives.drawDarkSculptedPanel(
            c, PAD, trophyBannerTop, WIDTH - PAD, trophyBannerBot,
            0xFF2F1C4D.toInt(), 0xFF1D1033.toInt(), ShareCardTheme.LEGEND_BORDER_GOLD, radius = 20f, strokeWidth = 2.6f,
        )
        if (trophyBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, trophyBmp, RectF(PAD + 24f, trophyBannerTop + 20f, PAD + 78f, trophyBannerTop + 74f))
        }
        ShareCardPrimitives.drawClashText(
            c, if (zh) "当前传奇奖杯" else "CURRENT TROPHIES",
            PAD + 94f, trophyBannerTop + 58f, 28f, 0xFFFFEED0.toInt(), 0xFFD9C29C.toInt(), assets.displayTypeface, strokeWidth = 3.2f,
        )
        ShareCardPrimitives.drawClashTextRight(
            c, ShareCardPrimitives.formatComma(data.trophies),
            WIDTH - PAD - 28f, trophyBannerTop + 65f, 52f, ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface,
        )

        // Royal Twilight Centerpiece Plaque
        val netPositive = data.netTrophies >= 0
        ShareCardPrimitives.drawDarkSculptedPanel(
            c, PAD, heroTop, WIDTH - PAD, heroBottom,
            ShareCardTheme.LEGEND_BG_TOP, ShareCardTheme.LEGEND_BG_BOTTOM,
            ShareCardTheme.LEGEND_BORDER_GOLD, radius = 24f, strokeWidth = 3f,
        )
        val netLabel = if (zh) "今日净胜杯" else "NET TROPHIES TODAY"
        val netLabelTf = ShareCardPrimitives.resolveDisplayTypeface(netLabel, assets.displayTypeface)
        val netLabelW = ShareCardPrimitives.makePaint(33f, Color.WHITE, bold = true, typeface = netLabelTf).measureText(netLabel)
        val crownSz = if (crownBmp != null) 46f else 0f
        val crownGap = if (crownBmp != null) 12f else 0f
        val hdrStartX = WIDTH / 2f - (crownSz + crownGap + netLabelW) / 2f
        if (crownBmp != null) {
            ShareCardPrimitives.drawBitmapInRect(c, crownBmp, RectF(hdrStartX, heroTop + 20f, hdrStartX + crownSz, heroTop + 66f))
        }
        ShareCardPrimitives.drawClashText(
            c, netLabel, hdrStartX + crownSz + crownGap, heroTop + 56f, 33f,
            ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface,
        )
        val sign = if (netPositive) "+" else ""
        val netTopCol = if (netPositive) 0xFFA4FF78.toInt() else 0xFFFF8F85.toInt()
        val netBotCol = if (netPositive) 0xFF3CC41C.toInt() else 0xFFE32B1E.toInt()
        ShareCardPrimitives.drawClashTextCenter(
            c, "$sign${data.netTrophies}", WIDTH / 2f, heroTop + 188f, 134f,
            netTopCol, netBotCol, assets.displayTypeface, strokeWidth = 10f,
        )

        // Stacked Vertical Full-Width Offense & Defense Battle Tablets
        val bx = PAD + 26f
        val bw = CONTENT_W - 52f
        val bh = 120f
        val by1 = heroTop + 234f
        val by2 = by1 + bh + 16f

        ShareCardPrimitives.drawDarkSculptedPanel(
            c, bx, by1, bx + bw, by1 + bh,
            0xFF1A3321.toInt(), 0xFF112116.toInt(), 0xFF66D141.toInt(), radius = 18f, strokeWidth = 2.4f,
        )
        ShareCardPrimitives.drawInkText(
            c, if (zh) "进攻收获 (${data.attackCount}/8)" else "Offense (${data.attackCount}/8)",
            bx + 24f, by1 + 52f, 30f, 0xFFBAE8A8.toInt(), bold = true,
        )
        ShareCardPrimitives.drawClashTextRight(
            c, "+${data.attackTrophies}", bx + bw - 24f, by1 + 60f, 50f,
            0xFFA4FF78.toInt(), 0xFF42C71E.toInt(), assets.displayTypeface, strokeWidth = 4.8f,
        )
        ShareCardPrimitives.drawClashProgressBar(c, bx + 24f, by1 + 80f, bw - 48f, 20f, data.attackCount / 8f, RibbonTone.EMERALD)

        ShareCardPrimitives.drawDarkSculptedPanel(
            c, bx, by2, bx + bw, by2 + bh,
            0xFF3B1A1E.toInt(), 0xFF241013.toInt(), 0xFFFF6157.toInt(), radius = 18f, strokeWidth = 2.4f,
        )
        ShareCardPrimitives.drawInkText(
            c, if (zh) "防守失分 (${data.defenseCount}/8)" else "Defense (${data.defenseCount}/8)",
            bx + 24f, by2 + 52f, 30f, 0xFFFFBABA.toInt(), bold = true,
        )
        ShareCardPrimitives.drawClashTextRight(
            c, "-${data.defenseTrophies}", bx + bw - 24f, by2 + 60f, 50f,
            0xFFFF968E.toInt(), 0xFFE32E20.toInt(), assets.displayTypeface, strokeWidth = 4.8f,
        )
        ShareCardPrimitives.drawClashProgressBar(c, bx + 24f, by2 + 80f, bw - 48f, 20f, data.defenseCount / 8f, RibbonTone.CRIMSON)

        // Season Legend Stats Parchment Plaque
        if (hasSeason) {
            ShareCardPrimitives.drawParchmentPlaque(c, PAD, seasonPlaqueTop, WIDTH - PAD, seasonPlaqueBottom)
            ShareCardPrimitives.drawClashRibbon(
                c, WIDTH / 2f, seasonRibbonTop, 500f, 68f, RibbonTone.GOLD,
                if (zh) "本赛季传奇表现" else "SEASON LEGEND STATS", assets.displayTypeface, titleSize = 31f,
            )
            val sGap = 14f
            val sW = (CONTENT_W - 48f - sGap * 2f) / 3f
            val sTop = seasonPlaqueTop + 56f
            data class StatTile(val label: String, val value: String, val colTop: Int, val colBot: Int, val withStar: Boolean = false)
            val stats = listOf(
                StatTile(if (zh) "场均进攻" else "Avg Offense", data.seasonAvgOffense?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-", 0xFF7BE848.toInt(), 0xFF2FA312.toInt()),
                StatTile(if (zh) "场均防守" else "Avg Defense", data.seasonAvgDefense?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-", 0xFF74C2FF.toInt(), 0xFF2475DB.toInt()),
                StatTile(if (zh) "进攻三星数" else "Attack 3★", data.seasonAttackTriples?.toString() ?: "-", ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, withStar = true),
            )
            stats.forEachIndexed { idx, st ->
                val sx = PAD + 24f + idx * (sW + sGap)
                ShareCardPrimitives.drawParchmentSlot(c, sx, sTop, sx + sW, sTop + 126f)
                ShareCardPrimitives.drawInkText(c, st.label, sx + 18f, sTop + 42f, 24f, ShareCardTheme.INK_SECONDARY, bold = true)
                var vx = sx + 18f
                if (st.withStar && starBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, starBmp, RectF(vx, sTop + 62f, vx + 36f, sTop + 98f))
                    vx += 44f
                }
                ShareCardPrimitives.drawClashText(
                    c, st.value, vx, sTop + 98f, 40f, st.colTop, st.colBot, assets.displayTypeface, strokeWidth = 4.4f,
                )
            }
        }

        ShareCardPrimitives.drawClashFooter(
            c, totalH, data.dateText, zh, assets.villagerBadge,
            assets.shareArt[ShareCardTheme.ART_QR_GITHUB], assets.displayTypeface,
        )
        return bmp
    }

    // -------------------------------------------------------------------------
    // 5. LIBRARY BASE BLUEPRINT / ARMY STRATEGY DECK (Vertical Portrait Big Font)
    // -------------------------------------------------------------------------
    private fun renderLibraryItem(
        data: LibraryShareCardData,
        assets: Assets,
        zh: Boolean,
    ): Bitmap {
        val tx = PAD + 162f
        val pillItems = data.pills.take(4).mapIndexed { idx, pill ->
            val pTone = when {
                idx == 0 -> if (data.isBase) RibbonTone.GOLD else RibbonTone.ROYAL_BLUE
                pill.contains("PRO", ignoreCase = true) || pill.contains("职业") -> RibbonTone.CRIMSON
                pill.contains("胜率") || pill.contains("WR") -> RibbonTone.EMERALD
                else -> RibbonTone.BRONZE
            }
            pill to pTone
        }
        val pillPositions = layoutWrappedPills(
            items = pillItems,
            startX = tx,
            startY = 158f,
            maxRight = WIDTH - PAD,
            textSize = 31f,
            pillH = 58f,
            hGap = 12f,
            vGap = 12f,
            displayTf = assets.displayTypeface,
        )
        val pillsBottom = pillPositions.maxOfOrNull { it.y + 58f } ?: 216f

        val previewBmp = assets.remoteImages["__preview__"]
        val previewBoxH = if (data.isBase) {
            if (previewBmp != null) {
                val aspect = (previewBmp.height.toFloat() / previewBmp.width.coerceAtLeast(1)).coerceIn(0.68f, 1.05f)
                ((CONTENT_W - 36f) * aspect + 36f)
            } else {
                560f
            }
        } else 0f

        val unitCols = 2
        val unitRows = ceil(data.units.size / unitCols.toDouble()).toInt().coerceAtLeast(1)
        val hasUnits = !data.isBase && data.units.isNotEmpty()
        val hasTags = data.isBase && data.tags.isNotEmpty()
        val hasReadiness = !data.readinessLabel.isNullOrBlank()
        val hasCopy = !data.copyUrl.isNullOrBlank()

        var yCursor = maxOf(228f, pillsBottom + 24f)
        val previewTop = yCursor
        if (previewBoxH > 0f) {
            yCursor += previewBoxH + 22f
        }
        val tagPositions = if (hasTags) {
            layoutWrappedPills(
                items = data.tags.take(5).map { "#$it" to RibbonTone.BRONZE },
                startX = PAD,
                startY = yCursor,
                maxRight = WIDTH - PAD,
                textSize = 30f,
                pillH = 56f,
                hGap = 12f,
                vGap = 12f,
                displayTf = assets.displayTypeface,
            )
        } else emptyList()
        if (tagPositions.isNotEmpty()) {
            yCursor = tagPositions.maxOf { it.y + 56f } + 22f
        }

        val unitsRibbonTop = yCursor
        val unitsPlaqueTop = unitsRibbonTop + 36f
        val unitsPlaqueBottom = if (hasUnits) unitsPlaqueTop + 56f + unitRows * 152f - 14f + 24f else yCursor
        if (hasUnits) {
            yCursor = unitsPlaqueBottom + 24f
        }
        val readinessTop = yCursor
        val readinessH = if (hasReadiness) 94f else 0f
        if (hasReadiness) {
            yCursor += readinessH + 20f
        }
        val copyTop = yCursor
        val copyH = if (hasCopy) 104f else 0f
        if (hasCopy) {
            yCursor += copyH
        }

        val totalH = (yCursor + ShareCardTheme.FOOTER_HEIGHT).roundToInt()

        val bmp = Bitmap.createBitmap(WIDTH, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cornerBmp = assets.shareArt[ShareCardTheme.ART_CORNER_GOLD]
        val mainTone = if (data.isBase) RibbonTone.GOLD else RibbonTone.ROYAL_BLUE

        ShareCardPrimitives.drawClashPosterBoard(c, totalH, mainTone.mid, cornerBmp)
        ShareCardPrimitives.drawHeroStageBackdrop(
            c, assets.shareArt[ShareCardTheme.ART_BG_TACTICS], stageHeight = 360f, fadeToColor = ShareCardTheme.BOARD_TOP,
        )

        // Crest + Title + Wrapped Pills
        val hallIcon = data.hallLevel?.let { lvl ->
            val key = if (data.village == "builder") "1000034" else ArmyCatalog.townHallIcon(lvl)
            assets.icons[key]
        }
        ShareCardPrimitives.drawClashCrest(
            c, hallIcon, PAD + 8f, 44f, 136f,
            ringColorTop = mainTone.top, ringColorBottom = mainTone.lipDark,
        )
        val maxW = WIDTH - PAD - tx - 8f
        ShareCardPrimitives.drawClashText(
            c,
            ShareCardPrimitives.ellipsize(data.title, maxW, 50f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(data.title, assets.displayTypeface)),
            tx, 94f, 50f, Color.WHITE, 0xFFFFECC2.toInt(), assets.displayTypeface,
        )
        val subLine = listOfNotNull(
            data.authorName?.let { if (zh) "作者: $it" else "By $it" },
            data.subtitle.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ")
        if (subLine.isNotBlank()) {
            ShareCardPrimitives.drawClashText(
                c,
                ShareCardPrimitives.ellipsize(subLine, maxW, 31f, bold = true),
                tx, 138f, 31f, 0xFFFFE5B8.toInt(), 0xFFD9B886.toInt(), assets.displayTypeface, strokeWidth = 3.4f,
            )
        }
        pillPositions.forEach { p ->
            ShareCardPrimitives.drawClashGemPill(c, p.text, p.x, p.y, p.tone, assets.displayTypeface, 31f, 58f)
        }

        // Base Gallery Frame (Vertical Portrait Proportions)
        if (previewBoxH > 0f) {
            ShareCardPrimitives.drawDarkSculptedPanel(
                c, PAD, previewTop, WIDTH - PAD, previewTop + previewBoxH,
                0xFF3B291B.toInt(), 0xFF21160E.toInt(), ShareCardTheme.FRAME_GOLD_MID, radius = 22f, strokeWidth = 3f,
            )
            if (previewBmp != null) {
                val dst = RectF(PAD + 18f, previewTop + 18f, WIDTH - PAD - 18f, previewTop + previewBoxH - 18f)
                ShareCardPrimitives.drawBitmapCenterCropRounded(c, previewBmp, dst, 14f)
            } else {
                ShareCardPrimitives.drawParchmentPlaque(
                    c, PAD + 18f, previewTop + 18f, WIDTH - PAD - 18f, previewTop + previewBoxH - 18f, radius = 16f,
                )
                if (hallIcon != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, hallIcon, RectF(WIDTH / 2f - 82f, previewTop + previewBoxH / 2f - 124f, WIDTH / 2f + 82f, previewTop + previewBoxH / 2f + 40f))
                }
                ShareCardPrimitives.drawInkTextCenter(
                    c,
                    if (zh) "阵型预览图暂未缓存" else "Base layout preview",
                    WIDTH / 2f, previewTop + previewBoxH / 2f + 94f, 40f, ShareCardTheme.INK_PRIMARY, bold = true,
                )
                ShareCardPrimitives.drawInkTextCenter(
                    c,
                    if (zh) "可直接通过下方链接一键导入游戏" else "Use the copy link below to deploy in-game",
                    WIDTH / 2f, previewTop + previewBoxH / 2f + 144f, 31f, ShareCardTheme.INK_SECONDARY, bold = true,
                )
            }
        }

        tagPositions.forEach { t ->
            ShareCardPrimitives.drawClashGemPill(c, t.text, t.x, t.y, t.tone, assets.displayTypeface, 30f, 56f)
        }

        // 2-Column BIG Army Camp Troop Cards
        if (hasUnits) {
            ShareCardPrimitives.drawParchmentPlaque(c, PAD, unitsPlaqueTop, WIDTH - PAD, unitsPlaqueBottom)
            ShareCardPrimitives.drawClashRibbon(
                c, WIDTH / 2f, unitsRibbonTop, 500f, 68f, RibbonTone.ROYAL_BLUE,
                if (zh) "配兵组成一览" else "ARMY COMPOSITION", assets.displayTypeface, titleSize = 33f,
            )
            val uGap = 16f
            val uW = (CONTENT_W - 48f - uGap) / unitCols
            val uInnerTop = unitsPlaqueTop + 56f
            data.units.forEachIndexed { idx, u ->
                val col = idx % unitCols
                val r = idx / unitCols
                val ux = PAD + 24f + col * (uW + uGap)
                val uy = uInnerTop + r * 152f
                val uTone = when (u.kind.lowercase(Locale.US)) {
                    "hero" -> RibbonTone.GOLD
                    "spell" -> RibbonTone.ELIXIR
                    "siege" -> RibbonTone.BRONZE
                    "cc" -> RibbonTone.EMERALD
                    else -> RibbonTone.ROYAL_BLUE
                }
                ShareCardPrimitives.drawDarkSculptedPanel(
                    c, ux, uy, ux + uW, uy + 138f,
                    darken(uTone.bottom, 0.35f), 0xFF16110D.toInt(), uTone.top, radius = 18f, strokeWidth = 2.4f,
                )
                val uBmp = u.iconAsset?.let { assets.icons[it] }
                if (uBmp != null) {
                    ShareCardPrimitives.drawBitmapInRect(c, uBmp, RectF(ux + 16f, uy + 24f, ux + 104f, uy + 112f))
                }
                val countWidth = if (u.count > 0) {
                    val cntStr = "×${u.count}"
                    ShareCardPrimitives.drawClashTextRight(
                        c, cntStr, ux + uW - 18f, uy + 86f, 52f,
                        ShareCardTheme.GOLD_BRIGHT, ShareCardTheme.GOLD_MID, assets.displayTypeface, strokeWidth = 5.2f,
                    )
                    ShareCardPrimitives.makePaint(52f, Color.WHITE, bold = true, typeface = assets.displayTypeface).measureText(cntStr) + 18f
                } else 0f
                val uNameMaxW = uW - 120f - countWidth - 18f
                ShareCardPrimitives.drawInkText(
                    c,
                    ShareCardPrimitives.ellipsize(u.name, uNameMaxW, 33f, bold = true),
                    ux + 120f, uy + 80f, 33f, 0xFFF5E6CE.toInt(), bold = true,
                )
            }
        }

        if (hasReadiness) {
            ShareCardPrimitives.drawDarkSculptedPanel(
                c, PAD, readinessTop, WIDTH - PAD, readinessTop + readinessH,
                0xFF214A15.toInt(), 0xFF15300D.toInt(), ShareCardTheme.EMERALD_BRIGHT, radius = 18f, strokeWidth = 2.4f,
            )
            ShareCardPrimitives.drawClashTextCenter(
                c,
                ShareCardPrimitives.ellipsize(data.readinessLabel.orEmpty(), CONTENT_W - 40f, 34f, bold = true, typeface = ShareCardPrimitives.resolveDisplayTypeface(data.readinessLabel.orEmpty(), assets.displayTypeface)),
                WIDTH / 2f, readinessTop + 59f, 34f, Color.WHITE, 0xFFC8FFB0.toInt(), assets.displayTypeface, strokeWidth = 4.2f,
            )
        }

        if (hasCopy) {
            ShareCardPrimitives.drawHighlightedGoldSlot(c, PAD, copyTop, WIDTH - PAD, copyTop + copyH, radius = 20f)
            val hint = if (zh) "随图已附带一键复制链接，打开游戏即可部署" else "Includes direct in-game copy link"
            ShareCardPrimitives.drawInkTextCenter(
                c,
                ShareCardPrimitives.ellipsize(hint, CONTENT_W - 44f, 35f, bold = true),
                WIDTH / 2f, copyTop + 64f, 35f, ShareCardTheme.INK_PRIMARY, bold = true,
            )
        }

        ShareCardPrimitives.drawClashFooter(
            c, totalH, data.dateText, zh, assets.villagerBadge,
            assets.shareArt[ShareCardTheme.ART_QR_GITHUB], assets.displayTypeface,
        )
        return bmp
    }

    private data class PillLayout(val text: String, val x: Float, val y: Float, val tone: RibbonTone)

    private fun layoutWrappedPills(
        items: List<Pair<String, RibbonTone>>,
        startX: Float,
        startY: Float,
        maxRight: Float,
        textSize: Float,
        pillH: Float,
        hGap: Float,
        vGap: Float,
        displayTf: Typeface,
    ): List<PillLayout> {
        val out = ArrayList<PillLayout>(items.size)
        var cx = startX
        var cy = startY
        items.forEach { (txt, tone) ->
            val pw = ShareCardPrimitives.measureGemPillWidth(txt, textSize, displayTf)
            if (cx > startX && cx + pw > maxRight) {
                cx = startX
                cy += pillH + vGap
            }
            if (cx + pw <= maxRight + 4f) {
                out += PillLayout(txt, cx, cy, tone)
                cx += pw + hGap
            }
        }
        return out
    }

    private fun drawPlayerNameWithVerifiedBadge(
        c: Canvas,
        playerName: String,
        x: Float,
        baselineY: Float,
        maxWidth: Float,
        textSize: Float,
        fillBottom: Int,
        displayTf: Typeface,
        isVerified: Boolean,
        zh: Boolean,
        badgeH: Float,
        badgeGap: Float,
    ) {
        val badgeW = if (isVerified) {
            ShareCardPrimitives.measureVerifiedNameBadgeWidth(zh, displayTf, badgeH)
        } else 0f
        val nameMaxW = if (isVerified) {
            (maxWidth - badgeW - badgeGap).coerceAtLeast(160f)
        } else maxWidth
        val shownName = ShareCardPrimitives.ellipsize(
            playerName,
            nameMaxW,
            textSize,
            bold = true,
            typeface = ShareCardPrimitives.resolveDisplayTypeface(playerName, displayTf),
        )
        ShareCardPrimitives.drawClashText(
            c, shownName, x, baselineY, textSize, Color.WHITE, fillBottom, displayTf,
        )
        if (isVerified) {
            val nameW = ShareCardPrimitives.makePaint(
                textSize,
                Color.WHITE,
                bold = true,
                typeface = ShareCardPrimitives.resolveDisplayTypeface(shownName, displayTf),
            ).measureText(shownName)
            ShareCardPrimitives.drawVerifiedNameBadge(
                c,
                x + nameW + badgeGap,
                baselineY - badgeH + 4f,
                zh,
                displayTf,
                badgeH,
            )
        }
    }

    private fun ribbonToneForAccent(key: String): RibbonTone = when (key) {
        "emerald" -> RibbonTone.EMERALD
        "crimson" -> RibbonTone.CRIMSON
        "blue" -> RibbonTone.ROYAL_BLUE
        "elixir" -> RibbonTone.ELIXIR
        else -> RibbonTone.GOLD
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }
}
