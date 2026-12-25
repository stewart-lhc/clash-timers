package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/**
 * Configuration for optional Supercell Clash of Clans API enrichment via Cloudflare Worker.
 */
@Serializable
data class OnlineSettings(
    val enabled: Boolean = true,
    val baseUrl: String = DEFAULT_BASE_URL,
    val clientToken: String = "",
    val refreshIntervalMin: Int = 30,
) {
    val cleanBaseUrl: String
        get() = baseUrl.trim().trimEnd('/').ifEmpty { DEFAULT_BASE_URL }

    companion object {
        const val DEFAULT_BASE_URL = "https://ccbuddy-api.stewart-jas23.workers.dev"
        val REFRESH_INTERVAL_OPTIONS: List<Int> = listOf(15, 30, 60)
    }
}

@Serializable
data class OnlineEquipment(
    val name: String,
    val level: Int,
    val maxLevel: Int,
    val isEpic: Boolean = false,
)

@Serializable
data class OnlineHero(
    val name: String,
    val level: Int,
    val maxLevel: Int,
    val village: String = "home",
    val equipment: List<OnlineEquipment> = emptyList(),
)

@Serializable
data class OnlineUnit(
    val name: String,
    val level: Int,
    val maxLevel: Int,
    val category: String = "troop",
)

@Serializable
data class MaxingCategoryStat(
    val currentLevels: Int = 0,
    val maxLevels: Int = 0,
    val maxedCount: Int = 0,
    val totalCount: Int = 0,
    val pct: Int = 0,
)

@Serializable
data class MaxingSummary(
    val overall: MaxingCategoryStat = MaxingCategoryStat(),
    val heroes: MaxingCategoryStat = MaxingCategoryStat(),
    val equipment: MaxingCategoryStat = MaxingCategoryStat(),
    val homeTroops: MaxingCategoryStat = MaxingCategoryStat(),
    val spells: MaxingCategoryStat = MaxingCategoryStat(),
    val siegeMachines: MaxingCategoryStat = MaxingCategoryStat(),
    val pets: MaxingCategoryStat = MaxingCategoryStat(),
    val builderBase: MaxingCategoryStat = MaxingCategoryStat(),
)

@Serializable
data class OnlineAchievement(
    val name: String,
    val stars: Int = 0,
    val value: Long = 0L,
    val target: Long = 0L,
    val village: String = "home",
)

@Serializable
data class OnlineCapitalDistrict(
    val name: String,
    val level: Int = 1,
)

@Serializable
data class OnlineClanMember(
    val tag: String,
    val name: String,
    val role: String = "member",
    val townHallLevel: Int = 1,
    val trophies: Int = 0,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
)

@Serializable
data class OnlineClan(
    val tag: String,
    val name: String,
    val level: Int = 1,
    val badgeUrl: String? = null,
    val role: String? = null,
    val membersCount: Int? = null,
    val warWinStreak: Int? = null,
    val warWins: Int? = null,
    val warLeague: String? = null,
    val isWarLogPublic: Boolean? = null,
    val capitalHallLevel: Int? = null,
    val capitalLeague: String? = null,
    val capitalDistricts: List<OnlineCapitalDistrict> = emptyList(),
    val memberRoster: List<OnlineClanMember> = emptyList(),
) {
    fun roleLabel(strings: CoreStrings): String = strings.roleLabel(role)

    fun roleLabel(zh: Boolean): String = roleLabel(if (zh) ChineseCoreStrings else EnglishCoreStrings)
}

@Serializable
data class OnlinePlayer(
    val tag: String,
    val name: String,
    val townHallLevel: Int = 1,
    val townHallWeaponLevel: Int? = null,
    val builderHallLevel: Int? = null,
    val expLevel: Int = 1,
    val trophies: Int = 0,
    val bestTrophies: Int = 0,
    val builderBaseTrophies: Int = 0,
    val bestBuilderBaseTrophies: Int = 0,
    val warStars: Int = 0,
    val attackWins: Int = 0,
    val defenseWins: Int = 0,
    val warPreference: String? = null,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
    val clanCapitalContributions: Int = 0,
    val leagueTierId: Int? = null,
    val leagueName: String? = null,
    val leagueIconUrl: String? = null,
    val builderBaseLeague: String? = null,
    val legendRank: Int? = null,
    val legendTrophies: Int? = null,
    val legendPrevRank: Int? = null,
    val legendPrevTrophies: Int? = null,
    val legendBestRank: Int? = null,
    val legendBestTrophies: Int? = null,
    val activeSuperTroops: List<String> = emptyList(),
    val achievements: List<OnlineAchievement> = emptyList(),
    val gamesChampionPoints: Long = 0L,
    val clan: OnlineClan? = null,
    val heroes: List<OnlineHero> = emptyList(),
    val heroEquipment: List<OnlineEquipment> = emptyList(),
    val units: List<OnlineUnit> = emptyList(),
    val maxing: MaxingSummary = MaxingSummary(),
) {
    val isLegendRanked: Boolean
        get() = (leagueTierId != null && leagueTierId >= 105000034) ||
            (leagueName?.contains("Legend", ignoreCase = true) == true) ||
            legendTrophies != null ||
            trophies >= 5000
}

