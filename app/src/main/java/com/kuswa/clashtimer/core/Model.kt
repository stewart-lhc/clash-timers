package com.kuswa.clashtimer.core

enum class JobCategory { BUILDER, LAB, PET, BB_BUILDER, BB_LAB }

/** Where in the export a job was found. */
enum class JobSource { BUILDING, MODULE, TRAP, HERO, GUARDIAN, UNIT, SPELL, SIEGE_MACHINE, PET, BB_BUILDING, BB_TRAP, BB_HERO, BB_UNIT }

/**
 * One running upgrade from the export.
 *
 * @param currentLevel `lvl` from the export; 0 means the building is under construction.
 * @param remainingAtT0 the export's `timer`: raw seconds remaining at the export timestamp
 *   (never includes future helper sessions).
 * @param helperLinked `helper_recurrent: true` on the item.
 * @param parentDataId for crafted-defense modules: the parent defense's `data` (e.g. 1000097).
 * @param typeDataId for crafted-defense modules: the `types[].data` the module belongs to.
 * @param isGoblin `"extra": true` — done by the event Goblin Builder (a temporary extra builder),
 *   not one of the regular builders.
 * @param helperTimer `helper_timer`: seconds left in the helper hour running on this item right now
 *   (applies to both recurring and one-time active helper sessions; 0 = no session running).
 * @param occurrence 0-based index among jobs with the same category + data + target level,
 *   so two identical upgrades (e.g. two Wizard Towers → 17) get distinct keys.
 */
data class Job(
    val category: JobCategory,
    val source: JobSource,
    val dataId: Int,
    val currentLevel: Int,
    val remainingAtT0: Long,
    val helperLinked: Boolean,
    val parentDataId: Int? = null,
    val typeDataId: Int? = null,
    val occurrence: Int = 0,
    val isGoblin: Boolean = false,
    val helperTimer: Long = 0,
) {
    val targetLevel: Int get() = currentLevel + 1
    val isNewBuilding: Boolean get() = currentLevel == 0
    val key: String get() = "$category:$dataId:$targetLevel#$occurrence"

    /** True while the active helper session reported by `helper_timer` is still running at [now]. */
    fun isHelperSessionActiveAt(exportTimestamp: Long, now: Long): Boolean =
        helperTimer > 0L && now < exportTimestamp + helperTimer
}

/**
 * One entry of the export's `helpers` array.
 * @param cooldown `helper_cooldown`: seconds until this helper's next session, or null when the key is
 *   missing (seen on the Prospector in alt_export_1.json; treated as "no cooldown running").
 */
data class Helper(val dataId: Int, val level: Int, val cooldown: Long?)

