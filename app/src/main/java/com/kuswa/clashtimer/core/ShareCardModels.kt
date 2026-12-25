package com.kuswa.clashtimer.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ShareCardType {
    VILLAGE_RESUME,
    WAR_REMINDER,
    CWL_SUMMARY,
    LEGEND_DAY,
    LIBRARY_ITEM,
}

sealed interface ShareCardPayload {
    val type: ShareCardType
    val dateText: String
}

data class ChiefPersona(
    val title: String,
    val tagline: String,
    val accentKey: String, // "gold", "emerald", "crimson", "blue", "elixir"
)

data class ShareCategoryBar(
    val label: String,
    val pct: Int,
)

data class ShareHeroEntry(
    val name: String,
    val level: Int,
    val maxLevel: Int,
    val iconAsset: String?,
    val equipSummary: String? = null,
)

data class VillageResumeCardData(
    val playerName: String,
    val playerTag: String,
    val hideTag: Boolean = false,
    val townHallLevel: Int,
    val townHallWeaponLevel: Int? = null,
    val builderHallLevel: Int? = null,
    val expLevel: Int = 1,
    val trophies: Int = 0,
    val warStars: Int = 0,
    val donations: Int = 0,
    val leagueName: String? = null,
    val leagueIconUrl: String? = null,
    val clanName: String? = null,
    val clanBadgeUrl: String? = null,
    val overallPct: Int = 0,
    val remainingBuilderSec: Long? = null,
    val remainingLabSec: Long? = null,
    val categories: List<ShareCategoryBar> = emptyList(),
    val heroes: List<ShareHeroEntry> = emptyList(),
    val persona: ChiefPersona,
    val cosmeticsText: String? = null,
    val isVerified: Boolean = false,
    override val dateText: String,
) : ShareCardPayload {
    override val type: ShareCardType get() = ShareCardType.VILLAGE_RESUME
}

data class WarUnattackedRow(
    val mapPosition: Int,
    val name: String,
    val townHallLevel: Int,
    val attacksLeft: Int,
)

data class WarTargetRow(
    val mapPosition: Int,
    val name: String,
    val townHallLevel: Int,
    val bestStars: Int,
    val bestDestruction: Double,
)

data class WarReminderCardData(
    val isCwl: Boolean,
    val cwlRound: Int? = null,
    val teamSize: Int = 0,
    val state: String,
    val timeLeftText: String? = null,
    val battleModifier: String? = null,
    val clanName: String,
    val clanBadgeUrl: String? = null,
    val clanStars: Int = 0,
    val clanDestruction: Double = 0.0,
    val clanAttacksUsed: Int = 0,
    val opponentName: String,
    val opponentBadgeUrl: String? = null,
    val opponentStars: Int = 0,
    val opponentDestruction: Double = 0.0,
    val opponentAttacksUsed: Int = 0,
    val unattackedMembers: List<WarUnattackedRow> = emptyList(),
    val totalUnattackedCount: Int = 0,
    val unTripledTargets: List<WarTargetRow> = emptyList(),
    val totalUnTripledCount: Int = 0,
    override val dateText: String,
) : ShareCardPayload {
    override val type: ShareCardType get() = ShareCardType.WAR_REMINDER
}

data class CwlStandingRow(
    val rank: Int,
    val name: String,
    val badgeUrl: String? = null,
    val stars: Int = 0,
    val destruction: Double = 0.0,
    val warsWon: Int = 0,
    val isOurClan: Boolean = false,
)

data class CwlBonusRow(
    val rank: Int,
    val name: String,
    val townHallLevel: Int = 1,
    val stars: Int = 0,
    val attacksUsed: Int = 0,
    val attacksPossible: Int = 0,
    val destruction: Double = 0.0,
)

data class CwlSummaryCardData(
    val season: String? = null,
    val warLeagueName: String? = null,
    val clanName: String? = null,
    val clanBadgeUrl: String? = null,
    val promoCount: Int = 1,
    val demoCount: Int = 2,
    val minBonuses: Int? = null,
    val standings: List<CwlStandingRow> = emptyList(),
    val bonusCandidates: List<CwlBonusRow> = emptyList(),
    override val dateText: String,
) : ShareCardPayload {
    override val type: ShareCardType get() = ShareCardType.CWL_SUMMARY
}

data class LegendDayCardData(
    val playerName: String,
    val playerTag: String,
    val hideTag: Boolean = false,
    val townHallLevel: Int = 1,
    val leagueIconUrl: String? = null,
    val day: String,
    val trophies: Int = 0,
    val attackTrophies: Int = 0,
    val defenseTrophies: Int = 0,
    val netTrophies: Int = 0,
    val attackCount: Int = 0,
    val defenseCount: Int = 0,
    val seasonAvgOffense: Double? = null,
    val seasonAvgDefense: Double? = null,
    val seasonAttackTriples: Int? = null,
    val isVerified: Boolean = false,
    override val dateText: String,
) : ShareCardPayload {
    override val type: ShareCardType get() = ShareCardType.LEGEND_DAY
}