@Serializable
data class OnlineWarAttack(
    val defenderTag: String,
    val defenderName: String? = null,
    val defenderTownHall: Int? = null,
    val stars: Int = 0,
    val destructionPercentage: Double = 0.0,
)

@Serializable
data class OnlineWarMember(
    val tag: String,
    val name: String,
    val townHallLevel: Int = 1,
    val mapPosition: Int = 0,
    val attacksUsed: Int = 0,
    val attacksTotal: Int = 2,
)

@Serializable
data class OnlineWarEnemyBase(
    val tag: String,
    val name: String,
    val townHallLevel: Int = 1,
    val mapPosition: Int = 0,
    val bestStars: Int = 0,
    val bestDestruction: Double = 0.0,
    val defensesCount: Int = 0,
)

@Serializable
data class OnlineCwlStanding(
    val tag: String,
    val name: String,
    val badgeUrl: String? = null,
    val stars: Int = 0,
    val destruction: Double = 0.0,
    val warsWon: Int = 0,
    val warsPlayed: Int = 0,
    val isOurClan: Boolean = false,
)

@Serializable
data class OnlineCwlMemberStat(
    val tag: String,
    val name: String,
    val townHallLevel: Int = 1,
    val stars: Int = 0,
    val destruction: Double = 0.0,
    val attacksUsed: Int = 0,
    val attacksPossible: Int = 0,
)

@Serializable
data class OnlineCwlPlayerRound(
    val round: Int = 0,
    val state: String = "unknown",
    val opponentName: String = "-",
    val opponentTag: String? = null,
    val mapPosition: Int = 0,
    val attacked: Boolean = false,
    val stars: Int = 0,
    val destruction: Double = 0.0,
    val defenderTag: String? = null,
    val defenderName: String? = null,
    val defenderTownHall: Int? = null,
    val defenderMapPosition: Int? = null,
    val defenseStars: Int? = null,
    val defenseDestruction: Double? = null,
    val defenseAttackerTownHall: Int? = null,
)

@Serializable
data class OnlineCwlPlayerStats(
    val tag: String,
    val name: String = "",
    val townHallLevel: Int = 1,
    val rankInClan: Int = 0,
    val rosterSize: Int = 0,
    val stars: Int = 0,
    val destruction: Double = 0.0,
    val avgStars: Double = 0.0,
    val avgDestruction: Double = 0.0,
    val attacksUsed: Int = 0,
    val attacksPossible: Int = 0,
    val triples: Int = 0,
    val twoStars: Int = 0,
    val oneStars: Int = 0,
    val zeroStars: Int = 0,
    val defensesTaken: Int = 0,
    val defenseStarsConceded: Int = 0,
    val avgDefenseDestruction: Double = 0.0,
    val rounds: List<OnlineCwlPlayerRound> = emptyList(),
)

@Serializable
data class OnlineWarSnapshot(
    val warType: String = "none",
    val state: String = "notInWar",
    val cwlRound: Int? = null,
    val battleModifier: String? = null,
    val teamSize: Int = 0,
    val attacksPerMember: Int = 2,
    val preparationStartTime: Long? = null,
    val startTime: Long? = null,
    val endTime: Long? = null,
    val clanName: String? = null,
    val clanTag: String? = null,
    val clanBadgeUrl: String? = null,
    val clanStars: Int = 0,
    val clanDestruction: Double = 0.0,
    val clanAttacksUsed: Int = 0,
    val opponentName: String? = null,
    val opponentTag: String? = null,
    val opponentBadgeUrl: String? = null,
    val opponentStars: Int = 0,
    val opponentDestruction: Double = 0.0,
    val opponentAttacksUsed: Int = 0,
    val playerInWar: Boolean = false,
    val playerAttacksUsed: Int = 0,
    val playerAttacksTotal: Int = 0,
    val playerBestStars: Int = 0,
    val playerAttacks: List<OnlineWarAttack> = emptyList(),
    val unattackedMembers: List<OnlineWarMember> = emptyList(),
    val opponentMembers: List<OnlineWarEnemyBase> = emptyList(),
    val cwlSeason: String? = null,
    val cwlStandings: List<OnlineCwlStanding> = emptyList(),
    val cwlBonusCandidates: List<OnlineCwlMemberStat> = emptyList(),
    val cwlPlayerStats: OnlineCwlPlayerStats? = null,
) {
    val isCwl: Boolean get() = warType == "cwl"
    val isActive: Boolean get() = state == "inWar" || state == "preparation"
    val isBattleDay: Boolean get() = state == "inWar"
    val remainingAttacks: Int
        get() = if (playerInWar) (playerAttacksTotal - playerAttacksUsed).coerceAtLeast(0) else 0
}

