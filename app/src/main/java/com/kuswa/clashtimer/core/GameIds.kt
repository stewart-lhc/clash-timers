package com.kuswa.clashtimer.core

/** Raw `data` IDs from the village export that the app logic depends on. */
object GameIds {
    const val TOWN_HALL = 1000001
    const val LABORATORY = 1000007
    const val BUILDERS_HUT = 1000015
    const val BOBS_HUT = 1000064
    const val PET_HOUSE = 1000068
    const val HELPER_HUT = 1000093

    // Builder Base buildings
    const val BUILDER_HALL = 1000034
    const val CLOCK_TOWER = 1000039
    const val STAR_LABORATORY = 1000046
    const val OTTO_OUTPOST = 1000078

    // Additional Home IDs used for full inventory & tools
    const val WALL = 1000010
    const val BLACKSMITH = 1000070
    const val HERO_HALL = 1000071
    const val LIGHTNING_SPELL = 26000000
    const val EARTHQUAKE_SPELL = 26000010

    // Helper IDs, confirmed against clash-of-clans-data@0.19.1 + village export.
    const val HELPER_BUILDERS_APPRENTICE = 93000000
    const val HELPER_LAB_ASSISTANT = 93000001
    const val HELPER_PROSPECTOR = 93000002
    const val HELPER_ALCHEMIST = 93000003

    // Kept for backwards compatibility with earlier tests.
    const val HELPER_ALCHEMIST_GUESS = HELPER_ALCHEMIST
}