data class LibraryShareUnit(
    val name: String,
    val iconAsset: String?,
    val count: Int,
    val kind: String, // "hero", "troop", "spell", "siege", "cc"
)

data class LibraryShareCardData(
    val isBase: Boolean,
    val title: String,
    val hallLevel: Int? = null,
    val village: String = "home",
    val subtitle: String = "",
    val pills: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val previewUrl: String? = null,
    val previewFallbackUrl: String? = null,
    val units: List<LibraryShareUnit> = emptyList(),
    val readinessLabel: String? = null,
    val copyUrl: String? = null,
    val authorName: String? = null,
    override val dateText: String,
) : ShareCardPayload {
    override val type: ShareCardType get() = ShareCardType.LIBRARY_ITEM
}

fun maskTag(tag: String, hideTag: Boolean): String =
    if (hideTag) "#••••••" else tag

object ChiefPersonaEvaluator {
    fun evaluate(
        player: OnlinePlayer,
        progress: VillageProgressReport?,
        zh: Boolean,
    ): ChiefPersona {
        val overallPct = progress?.overall?.pct ?: player.maxing.overall.pct
        val defPct = progress?.categories?.get(ProgressCategory.DEFENSES)?.pct ?: overallPct
        val heroPct = progress?.categories?.get(ProgressCategory.HEROES)?.pct ?: player.maxing.heroes.pct

        return when {
            overallPct >= 92 -> ChiefPersona(
                title = if (zh) "满本强迫症" else "Maxing Perfectionist",
                tagline = if (zh) "全村接近毕业，细节拉满" else "Nearly maxed every tile & upgrade",
                accentKey = "emerald",
            )
            player.legendTrophies != null || player.trophies >= 5000 -> ChiefPersona(
                title = if (zh) "传奇老将" else "Legend Veteran",
                tagline = if (zh) "高杯冲榜常客，攻防老练" else "Battle-tested in Legend League",
                accentKey = "elixir",
            )
            player.donations >= 2000 -> ChiefPersona(
                title = if (zh) "捐兵慈善家" else "Donation Saint",
                tagline = if (zh) "部落永动机，要兵秒捐" else "Backbone of clan castle requests",
                accentKey = "blue",
            )
            player.warStars >= 1200 -> ChiefPersona(
                title = if (zh) "部落战大腿" else "War Carry",
                tagline = if (zh) "高星收割机，关键局从不掉链子" else "Reliable star collector in war",
                accentKey = "crimson",
            )
            player.townHallLevel >= 13 && overallPct < 58 && defPct < 55 && heroPct < 70 -> ChiefPersona(
                title = if (zh) "极速冲本党" else "Strategic Rusher",
                tagline = if (zh) "直奔高本核心战力，效率优先" else "Fast-tracking Town Hall milestones",
                accentKey = "gold",
            )
            else -> ChiefPersona(
                title = if (zh) "全能首领" else "Balanced Chief",
                tagline = if (zh) "发育打鱼两不误，稳步推进" else "Steady progression across every front",
                accentKey = "gold",
            )
        }
    }
}

object ShareCardBuilder {
    private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun todayDateText(): String = LocalDate.now().format(DATE_FMT)

