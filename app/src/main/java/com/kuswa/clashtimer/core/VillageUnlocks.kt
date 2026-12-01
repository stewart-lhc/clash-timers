package com.kuswa.clashtimer.core

/**
 * Official Clash of Clans facility unlock thresholds sourced from Supercell `static_data.json`
 * (`assets/facility_unlocks.json`), combined with built-building presence in the village export.
 */
object VillageUnlocks {
    const val MIN_TH_LABORATORY = 3
    const val MIN_TH_BUILDER_BASE = 4
    const val MIN_TH_HELPER_HUT = 9
    const val MIN_TH_LAB_ASSISTANT = 9
    const val MIN_TH_APPRENTICE = 10
    const val MIN_TH_PROSPECTOR = 10
    const val MIN_TH_ALCHEMIST = 11
    const val MIN_TH_PET_HOUSE = 14

    const val MIN_BH_STAR_LABORATORY = 1
    const val MIN_BH_CLOCK_TOWER = 4
    const val MIN_BH_OTTO_OUTPOST = 6

    fun hasLaboratory(export: VillageExport): Boolean {
        if (export.labJobs.isNotEmpty()) return true
        val th = export.townHallLevel
        if (th != null && th < MIN_TH_LABORATORY) return false
        return (export.laboratoryLevel ?: 0) >= 1
    }

    fun hasPetHouse(export: VillageExport): Boolean {
        if (export.petJobs.isNotEmpty()) return true
        val th = export.townHallLevel
        if (th != null && th < MIN_TH_PET_HOUSE) return false
        return (export.petHouseLevel ?: 0) >= 1
    }

    fun hasBuilderBase(export: VillageExport): Boolean {
        if (export.bbJobs.isNotEmpty()) return true
        val th = export.townHallLevel
        if (th != null && th < MIN_TH_BUILDER_BASE) return false
        return (export.builderHallLevel ?: 0) >= 1
    }

    fun hasStarLaboratory(export: VillageExport): Boolean {
        if (!hasBuilderBase(export)) return false
        if (export.bbLabJobs.isNotEmpty()) return true
        val bh = export.builderHallLevel
        if (bh != null && bh < MIN_BH_STAR_LABORATORY) return false
        return (export.starLaboratoryLevel ?: 0) >= 1
    }

    fun hasClockTower(export: VillageExport): Boolean {
        if (!hasBuilderBase(export)) return false
        if (export.clockTowerBoostRemaining != null || export.clockTowerCooldownRemaining != null) return true
        val bh = export.builderHallLevel
        if (bh != null && bh < MIN_BH_CLOCK_TOWER) return false
        return (export.clockTowerLevel ?: 0) >= 1
    }

    fun hasHelperHut(export: VillageExport): Boolean {
        if (export.helpers.isNotEmpty()) return true
        val th = export.townHallLevel
        if (th != null && th < MIN_TH_HELPER_HUT) return false
        return (export.helperHutLevel ?: 0) >= 1
    }

    fun canLinkApprentice(export: VillageExport): Boolean =
        export.helper(GameIds.HELPER_BUILDERS_APPRENTICE) != null ||
            (export.townHallLevel == null && export.helpers.isEmpty())

    fun canLinkLabAssistant(export: VillageExport): Boolean =
        export.helper(GameIds.HELPER_LAB_ASSISTANT) != null ||
            (export.townHallLevel == null && export.helpers.isEmpty())
}