@Serializable
data class OnlineRaidDistrict(
    val enemyClanName: String = "",
    val districtName: String = "",
    val hallLevel: Int = 1,
    val destructionPercent: Int = 0,
    val attackCount: Int = 0,
)

@Serializable
data class OnlineRaidHistoryItem(
    val startTime: Long? = null,
    val endTime: Long? = null,
    val totalLoot: Long = 0,
    val raidsCompleted: Int = 0,
    val offensiveReward: Int = 0,
    val defensiveReward: Int = 0,
    val playerAttacksUsed: Int = 0,
    val playerLooted: Long = 0,
)

@Serializable
data class OnlineRaidSnapshot(
    val state: String = "none",
    val startTime: Long? = null,
    val endTime: Long? = null,
    val capitalTotalLoot: Long = 0,
    val raidsCompleted: Int = 0,
    val totalAttacks: Int = 0,
    val enemyDistrictsDestroyed: Int = 0,
    val offensiveReward: Int = 0,
    val defensiveReward: Int = 0,
    val playerAttacksUsed: Int = 0,
    val playerAttacksTotal: Int = 0,
    val playerAttackLimit: Int? = null,
    val playerBonusAttackLimit: Int? = null,
    val playerLooted: Long = 0,
    val participantsCount: Int = 0,
    val currentDistricts: List<OnlineRaidDistrict> = emptyList(),
    val recentSeasons: List<OnlineRaidHistoryItem> = emptyList(),
) {
    val isOngoing: Boolean get() = state == "ongoing"
    val remainingAttacks: Int
        get() = if (isOngoing) (playerAttacksTotal - playerAttacksUsed).coerceAtLeast(0) else 0
    val estimatedMedals: Int
        get() {
            if (offensiveReward <= 0 && defensiveReward <= 0) return 0
            val attacks = when {
                state == "ended" -> playerAttacksUsed
                isOngoing -> maxOf(playerAttacksTotal, playerAttacksUsed)
                else -> 0
            }
            if (attacks <= 0) return 0
            return offensiveReward * attacks + defensiveReward
        }
}

@Serializable
data class OnlineAccountSnapshot(
    val fetchedAt: Long = 0L,
    val player: OnlinePlayer,
    val war: OnlineWarSnapshot = OnlineWarSnapshot(),
    val raid: OnlineRaidSnapshot = OnlineRaidSnapshot(),
) {
    val warRemainingAttacks: Int get() = war.remainingAttacks
    val raidRemainingAttacks: Int get() = raid.remainingAttacks

    fun isWarActionNeeded(now: Long): Boolean {
        if (!war.playerInWar || war.remainingAttacks <= 0) return false
        return when (war.state) {
            "inWar" -> (war.endTime ?: Long.MAX_VALUE) > now
            "preparation" -> (war.startTime ?: Long.MAX_VALUE) > now
            else -> false
        }
    }

    fun isRaidActionNeeded(now: Long): Boolean =
        raid.isOngoing && raid.remainingAttacks > 0 && (raid.endTime ?: Long.MAX_VALUE) > now
}

@Serializable
data class HealthStatus(
    val ok: Boolean = false,
    val service: String = "",
    val version: String = "",
    val configured: Boolean = false,
    val upstreamHost: String = "",
    val whitelistIpHint: String = "45.79.218.79",
    val serverTimeEpochSec: Long = 0L,
)