    fun buildVillageResume(
        player: OnlinePlayer,
        progress: VillageProgressReport?,
        cosmeticsText: String?,
        heroes: List<ShareHeroEntry>,
        zh: Boolean,
        hideTag: Boolean = false,
        isVerified: Boolean = false,
        localizedLeagueName: String? = null,
        dateText: String = todayDateText(),
    ): VillageResumeCardData {
        val categories = if (progress != null) {
            listOf(
                ProgressCategory.DEFENSES to (if (zh) "防御" else "Defenses"),
                ProgressCategory.TRAPS to (if (zh) "陷阱" else "Traps"),
                ProgressCategory.BUILDINGS to (if (zh) "建筑" else "Buildings"),
                ProgressCategory.WALLS to (if (zh) "城墙" else "Walls"),
                ProgressCategory.HEROES to (if (zh) "英雄" else "Heroes"),
                ProgressCategory.EQUIPMENT to (if (zh) "装备" else "Gear"),
                ProgressCategory.LAB to (if (zh) "科技" else "Lab"),
                ProgressCategory.PETS to (if (zh) "战宠" else "Pets"),
                ProgressCategory.BUILDER_BASE to (if (zh) "夜世界" else "Builder"),
            ).mapNotNull { (cat, label) ->
                val st = progress.categories[cat] ?: return@mapNotNull null
                if (st.totalCount <= 0) null else ShareCategoryBar(label, st.pct)
            }
        } else {
            val m = player.maxing
            listOf(
                (if (zh) "英雄" else "Heroes") to m.heroes,
                (if (zh) "装备" else "Gear") to m.equipment,
                (if (zh) "兵种" else "Troops") to m.homeTroops,
                (if (zh) "法术" else "Spells") to m.spells,
                (if (zh) "战宠" else "Pets") to m.pets,
                (if (zh) "夜世界" else "Builder") to m.builderBase,
            ).mapNotNull { (label, st) ->
                if (st.totalCount <= 0) null else ShareCategoryBar(label, st.pct)
            }
        }

        val overallPct = progress?.overall?.pct ?: player.maxing.overall.pct
        val persona = ChiefPersonaEvaluator.evaluate(player, progress, zh)

        return VillageResumeCardData(
            playerName = player.name,
            playerTag = player.tag,
            hideTag = hideTag,
            townHallLevel = player.townHallLevel,
            townHallWeaponLevel = player.townHallWeaponLevel,
            builderHallLevel = player.builderHallLevel,
            expLevel = player.expLevel,
            trophies = player.trophies,
            warStars = player.warStars,
            donations = player.donations,
            leagueName = localizedLeagueName?.takeIf { it.isNotBlank() } ?: player.leagueName,
            leagueIconUrl = player.leagueIconUrl,
            clanName = player.clan?.name,
            clanBadgeUrl = player.clan?.badgeUrl,
            overallPct = overallPct,
            remainingBuilderSec = progress?.remainingBuilderSecEffective,
            remainingLabSec = progress?.remainingLabSec,
            categories = categories,
            heroes = heroes.take(5),
            persona = persona,
            cosmeticsText = cosmeticsText,
            isVerified = isVerified,
            dateText = dateText,
        )
    }

    fun buildWarReminder(
        war: OnlineWarSnapshot,
        fallbackClanName: String?,
        fallbackClanBadge: String?,
        timeLeftText: String?,
        zh: Boolean,
        dateText: String = todayDateText(),
    ): WarReminderCardData {
        val unattacked = war.unattackedMembers.map { m ->
            WarUnattackedRow(
                mapPosition = m.mapPosition,
                name = m.name,
                townHallLevel = m.townHallLevel,
                attacksLeft = (m.attacksTotal - m.attacksUsed).coerceAtLeast(1),
            )
        }
        val targets = war.opponentMembers
            .filter { it.bestStars < 3 }
            .sortedBy { it.mapPosition }
            .map { b ->
                WarTargetRow(
                    mapPosition = b.mapPosition,
                    name = b.name,
                    townHallLevel = b.townHallLevel,
                    bestStars = b.bestStars,
                    bestDestruction = b.bestDestruction,
                )
            }
        return WarReminderCardData(
            isCwl = war.isCwl,
            cwlRound = war.cwlRound,
            teamSize = war.teamSize,
            state = war.state,
            timeLeftText = timeLeftText,
            battleModifier = war.battleModifier,
            clanName = war.clanName?.ifBlank { null }
                ?: fallbackClanName?.ifBlank { null }
                ?: (if (zh) "我方部落" else "Our Clan"),
            clanBadgeUrl = war.clanBadgeUrl ?: fallbackClanBadge,
            clanStars = war.clanStars,
            clanDestruction = war.clanDestruction,
            clanAttacksUsed = war.clanAttacksUsed,
            opponentName = war.opponentName?.ifBlank { null }
                ?: (if (zh) "敌方部落" else "Opponent"),
            opponentBadgeUrl = war.opponentBadgeUrl,
            opponentStars = war.opponentStars,
            opponentDestruction = war.opponentDestruction,
            opponentAttacksUsed = war.opponentAttacksUsed,
            unattackedMembers = unattacked.take(14),
            totalUnattackedCount = unattacked.size,
            unTripledTargets = targets.take(12),
            totalUnTripledCount = targets.size,
            dateText = dateText,
        )
    }

    fun buildCwlSummary(
        season: String?,
        warLeagueName: String?,
        clanName: String?,
        clanBadgeUrl: String?,
        standings: List<OnlineCwlStanding>,
        bonusCandidates: List<OnlineCwlMemberStat>,
        promoCount: Int,
        demoCount: Int,
        minBonuses: Int?,
        dateText: String = todayDateText(),
    ): CwlSummaryCardData {
        return CwlSummaryCardData(
            season = season,
            warLeagueName = warLeagueName,
            clanName = clanName,
            clanBadgeUrl = clanBadgeUrl,
            promoCount = promoCount.coerceAtLeast(0),
            demoCount = demoCount.coerceAtLeast(0),
            minBonuses = minBonuses?.takeIf { it > 0 },
            standings = standings.mapIndexed { idx, s ->
                CwlStandingRow(
                    rank = idx + 1,
                    name = s.name,
                    badgeUrl = s.badgeUrl,
                    stars = s.stars,
                    destruction = s.destruction,
                    warsWon = s.warsWon,
                    isOurClan = s.isOurClan,
                )
            },
            bonusCandidates = bonusCandidates.take(10).mapIndexed { idx, m ->
                CwlBonusRow(
                    rank = idx + 1,
                    name = m.name,
                    townHallLevel = m.townHallLevel,
                    stars = m.stars,
                    attacksUsed = m.attacksUsed,
                    attacksPossible = m.attacksPossible,
                    destruction = m.destruction,
                )
            },
            dateText = dateText,
        )
    }

