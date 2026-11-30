package com.kuswa.clashtimer.core

/** Pure state machine guarding Accessibility auto-sync against spurious or rapid duplicate triggers. */
object AutoSyncPackages {
    val COC_PACKAGES: Set<String> = setOf(
        "com.supercell.clashofclans",
        "com.tencent.tmgp.supercell.clashofclans",
    )
}

class AutoSyncGuard(private val debounceMs: Long = 5_000L) {
    private var lastPackage: String? = null
    private var lastTriggerMs: Long = Long.MIN_VALUE / 4

    /**
     * Returns true ONLY when [enabled] is true, the foreground window transitions OUT of a
     * Clash of Clans package (Global or CN) into another app/launcher, and at least [debounceMs]
     * has elapsed since the previous trigger.
     */
    fun onWindowChanged(packageName: String?, enabled: Boolean, nowMs: Long): Boolean {
        if (packageName.isNullOrBlank()) return false
        val wasClash = lastPackage in AutoSyncPackages.COC_PACKAGES
        val nowClash = packageName in AutoSyncPackages.COC_PACKAGES
        lastPackage = packageName
        if (!enabled || !wasClash || nowClash) return false
        if (nowMs - lastTriggerMs < debounceMs) return false
        lastTriggerMs = nowMs
        return true
    }

    fun reset() {
        lastPackage = null
        lastTriggerMs = Long.MIN_VALUE / 4
    }
}