@Serializable
data class WarLogEntry(
    val result: String = "unknown",
    val endTime: Long? = null,
    val teamSize: Int = 0,
    val attacksPerMember: Int = 2,
    val battleModifier: String? = null,
    val clanStars: Int = 0,
    val clanDestruction: Double = 0.0,
    val opponentName: String = "-",
    val opponentTag: String? = null,
    val opponentBadgeUrl: String? = null,
    val opponentStars: Int = 0,
    val opponentDestruction: Double = 0.0,
)

@Serializable
data class WarLogResponse(
    val fetchedAt: Long = 0L,
    val clanTag: String = "",
    val isPrivate: Boolean = false,
    val wins: Int = 0,
    val losses: Int = 0,
    val ties: Int = 0,
    val winRatePct: Double = 0.0,
    val avgDestruction: Double = 0.0,
    val items: List<WarLogEntry> = emptyList(),
)

@Serializable
data class ClanWarResponse(
    val fetchedAt: Long = 0L,
    val war: OnlineWarSnapshot = OnlineWarSnapshot(),
)

@Serializable
data class GoldPassWindow(
    val startTime: Long? = null,
    val endTime: Long? = null,
)

@Serializable
data class OfficialNewsItem(
    val id: String,
    val title: String,
    val url: String,
    val titleZh: String? = null,
    val urlZh: String? = null,
    val category: String = "News",
    val thumbnailUrl: String? = null,
    val publishedAt: Long = 0L,
) {
    fun localizedTitle(zh: Boolean): String =
        if (zh && !titleZh.isNullOrBlank()) titleZh else title

    fun localizedUrl(zh: Boolean): String =
        if (zh && !urlZh.isNullOrBlank()) urlZh else url
}

@Serializable
data class SeasonalEventItem(
    val id: String,
    val titleEn: String,
    val titleZh: String = "",
    val summaryEn: String = "",
    val summaryZh: String = "",
    val kind: String = "event",
    val startAt: Long = 0L,
    val endAt: Long = 0L,
    val sourceUrlEn: String = "",
    val sourceUrlZh: String? = null,
    val seasonTitleEn: String = "",
    val seasonTitleZh: String = "",
) {
    fun localizedTitle(zh: Boolean): String =
        if (zh && titleZh.isNotBlank()) titleZh else titleEn

    fun localizedSummary(zh: Boolean): String =
        if (zh && summaryZh.isNotBlank()) summaryZh else summaryEn

    fun localizedUrl(zh: Boolean): String =
        if (zh && !sourceUrlZh.isNullOrBlank()) sourceUrlZh else sourceUrlEn

    fun localizedSeasonTitle(zh: Boolean): String =
        if (zh && seasonTitleZh.isNotBlank()) seasonTitleZh else seasonTitleEn
}

