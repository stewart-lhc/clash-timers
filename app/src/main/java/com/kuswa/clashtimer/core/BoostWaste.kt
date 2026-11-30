package com.kuswa.clashtimer.core

import kotlin.math.roundToLong

data class BoostWasteInfo(
    /** Wall-clock seconds during which affecting boosts run completely idle after completion. */
    val wastedWallSec: Long,
    /** Effective in-game speedup seconds lost during [wastedWallSec] (sum of extra multipliers). */
    val wastedSavedSec: Long,
    /** Which boost types are still active after the last affected job finishes. */
    val wastedBoostTypes: Set<BoostType>,
    /** Latest end epoch s among wasted boosts. */
    val boostEndsAt: Long,
) {
    val badgeText: String get() = "!${HelperStatuses.formatCooldown(wastedWallSec)}"
}

/**
 * Computes wasted potion / snack time using exact piecewise integration over every active
 * or queued [BoostUse] window that extends past the completion of ALL affected jobs.
 *
 * For example, if 5 builders finish before a Builder Potion ends while the 6th builder works past
 * the potion's end, the potion is still active on that 6th builder (not idle waste). When the
 * last affected job (or the single Lab / Pet job) completes before the boost ends, every remaining
 * second of that boost is integrated with its exact multiplier.
 */
object BoostWaste {

    /**
     * Analyzes waste triggered when [job] completes at [finishAt], given all active/timed jobs
     * [allTimings] in the village. Only boosts whose affected jobs ALL finish at or before [finishAt]
     * (with [job] being the final or tied-final affected job) are counted as wasted by [job].
     */
    fun analyzeJob(
        job: Job,
        finishAt: Long,
        allTimings: List<Pair<Job, Long>>,
        boosts: List<BoostUse>,
        settings: BoostSettings,
        now: Long,
    ): BoostWasteInfo? {
        if (Finish.isDone(finishAt, now)) return null
        val wasteStart = maxOf(finishAt, now)
        val idleBoosts = boosts.filter { use ->
            if (!use.type.affects(job) || use.end <= wasteStart) return@filter false
            val maxFinishForType = allTimings
                .filter { (j, _) -> use.type.affects(j) }
                .maxOfOrNull { it.second }
                ?: finishAt
            finishAt >= maxFinishForType && use.end > maxFinishForType
        }
        return integrateWaste(wasteStart, idleBoosts, settings)
    }

    /** Convenience overload when [job] is the only relevant job in its boost scope. */
    fun analyzeJob(
        job: Job,
        finishAt: Long,
        boosts: List<BoostUse>,
        settings: BoostSettings,
        now: Long,
    ): BoostWasteInfo? = analyzeJob(job, finishAt, listOf(job to finishAt), boosts, settings, now)

    fun integrateWaste(
        wasteStart: Long,
        affectingBoosts: List<BoostUse>,
        settings: BoostSettings,
    ): BoostWasteInfo? {
        if (affectingBoosts.isEmpty()) return null
        val dur = settings.boostDurationSec.coerceAtLeast(1).toDouble()
        val points = buildList {
            add(wasteStart)
            affectingBoosts.forEach { u ->
                add(maxOf(u.start, wasteStart))
                add(u.end)
            }
        }.distinct().sorted()

        var wallSec = 0L
        var savedSec = 0.0
        val wastedTypes = linkedSetOf<BoostType>()

        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            if (b <= a) continue
            val activeInSeg = affectingBoosts.filter { it.start <= a && it.end >= b }
            if (activeInSeg.isEmpty()) continue
            val len = b - a
            wallSec += len
            val extraRate = activeInSeg.sumOf { settings.savingFor(it.type) / dur }
            savedSec += len * extraRate
            activeInSeg.forEach { wastedTypes += it.type }
        }

        if (wallSec <= 0L) return null
        return BoostWasteInfo(
            wastedWallSec = wallSec,
            wastedSavedSec = savedSec.roundToLong(),
            wastedBoostTypes = wastedTypes,
            boostEndsAt = affectingBoosts.maxOf { it.end },
        )
    }

    fun formatDurationShort(seconds: Long): String {
        val totalMin = ((seconds.coerceAtLeast(1) + 59) / 60)
        val hours = totalMin / 60
        val mins = totalMin % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
