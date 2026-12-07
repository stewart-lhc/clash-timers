package com.kuswa.clashtimer.core

import kotlin.math.ceil
import kotlin.math.max

data class ZapQuakeOption(
    val earthquakes: Int,
    val lightnings: Int,
    val totalHousingSpace: Int,
    val remainingHpAfterEq: Int,
    val isOptimal: Boolean = false,
)

/**
 * Exact Clash of Clans ZapQuake (Lightning + Earthquake) spell calculator.
 * Uses CoC's diminishing Earthquake damage formula:
 *   k EQs deal total fraction = sum_{n=1..k} (p / (2*n - 1)), capped at 1.0,
 *   where p = first-hit buildingDamagePercent / 100.0 (e.g. 0.29 at max EQ).
 */
object ZapQuakeCalculator {

    fun earthquakeTotalFraction(earthquakes: Int, firstHitPercent: Double): Double {
        if (earthquakes <= 0 || firstHitPercent <= 0.0) return 0.0
        val p = firstHitPercent / 100.0
        var total = 0.0
        for (n in 1..earthquakes) {
            total += p / (2 * n - 1)
        }
        return total.coerceAtMost(1.0)
    }

    fun calculate(
        defenseHp: Int,
        lightningDamage: Int,
        earthquakePercent: Double,
        maxEarthquakes: Int = 3,
    ): List<ZapQuakeOption> {
        if (defenseHp <= 0 || lightningDamage <= 0) return emptyList()
        val raw = mutableListOf<ZapQuakeOption>()
        for (eq in 0..maxEarthquakes.coerceIn(0, 4)) {
            val frac = earthquakeTotalFraction(eq, earthquakePercent)
            val remHp = (defenseHp * (1.0 - frac)).coerceAtLeast(0.0)
            val zaps = if (remHp <= 1e-6) 0 else max(0, ceil((remHp - 1e-6) / lightningDamage).toInt())
            raw += ZapQuakeOption(
                earthquakes = eq,
                lightnings = zaps,
                totalHousingSpace = eq + zaps,
                remainingHpAfterEq = remHp.toInt(),
            )
        }
        val minSpace = raw.minOfOrNull { it.totalHousingSpace } ?: Int.MAX_VALUE
        return raw.sortedWith(compareBy<ZapQuakeOption> { it.totalHousingSpace }.thenBy { it.earthquakes })
            .map { it.copy(isOptimal = it.totalHousingSpace == minSpace) }
    }
}