data class VillageExport(
    val tag: String,
    /** UNIX seconds when the export was copied — T0 for the timer engine. */
    val timestamp: Long,
    val townHallLevel: Int?,
    /** Sum of `cnt` over Builder's Hut entries (1000015). */
    val builderHutCount: Int,
    /** B.O.B's Hut (1000064) present → one extra builder. */
    val hasBobsHut: Boolean = false,
    val helpers: List<Helper>,
    val jobs: List<Job>,
    /**
     * Categories whose helper has `helper_recurrent: true` on an item with no `timer`, i.e. the helper
     * is assigned to something already finished and is effectively idle (e.g. a spell in export 3).
     */
    val helperOnFinishedItem: Set<JobCategory> = emptySet(),
    /** `boosts.builder_boost`: seconds left on an active home-village builder potion at T0, or null. */
    val builderBoostRemaining: Long? = null,
    /** `boosts.lab_boost`: seconds left on an active research potion at T0, or null. */
    val labBoostRemaining: Long? = null,
    /** `boosts.pet_boost`: seconds left on an active pet potion at T0, or null. */
    val petBoostRemaining: Long? = null,
    /** Every item the export lists in the sections the app names (for the "Unknown items" screen). */
    val items: List<ExportItem> = emptyList(),
    /** Builder Base running upgrades (kept separate from Home [jobs]). */
    val bbJobs: List<Job> = emptyList(),
    val bbItems: List<ExportItem> = emptyList(),
    val builderHallLevel: Int? = null,
    val clockTowerLevel: Int? = null,
    val hasOttoOutpost: Boolean = false,
    val clockTowerBoostRemaining: Long? = null,
    val clockTowerCooldownRemaining: Long? = null,
    val laboratoryLevel: Int? = null,
    val petHouseLevel: Int? = null,
    val helperHutLevel: Int? = null,
    val starLaboratoryLevel: Int? = null,
    /** Optional player nickname if present in an enriched export JSON (`name` / `playerName` / `player_name`). */
    val playerName: String? = null,
    /** Full village asset snapshot parsed from the export JSON (buildings, traps, walls, troops, spells, heroes, pets, BB). */
    val inventory: List<InventoryEntry> = emptyList(),
    /** Hero equipment levels parsed from the export's `equipment` array. */
    val equipment: List<EquipmentEntry> = emptyList(),
    val blacksmithLevel: Int? = null,
    val heroHallLevel: Int? = null,
    val cosmetics: CosmeticsSummary = CosmeticsSummary(),
) {
    /** Builders derived from the export: huts + B.O.B. Null if no huts were found. */
    val derivedTotalBuilders: Int?
        get() = if (builderHutCount > 0) builderHutCount + (if (hasBobsHut) 1 else 0) else null

    /** Builder Base builders derived from Builder Hall + O.T.T.O's Outpost (max 2 regular). */
    val derivedBbBuilders: Int?
        get() = if (builderHallLevel != null) (if (hasOttoOutpost) 2 else 1) else null

    val bbBuilderJobs: List<Job> get() = bbJobs.filter { it.category == JobCategory.BB_BUILDER }
    val regularBbBuilderJobs: List<Job> get() = bbBuilderJobs.filter { !it.isGoblin }
    val bbLabJobs: List<Job> get() = bbJobs.filter { it.category == JobCategory.BB_LAB }
    val bbLabJob: Job? get() = bbLabJobs.firstOrNull()

    val builderJobs: List<Job> get() = jobs.filter { it.category == JobCategory.BUILDER }
    /** Builder jobs done by the regular builders (excludes the Goblin Builder). */
    val regularBuilderJobs: List<Job> get() = builderJobs.filter { !it.isGoblin }
    val labJobs: List<Job> get() = jobs.filter { it.category == JobCategory.LAB }
    val petJobs: List<Job> get() = jobs.filter { it.category == JobCategory.PET }

    /** The laboratory's own research (not the event Goblin Researcher's). */
    val labJob: Job? get() = labJobs.firstOrNull { !it.isGoblin }
    /** Research done by the event Goblin Researcher (`"extra": true` on a lab item), if any. */
    val goblinLabJob: Job? get() = labJobs.firstOrNull { it.isGoblin }
    val petJob: Job? get() = petJobs.firstOrNull()

    fun helper(dataId: Int): Helper? = helpers.firstOrNull { it.dataId == dataId }

    /** All helpers share the same cooldown; the first one present, or null if none has one. */
    val helperCooldown: Long? get() = helpers.firstNotNullOfOrNull { it.cooldown }

    /** First helper activation after T0. Repeats every [BoostSettings.helperPeriodSec]. */
    val nextHelperActivation: Long? get() = helperCooldown?.let { timestamp + it }
}

/** Which list of the export an item came from; decides its fallback name and icon. */
enum class ItemKind { BUILDING, MODULE, TRAP, HERO, GUARDIAN, TROOP, SPELL, SIEGE_MACHINE, PET }

/** An item listed in the export, upgrading or not. [parentDataId] is the crafted defense of a module. */
data class ExportItem(val kind: ItemKind, val dataId: Int, val parentDataId: Int? = null)

/** Full inventory entry from the export (buildings, walls, traps, heroes, troops, spells, pets, BB). */
data class InventoryEntry(
    val kind: ItemKind,
    val dataId: Int,
    val level: Int,
    val count: Int = 1,
    val village: String = "home",
    val isUpgrading: Boolean = false,
)

/** Hero equipment entry from the export's `equipment` array. */
data class EquipmentEntry(
    val dataId: Int,
    val level: Int,
)

/** Collection counts from the export (`skins`, `sceneries`, `decos`, `obstacles`, `house_parts`, `emotes`). */
data class CosmeticsSummary(
    val skins: Int = 0,
    val sceneries: Int = 0,
    val decos: Int = 0,
    val obstacles: Int = 0,
    val houseParts: Int = 0,
    val emotes: Int = 0,
)

val JobSource.itemKind: ItemKind
    get() = when (this) {
        JobSource.BUILDING -> ItemKind.BUILDING
        JobSource.MODULE -> ItemKind.MODULE
        JobSource.TRAP -> ItemKind.TRAP
        JobSource.HERO -> ItemKind.HERO
        JobSource.GUARDIAN -> ItemKind.GUARDIAN
        JobSource.UNIT -> ItemKind.TROOP
        JobSource.SPELL -> ItemKind.SPELL
        JobSource.SIEGE_MACHINE -> ItemKind.SIEGE_MACHINE
        JobSource.PET -> ItemKind.PET
        JobSource.BB_BUILDING -> ItemKind.BUILDING
        JobSource.BB_TRAP -> ItemKind.TRAP
        JobSource.BB_HERO -> ItemKind.HERO
        JobSource.BB_UNIT -> ItemKind.TROOP
    }

sealed interface ParseResult {
    data class Success(val export: VillageExport) : ParseResult
    data class Invalid(val reason: String) : ParseResult
}
