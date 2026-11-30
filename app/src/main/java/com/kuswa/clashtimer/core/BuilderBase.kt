package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/** Which village(s) the widget or dashboard displays. */
@Serializable
enum class VillageScope {
    HOME,
    BUILDER_BASE,
    MIXED,
}

/**
 * Clock Tower rules: speeds up all Builder Base builders and Star Laboratory at 10× speed
 * (1× normal + 9× boost) for `durationSec(level)` (14m at Lv1 up to 32m at Lv10).
 */
object ClockTower {
    const val MULTIPLIER = 10
    const val DEFAULT_COOLDOWN_SEC = 22 * 3600L

    val LEVEL_DURATION_MIN: Map<Int, Int> = mapOf(
        1 to 14,
        2 to 16,
        3 to 18,
        4 to 20,
        5 to 22,
        6 to 24,
        7 to 26,
        8 to 28,
        9 to 30,
        10 to 32,
    )

    fun durationSec(level: Int?): Long {
        val mins = level?.let { LEVEL_DURATION_MIN[it.coerceIn(1, 10)] } ?: 14
        return mins * 60L
    }
}