@Serializable
data class EventsMetaResponse(
    val fetchedAt: Long = 0L,
    val maintenance: Boolean = false,
    val goldPass: GoldPassWindow = GoldPassWindow(),
    val news: List<OfficialNewsItem> = emptyList(),
    val seasonalEvents: List<SeasonalEventItem> = emptyList(),
) {
    fun encode(): String = AppState.JSON.encodeToString(serializer(), this)

    companion object {
        fun decode(raw: String?): EventsMetaResponse? =
            raw?.let { runCatching { AppState.JSON.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

@Serializable
data class InsightsWarEntry(
    val warType: String = "regular",
    val teamSize: Int = 0,
    val endTime: Long? = null,
    val clanName: String = "",
    val opponentName: String = "",
    val clanStars: Int = 0,
    val opponentStars: Int = 0,
    val playerStars: Int = 0,
    val playerAttacks: Int = 0,
)

@Serializable
data class InsightsWarStats(
    val warsCount: Int = 0,
    val attacksTotal: Int = 0,
    val triples: Int = 0,
    val threeStarRatePct: Double = 0.0,
    val avgStars: Double = 0.0,
    val avgDestruction: Double = 0.0,
    val recentWars: List<InsightsWarEntry> = emptyList(),
)

@Serializable
data class InsightsCwlEntry(
    val season: String = "",
    val clanName: String = "",
    val leagueName: String = "",
    val placement: Int? = null,
    val stars: Int = 0,
    val attacksCount: Int = 0,
    val avgDestruction: Double = 0.0,
)

@Serializable
data class InsightsLegendSeason(
    val seasonStart: Long? = null,
    val seasonEnd: Long? = null,
    val attacks: Int = 0,
    val defenses: Int = 0,
    val attackTriples: Int = 0,
    val defenseTriples: Int = 0,
    val avgOffense: Double? = null,
    val avgDefense: Double? = null,
)

@Serializable
data class InsightsLegendDay(
    val day: String = "",
    val attackTrophies: Int = 0,
    val defenseTrophies: Int = 0,
    val netTrophies: Int = 0,
    val trophies: Int = 0,
    val attackCount: Int = 0,
    val defenseCount: Int = 0,
)

@Serializable
data class InsightsRankedEntry(
    val season: String = "",
    val leagueId: Int? = null,
    val leagueName: String = "",
    val rank: Int? = null,
    val trophies: Int? = null,
    val attacks: Int = 0,
    val maxBattles: Int = 0,
    val attackWins: Int = 0,
    val attackLosses: Int = 0,
    val attackStars: Int = 0,
    val defenseWins: Int = 0,
    val defenseLosses: Int = 0,
    val defenseStars: Int = 0,
    val triples: Int = 0,
)

@Serializable
data class InsightsActivity30d(
    val gold: Long = 0L,
    val elixir: Long = 0L,
    val darkElixir: Long = 0L,
    val donated: Long = 0L,
    val received: Long = 0L,
    val farmingAttacks: Int = 0,
    val rankedAttacks: Int = 0,
    val legendAttacks: Int = 0,
    val upgradeLevels: Int = 0,
    val seasonTotalLoot: Long = 0L,
)

@Serializable
data class InsightsClanHistoryItem(
    val time: Long? = null,
    val type: String = "join",
    val clanName: String = "",
    val clanTag: String = "",
)

@Serializable
data class PlayerInsightsResponse(
    val fetchedAt: Long = 0L,
    val playerTag: String = "",
    val attribution: String = "ClashKing API (api.clashk.ing)",
    val warStats: InsightsWarStats = InsightsWarStats(),
    val cwlHistory: List<InsightsCwlEntry> = emptyList(),
    val legendSeason: InsightsLegendSeason? = null,
    val todayLegend: InsightsLegendDay? = null,
    val rankedHistory: List<InsightsRankedEntry> = emptyList(),
    val activity30d: InsightsActivity30d? = null,
    val clanHistory: List<InsightsClanHistoryItem> = emptyList(),
)

@Serializable
data class ClanGamesMember(
    val tag: String,
    val name: String = "",
    val townHall: Int = 1,
    val deltaPoints: Int = 0,
    val totalPoints: Long = 0L,
    val baselineDay: String = "",
    val latestDay: String = "",
)

@Serializable
data class ClanGamesResponse(
    val clanTag: String = "",
    val month: String = "",
    val totalClanPoints: Int = 0,
    val members: List<ClanGamesMember> = emptyList(),
)

@Serializable
data class PlayerSnapshotEntry(
    val dayUtc: String,
    val townHall: Int = 1,
    val trophies: Int = 0,
    val warStars: Int = 0,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
    val gamesChampion: Long = 0L,
    val goldGrab: Long = 0L,
    val elixirEscapade: Long = 0L,
    val heroicHeist: Long = 0L,
    val maxingPct: Int = 0,
    val updatedAt: Long = 0L,
)

@Serializable
data class PlayerSnapshotsResponse(
    val playerTag: String = "",
    val items: List<PlayerSnapshotEntry> = emptyList(),
)

@Serializable
data class StaticLookupItem(
    val id: Int,
    val name: String,
    val category: String = "",
    val village: String = "home",
)

@Serializable
data class StaticLookupResponse(
    val items: Map<String, StaticLookupItem> = emptyMap(),
)

object OnlineFormat {
    fun formatShortTimeLeft(seconds: Long, zh: Boolean): String {
        val clamped = seconds.coerceAtLeast(1L)
        val totalMin = (clamped + 59L) / 60L
        val d = totalMin / (24 * 60)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        return if (zh) {
            when {
                d > 0 -> "${d}天${h}时"
                h > 0 && m > 0 -> "${h}h${m}m"
                h > 0 -> "${h}小时"
                else -> "${m}分"
            }
        } else {
            when {
                d > 0 -> "${d}d${h}h"
                h > 0 && m > 0 -> "${h}h${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }
    }
}

fun normalizePlayerTagKey(tag: String?): String? {
    val clean = tag?.trim()?.removePrefix("#")?.uppercase()?.replace('O', '0').orEmpty()
    return if (clean.isEmpty()) null else "#$clean"
}

fun Set<String>.containsVerifiedTag(tag: String?): Boolean {
    val norm = normalizePlayerTagKey(tag) ?: return false
    return any { normalizePlayerTagKey(it) == norm }
}
