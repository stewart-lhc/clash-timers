package com.kuswa.clashtimer.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Parses the Clash of Clans village data export (Settings → Data Export → Copy).
 * Pure Kotlin, no Android dependencies. Builder Base sections (`*2`, `clocktower_*`) are ignored, and so
 * is every key the app doesn't know (`building_variants`, `emotes`, `weapon`, `gear_up`, …).
 */
object ExportParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): ParseResult {
        val root = try {
            json.parseToJsonElement(text.trim())
        } catch (e: Exception) {
            return ParseResult.Invalid("Not JSON")
        }
        if (root !is JsonObject) return ParseResult.Invalid("Not a JSON object")

        val tag = (root["tag"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.uppercase()
        if (tag == null || !tag.startsWith("#")) return ParseResult.Invalid("Missing or invalid tag")
        val parsedName = listOf("name", "playerName", "player_name")
            .firstNotNullOfOrNull { key ->
                (root[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(AppSettings::cleanName)?.takeIf { it.isNotEmpty() }
            }
        val timestamp = (root["timestamp"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
            ?: return ParseResult.Invalid("Missing or invalid timestamp")
        val buildings = root["buildings"] as? JsonArray
            ?: return ParseResult.Invalid("Missing buildings")

        val jobs = mutableListOf<Job>()
        val helperOnFinished = mutableSetOf<JobCategory>()
        val items = LinkedHashSet<ExportItem>()
        val inventory = mutableListOf<InventoryEntry>()

        /** Adds a job if [obj] has a `timer`; a helper link on an item without one means the helper is idle. */
        fun visit(obj: JsonObject, category: JobCategory, source: JobSource, parentId: Int? = null, typeId: Int? = null) {
            val dataId = obj.int("data")
            dataId?.let {
                items += ExportItem(source.itemKind, it, typeId ?: parentId)
                val lvl = obj.int("lvl")
                if (lvl != null && source != JobSource.MODULE) {
                    inventory += InventoryEntry(
                        kind = source.itemKind,
                        dataId = it,
                        level = lvl.coerceAtLeast(0),
                        count = (obj.int("cnt") ?: 1).coerceAtLeast(1),
                        village = "home",
                        isUpgrading = obj.long("timer") != null,
                    )
                }
            }
            val job = obj.toJob(category, source, parentId, typeId)
            if (job != null) jobs += job
            else if (obj.flag("helper_recurrent")) helperOnFinished += category
        }
        fun visitAll(section: String, category: JobCategory, source: JobSource) =
            root.array(section).objects().forEach { visit(it, category, source) }

        // Builder jobs: buildings (incl. nested crafted-defense modules), traps, heroes, guardians.
        for (b in buildings.objects()) {
            visit(b, JobCategory.BUILDER, JobSource.BUILDING)
            val parentId = b.int("data")
            for (type in b.array("types").objects()) {
                val typeId = type.int("data")
                for (module in type.array("modules").objects()) {
                    visit(module, JobCategory.BUILDER, JobSource.MODULE, parentId, typeId)
                }
            }
        }
        visitAll("traps", JobCategory.BUILDER, JobSource.TRAP)
        visitAll("heroes", JobCategory.BUILDER, JobSource.HERO)
        visitAll("guardians", JobCategory.BUILDER, JobSource.GUARDIAN)

        // Lab: units, spells, siege machines.
        visitAll("units", JobCategory.LAB, JobSource.UNIT)
        visitAll("spells", JobCategory.LAB, JobSource.SPELL)
        visitAll("siege_machines", JobCategory.LAB, JobSource.SIEGE_MACHINE)

        // Pet house.
        visitAll("pets", JobCategory.PET, JobSource.PET)

        // Builder Base sections (kept separate from Home village `jobs` and `items`).
        val bbJobs = mutableListOf<Job>()
        val bbItems = LinkedHashSet<ExportItem>()
        fun visitBb(section: String, category: JobCategory, source: JobSource) {
            root.array(section).objects().forEach { obj ->
                val dataId = obj.int("data")
                dataId?.let {
                    bbItems += ExportItem(source.itemKind, it)
                    val lvl = obj.int("lvl")
                    if (lvl != null) {
                        inventory += InventoryEntry(
                            kind = source.itemKind,
                            dataId = it,
                            level = lvl.coerceAtLeast(0),
                            count = (obj.int("cnt") ?: 1).coerceAtLeast(1),
                            village = "builder",
                            isUpgrading = obj.long("timer") != null,
                        )
                    }
                }
                obj.toJob(category, source)?.let { bbJobs += it }
            }
        }
        visitBb("buildings2", JobCategory.BB_BUILDER, JobSource.BB_BUILDING)
        visitBb("traps2", JobCategory.BB_BUILDER, JobSource.BB_TRAP)
        visitBb("heroes2", JobCategory.BB_BUILDER, JobSource.BB_HERO)
        visitBb("units2", JobCategory.BB_LAB, JobSource.BB_UNIT)

        val homeBuildings = buildings.objects()
        val townHall = homeBuildings.firstOrNull { it.int("data") == GameIds.TOWN_HALL }?.int("lvl")
        val laboratoryLevel = homeBuildings.firstOrNull { it.int("data") == GameIds.LABORATORY }?.int("lvl")
        val petHouseLevel = homeBuildings.firstOrNull { it.int("data") == GameIds.PET_HOUSE }?.int("lvl")
        val helperHutLevel = homeBuildings.firstOrNull { it.int("data") == GameIds.HELPER_HUT }?.int("lvl")
        val blacksmithLevel = homeBuildings.firstOrNull { it.int("data") == GameIds.BLACKSMITH }?.int("lvl")
        val heroHallLevel = homeBuildings.firstOrNull { it.int("data") == GameIds.HERO_HALL }?.int("lvl")

        val equipmentEntries = root.array("equipment").objects().mapNotNull { eq ->
            val id = eq.int("data") ?: return@mapNotNull null
            val lvl = eq.int("lvl") ?: 1
            EquipmentEntry(dataId = id, level = lvl.coerceAtLeast(0))
        }
        val cosmetics = CosmeticsSummary(
            skins = (root.array("skins")?.size ?: 0) + (root.array("skins2")?.size ?: 0),
            sceneries = (root.array("sceneries")?.size ?: 0) + (root.array("sceneries2")?.size ?: 0),
            decos = root.array("decos").objects().sumOf { (it.int("cnt") ?: 1).coerceAtLeast(1) } +
                root.array("decos2").objects().sumOf { (it.int("cnt") ?: 1).coerceAtLeast(1) },
            obstacles = root.array("obstacles").objects().sumOf { (it.int("cnt") ?: 1).coerceAtLeast(1) } +
                root.array("obstacles2").objects().sumOf { (it.int("cnt") ?: 1).coerceAtLeast(1) },
            houseParts = root.array("house_parts")?.size ?: 0,
            emotes = root.array("emotes")?.size ?: 0,
        )

        val buildings2 = root.array("buildings2").objects()
        val bbUnlockedByTh = townHall == null || townHall >= VillageUnlocks.MIN_TH_BUILDER_BASE || bbJobs.isNotEmpty()
        val builderHallLevel = buildings2.firstOrNull { it.int("data") == GameIds.BUILDER_HALL }
            ?.int("lvl")
            ?.takeIf { it >= 1 && bbUnlockedByTh }
        val starLaboratoryLevel = buildings2.firstOrNull { it.int("data") == GameIds.STAR_LABORATORY }
            ?.int("lvl")
            ?.takeIf { it >= 1 && builderHallLevel != null }
        val clockTowerLevel = buildings2.firstOrNull { it.int("data") == GameIds.CLOCK_TOWER }
            ?.int("lvl")
            ?.takeIf { it >= 1 && builderHallLevel != null && builderHallLevel >= VillageUnlocks.MIN_BH_CLOCK_TOWER }
        val hasOttoOutpost = builderHallLevel != null &&
            builderHallLevel >= VillageUnlocks.MIN_BH_OTTO_OUTPOST &&
            buildings2.any { it.int("data") == GameIds.OTTO_OUTPOST && (it.int("lvl") ?: 1) >= 1 }

        // Active potions and Builder Base Clock Tower.
        val boosts = root["boosts"] as? JsonObject
        fun boostLeft(key: String): Long? = boosts?.long(key)?.takeIf { it > 0 }

        val huts = homeBuildings
            .filter { it.int("data") == GameIds.BUILDERS_HUT }
            .sumOf { it.int("cnt") ?: 1 }
        val bobsHut = homeBuildings.any { it.int("data") == GameIds.BOBS_HUT }

        val helpers = root.array("helpers").objects().mapNotNull { h ->
            val id = h.int("data") ?: return@mapNotNull null
            // The Prospector can come without `helper_cooldown` (alt_export_1.json): kept as null.
            Helper(dataId = id, level = h.int("lvl") ?: 0, cooldown = h.long("helper_cooldown")?.coerceAtLeast(0))
        }

        return ParseResult.Success(
            VillageExport(
                tag = tag,
                timestamp = timestamp,
                townHallLevel = townHall,
                builderHutCount = huts,
                hasBobsHut = bobsHut,
                helpers = helpers,
                jobs = assignOccurrences(jobs),
                helperOnFinishedItem = helperOnFinished,
                builderBoostRemaining = boostLeft("builder_boost"),
                labBoostRemaining = boostLeft("lab_boost"),
                petBoostRemaining = boostLeft("pet_boost"),
                items = items.toList(),
                bbJobs = assignOccurrences(bbJobs),
                bbItems = bbItems.toList(),
                builderHallLevel = builderHallLevel,
                clockTowerLevel = clockTowerLevel,
                hasOttoOutpost = hasOttoOutpost,
                clockTowerBoostRemaining = if (builderHallLevel != null) boostLeft("clocktower_boost") else null,
                clockTowerCooldownRemaining = if (builderHallLevel != null) boostLeft("clocktower_cooldown") else null,
                laboratoryLevel = laboratoryLevel,
                petHouseLevel = petHouseLevel,
                helperHutLevel = helperHutLevel,
                starLaboratoryLevel = starLaboratoryLevel,
                playerName = parsedName,
                inventory = inventory,
                equipment = equipmentEntries,
                blacksmithLevel = blacksmithLevel,
                heroHallLevel = heroHallLevel,
                cosmetics = cosmetics,
            )
        )
    }

    private fun assignOccurrences(jobs: List<Job>): List<Job> {
        val seen = HashMap<Triple<JobCategory, Int, Int>, Int>()
        return jobs.map { job ->
            val k = Triple(job.category, job.dataId, job.targetLevel)
            val n = seen.getOrDefault(k, 0)
            seen[k] = n + 1
            job.copy(occurrence = n)
        }
    }

    /** Returns a job if this object carries a `timer`; `gear_up` and other fields are not timers. */
    private fun JsonObject.toJob(
        category: JobCategory,
        source: JobSource,
        parentDataId: Int? = null,
        typeDataId: Int? = null,
    ): Job? {
        val timer = long("timer") ?: return null
        val id = int("data") ?: return null
        return Job(
            category = category,
            source = source,
            dataId = id,
            currentLevel = int("lvl") ?: 0,
            remainingAtT0 = timer.coerceAtLeast(0),
            helperLinked = flag("helper_recurrent"),
            parentDataId = parentDataId,
            typeDataId = typeDataId,
            isGoblin = flag("extra"),
            helperTimer = (long("helper_timer") ?: 0L).coerceAtLeast(0),
        )
    }

    /** True for JSON `true` or integer `1` (`"helper_recurrent": false` is common). */
    private fun JsonObject.flag(key: String): Boolean {
        val p = this[key] as? JsonPrimitive ?: return false
        return p.booleanOrNull == true || (!p.isString && p.intOrNull == 1)
    }
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonArray?.objects(): List<JsonObject> = this?.filterIsInstance<JsonObject>() ?: emptyList()
}
