package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZapQuakeCalculatorTest {

    @Test
    fun `earthquake diminishing damage formula matches CoC rules`() {
        assertEquals(0.0, ZapQuakeCalculator.earthquakeTotalFraction(0, 29.0), 1e-6)
        assertEquals(0.29, ZapQuakeCalculator.earthquakeTotalFraction(1, 29.0), 1e-6)
        assertEquals(0.29 + 0.29 / 3.0, ZapQuakeCalculator.earthquakeTotalFraction(2, 29.0), 1e-6)
        assertEquals(0.29 + 0.29 / 3.0 + 0.29 / 5.0, ZapQuakeCalculator.earthquakeTotalFraction(3, 29.0), 1e-6)
    }

    @Test
    fun `ZapQuakeCalculator finds optimal spell housing space combination`() {
        // Level 15 Air Defense ~1850 HP vs Level 11 Lightning (640 dmg) & Level 5 EQ (29%)
        // 0 EQ -> ceil(1850/640) = 3 Zaps (3 space)
        // 1 EQ -> 1850 * 0.71 = 1313.5 -> ceil(1313.5/640) = 3 Zaps (4 space)
        val options = ZapQuakeCalculator.calculate(defenseHp = 1850, lightningDamage = 640, earthquakePercent = 29.0)
        assertEquals(3, options.first().totalHousingSpace)
        assertTrue(options.first().isOptimal)
        assertEquals(0, options.first().earthquakes)
        assertEquals(3, options.first().lightnings)

        // High-HP Scattershot 5400 HP vs 640 Lightning & 29% EQ:
        // 0 EQ -> 9 space; 1 EQ (rem 3834) -> 6 Zaps + 1 EQ = 7 space
        val heavy = ZapQuakeCalculator.calculate(defenseHp = 5400, lightningDamage = 640, earthquakePercent = 29.0)
        assertEquals(7, heavy.first().totalHousingSpace)
        assertEquals(1, heavy.first().earthquakes)
        assertEquals(6, heavy.first().lightnings)
    }
}
