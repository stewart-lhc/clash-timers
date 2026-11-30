package com.kuswa.clashtimer.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSyncGuardTest {

    @Test
    fun triggersOnlyOnExitFromGlobalOrChinaClashWith5sDebounce() {
        val guard = AutoSyncGuard(debounceMs = 5_000L)

        // Disabled -> never triggers
        assertFalse(guard.onWindowChanged("com.supercell.clashofclans", enabled = false, nowMs = 1_000L))
        assertFalse(guard.onWindowChanged("com.android.launcher3", enabled = false, nowMs = 2_000L))

        // Enabled: Launcher -> Global Clash (entering) does NOT trigger
        assertFalse(guard.onWindowChanged("com.supercell.clashofclans", enabled = true, nowMs = 10_000L))
        // Still inside Global Clash -> does NOT trigger
        assertFalse(guard.onWindowChanged("com.supercell.clashofclans", enabled = true, nowMs = 12_000L))
        // Exiting Global Clash to Launcher -> triggers!
        assertTrue(guard.onWindowChanged("com.android.launcher3", enabled = true, nowMs = 13_000L))

        // Rapid re-enter + exit within 5s debounce -> suppressed
        assertFalse(guard.onWindowChanged("com.tencent.tmgp.supercell.clashofclans", enabled = true, nowMs = 14_000L))
        assertFalse(guard.onWindowChanged("com.android.launcher3", enabled = true, nowMs = 16_000L))

        // Exiting CN Clash after >= 5s from last trigger (13_000 -> 19_000) -> triggers!
        assertFalse(guard.onWindowChanged("com.tencent.tmgp.supercell.clashofclans", enabled = true, nowMs = 18_500L))
        assertTrue(guard.onWindowChanged("com.android.launcher3", enabled = true, nowMs = 19_000L))
    }
}