    fun buildLegendDay(
        playerName: String,
        playerTag: String,
        townHallLevel: Int,
        leagueIconUrl: String?,
        today: InsightsLegendDay,
        season: InsightsLegendSeason?,
        hideTag: Boolean = false,
        isVerified: Boolean = false,
        dateText: String = todayDateText(),
    ): LegendDayCardData {
        return LegendDayCardData(
            playerName = playerName.ifBlank { playerTag },
            playerTag = playerTag,
            hideTag = hideTag,
            townHallLevel = townHallLevel.coerceAtLeast(1),
            leagueIconUrl = leagueIconUrl,
            day = today.day,
            trophies = today.trophies,
            attackTrophies = today.attackTrophies,
            defenseTrophies = today.defenseTrophies,
            netTrophies = today.netTrophies,
            attackCount = today.attackCount,
            defenseCount = today.defenseCount,
            seasonAvgOffense = season?.avgOffense,
            seasonAvgDefense = season?.avgDefense,
            seasonAttackTriples = season?.attackTriples,
            isVerified = isVerified,
            dateText = dateText,
        )
    }

    fun buildBaseShareCard(
        base: BaseLayoutItem,
        zh: Boolean,
        categoryLabel: String,
        dateText: String = todayDateText(),
    ): LibraryShareCardData {
        val hallLabel = if (base.village == "builder") {
            if (zh) "${base.thLevel}夜" else "BH${base.thLevel}"
        } else {
            if (zh) "${base.thLevel}本" else "TH${base.thLevel}"
        }
        val pills = buildList {
            add(hallLabel)
            if (categoryLabel.isNotBlank()) add(categoryLabel)
            if (base.qualityTier.equals("pro", ignoreCase = true)) {
                add(if (zh) "职业/竞赛" else "PRO")
            }
        }
        val copyTarget = base.copyUrl?.takeIf { it.isNotBlank() } ?: base.cnShortCode?.takeIf { it.isNotBlank() }
        return LibraryShareCardData(
            isBase = true,
            title = base.localizedTitle(zh),
            hallLevel = base.thLevel,
            village = base.village,
            subtitle = base.sourceLabel.ifBlank { base.sourceName },
            pills = pills,
            tags = base.tags.take(5),
            previewUrl = base.imageUrl,
            previewFallbackUrl = base.fallbackImageUrl,
            copyUrl = copyTarget,
            authorName = base.authorName.takeIf { it.isNotBlank() },
            dateText = dateText,
        )
    }

    fun buildArmyShareCard(
        army: ArmyCompItem,
        zh: Boolean,
        styleLabel: String,
        units: List<LibraryShareUnit>,
        readiness: ArmyReadiness?,
        dateText: String = todayDateText(),
    ): LibraryShareCardData {
        val hallLabel = if (zh) "${army.thLevel}本" else "TH${army.thLevel}"
        val pills = buildList {
            add(hallLabel)
            if (styleLabel.isNotBlank()) add(styleLabel)
            if (army.housingSpace > 0) add("${army.housingSpace} " + if (zh) "人口" else "Space")
            if (army.qualityTier.equals("pro", ignoreCase = true)) add(if (zh) "职业" else "PRO")
        }
        val readinessLabel = readiness?.takeIf { it.level != ReadinessLevel.UNKNOWN && it.totalCount > 0 }?.let { r ->
            if (zh) "当前练度就绪 ${r.readinessPct}% (${r.readyCount}/${r.totalCount})"
            else "My Readiness ${r.readinessPct}% (${r.readyCount}/${r.totalCount})"
        }
        return LibraryShareCardData(
            isBase = false,
            title = army.localizedTitle(zh),
            hallLevel = army.thLevel,
            village = "home",
            subtitle = army.localizedSummary(zh).ifBlank { army.sourceLabel.ifBlank { army.sourceName } },
            pills = pills,
            tags = army.tags.take(5),
            units = units,
            readinessLabel = readinessLabel,
            copyUrl = army.copyUrl.takeIf { it.isNotBlank() },
            authorName = army.authorName.takeIf { it.isNotBlank() },
            dateText = dateText,
        )
    }
}
