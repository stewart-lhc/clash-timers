package com.kuswa.clashtimer.core

data class AchievementGemCandidate(
    val name: String,
    val stars: Int,
    val currentValue: Long,
    val nextTarget: Long,
    val nextTierGems: Int,
    val totalGemsRemaining: Int,
    val progressPct: Int,
)

data class AchievementGemSummary(
    val totalClaimableGemsRemaining: Int,
    val topCandidates: List<AchievementGemCandidate>,
)

/**
 * Matches player achievement values from the official API against static gem reward tiers
 * to highlight the closest unearned gem rewards.
 */
object AchievementGemHelper {
    fun evaluate(achievements: List<OnlineAchievement>, catalog: GameCatalog): AchievementGemSummary {
        if (achievements.isEmpty()) return AchievementGemSummary(0, emptyList())
        var totalRemaining = 0
        val candidates = mutableListOf<AchievementGemCandidate>()

        for (ach in achievements) {
            val tiers = catalog.achievementTiers(ach.name) ?: continue
            val sortedTiers = tiers.sortedBy { it.tier }
            var achGemsLeft = 0
            var nextTier: AchievementTierInfo? = null
            for (t in sortedTiers) {
                if (ach.stars < t.tier) {
                    achGemsLeft += t.gems
                    if (nextTier == null) nextTier = t
                }
            }
            totalRemaining += achGemsLeft
            val effectiveTarget = if (nextTier != null) {
                if (nextTier.req > 0L) nextTier.req else ach.target.coerceAtLeast(1L)
            } else 0L
            if (nextTier != null && effectiveTarget > 0L) {
                val pct = ((ach.value.coerceAtMost(effectiveTarget) * 100L) / effectiveTarget).toInt().coerceIn(0, 99)
                candidates += AchievementGemCandidate(
                    name = ach.name,
                    stars = ach.stars,
                    currentValue = ach.value,
                    nextTarget = effectiveTarget,
                    nextTierGems = nextTier.gems,
                    totalGemsRemaining = achGemsLeft,
                    progressPct = pct,
                )
            }
        }

        val top = candidates
            .sortedWith(compareByDescending<AchievementGemCandidate> { it.progressPct }.thenByDescending { it.nextTierGems })
            .take(6)

        return AchievementGemSummary(
            totalClaimableGemsRemaining = totalRemaining,
            topCandidates = top,
        )
    }
}
