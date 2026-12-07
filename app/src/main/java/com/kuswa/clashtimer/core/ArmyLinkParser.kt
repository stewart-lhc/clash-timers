package com.kuswa.clashtimer.core

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

private val catalogJson = Json { ignoreUnknownKeys = true }

@Serializable
data class EquipmentCatalogMeta(
    val name: String,
    val hero: String = "",
    val epic: Boolean = false,
)

@Serializable
data class UnitCatalogMeta(
    val name: String,
    val type: String = "Troop",
    val housingSpace: Int = 1,
    val isSuper: Boolean = false,
    val isFlying: Boolean = false,
)

@Serializable
data class ArmyLinkCatalog(
    val heroes: Map<String, String> = emptyMap(),
    val pets: Map<String, String> = emptyMap(),
    val equipment: Map<String, EquipmentCatalogMeta> = emptyMap(),
    val troops: Map<String, UnitCatalogMeta> = emptyMap(),
    val spells: Map<String, UnitCatalogMeta> = emptyMap(),
) {
    companion object {
        @Volatile
        private var cached: ArmyLinkCatalog? = null

        fun fromJsonString(raw: String): ArmyLinkCatalog =
            catalogJson.decodeFromString(raw)

        fun get(context: Context): ArmyLinkCatalog {
            cached?.let { return it }
            return synchronized(this) {
                cached ?: runCatching {
                    val raw = context.assets.open("army_link_catalog.json")
                        .bufferedReader()
                        .use { it.readText() }
                    fromJsonString(raw)
                }.getOrElse { ArmyLinkCatalog() }.also { cached = it }
            }
        }
    }
}

data class ParsedBaseRef(
    val thLevel: Int,
    val village: String,
    val isWarBase: Boolean,
    val region: String,
    val layoutId: String,
    val copyUrl: String?,
    val cnShortCode: String?,
)

object ArmyLinkParser {
    private val HTML_AMP_REGEX = Regex("&amp;|&#0*38;|&#x0*26;", RegexOption.IGNORE_CASE)
    private val SECTION_REGEX = Regex("([hidus])([^hidus]*)", RegexOption.IGNORE_CASE)
    private val HERO_REGEX = Regex("^(\\d+)(?:m(\\d+))?(?:p(\\d+))?(?:e(\\d+(?:_\\d+)*))?$", RegexOption.IGNORE_CASE)
    private val UNIT_REGEX = Regex("^(\\d+)x(\\d+)$", RegexOption.IGNORE_CASE)
    private val CN_SHORT_REGEX = Regex("^((TH|BH)(\\d{1,2}):([A-Z]{2}):[A-Za-z0-9_-]{6,})$", RegexOption.IGNORE_CASE)
    private val LAYOUT_ID_PREFIX_REGEX = Regex("^(TH|BH)(\\d{1,2}):([A-Z]{2}):", RegexOption.IGNORE_CASE)

    fun unescapeHtmlEntities(raw: String): String =
        HTML_AMP_REGEX.replace(raw, "&").trim()

    private fun extractQueryParams(url: String): Map<String, String> {
        val qIdx = url.indexOf('?')
        if (qIdx < 0 || qIdx >= url.length - 1) return emptyMap()
        val fragmentIdx = url.indexOf('#', startIndex = qIdx + 1)
        val query = if (fragmentIdx >= 0) {
            url.substring(qIdx + 1, fragmentIdx)
        } else {
            url.substring(qIdx + 1)
        }
        val out = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) continue
            val eqIdx = pair.indexOf('=')
            val key = decodeUrlPart(if (eqIdx >= 0) pair.substring(0, eqIdx) else pair).lowercase()
            val value = if (eqIdx >= 0) decodeUrlPart(pair.substring(eqIdx + 1)) else ""
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    private fun decodeUrlPart(raw: String): String =
        runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)

    fun parse(rawUrl: String, catalog: ArmyLinkCatalog): ParsedArmy? {
        val clean = unescapeHtmlEntities(rawUrl)
        if (clean.isBlank()) return null
        val params = extractQueryParams(clean)
        val action = params["action"]?.lowercase()
        val armyParam = params["army"].orEmpty()
        if (action != null && action != "copyarmy") return null
        if (armyParam.isBlank()) return null

        val sections = HashMap<Char, String>()
        for (match in SECTION_REGEX.findAll(armyParam)) {
            val key = match.groupValues[1].lowercase().firstOrNull() ?: continue
            sections[key] = match.groupValues[2]
        }

        val heroes = parseHeroes(sections['h'].orEmpty(), catalog)
        val mainUnits = parseUnitList(sections['u'].orEmpty(), isSpell = false, catalog = catalog)
        val troops = mainUnits.filter { it.type != "Siege" }
        val sieges = mainUnits.filter { it.type == "Siege" }
        val spells = parseUnitList(sections['s'].orEmpty(), isSpell = true, catalog = catalog)
        val ccTroops = parseUnitList(sections['i'].orEmpty(), isSpell = false, catalog = catalog)
        val ccSpells = parseUnitList(sections['d'].orEmpty(), isSpell = true, catalog = catalog)

        if (troops.isEmpty() && spells.isEmpty() && heroes.isEmpty() && ccTroops.isEmpty()) {
            return null
        }

        val housingSpace = troops.sumOf { it.count * it.housingSpace.coerceAtLeast(1) }
        val classification = classifyArmy(troops, spells, sieges, ccTroops)
        return ParsedArmy(
            heroes = heroes,
            troops = troops,
            spells = spells,
            sieges = sieges,
            ccTroops = ccTroops,
            ccSpells = ccSpells,
            housingSpace = housingSpace,
            coreUnits = classification.coreUnits,
            style = classification.style,
            archetypeKey = classification.archetypeKey,
        )
    }

    private fun parseHeroes(rawSection: String, catalog: ArmyLinkCatalog): List<ParsedHero> {
        if (rawSection.isBlank()) return emptyList()
        val out = ArrayList<ParsedHero>()
        for (part in rawSection.split('-')) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val m = HERO_REGEX.matchEntire(trimmed) ?: continue
            val heroId = m.groupValues[1].toIntOrNull() ?: continue
            val mode = m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
            val petId = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
            val equipIds = m.groupValues[4]
                .takeIf { it.isNotEmpty() }
                ?.split('_')
                ?.mapNotNull { it.toIntOrNull() }
                ?: emptyList()
            val name = catalog.heroes[heroId.toString()] ?: "Hero#$heroId"
            val petName = petId?.let { catalog.pets[it.toString()] ?: "Pet#$it" }
            val equipNames = equipIds.map { id ->
                catalog.equipment[id.toString()]?.name ?: "Equipment#$id"
            }
            out.add(
                ParsedHero(
                    heroId = heroId,
                    name = name,
                    mode = mode,
                    petId = petId,
                    petName = petName,
                    equipmentIds = equipIds,
                    equipmentNames = equipNames,
                )
            )
        }
        return out
    }

    private fun parseUnitList(
        rawSection: String,
        isSpell: Boolean,
        catalog: ArmyLinkCatalog,
    ): List<ParsedUnit> {
        if (rawSection.isBlank()) return emptyList()
        val out = ArrayList<ParsedUnit>()
        for (part in rawSection.split('-')) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val m = UNIT_REGEX.matchEntire(trimmed) ?: continue
            val count = m.groupValues[1].toIntOrNull() ?: continue
            val unitId = m.groupValues[2].toIntOrNull() ?: continue
            if (count <= 0) continue
            val meta = if (isSpell) {
                catalog.spells[unitId.toString()]
            } else {
                catalog.troops[unitId.toString()]
            }
            val type = when {
                isSpell -> "Spell"
                meta?.type.equals("Siege", ignoreCase = true) -> "Siege"
                else -> "Troop"
            }
            out.add(
                ParsedUnit(
                    unitId = unitId,
                    name = meta?.name ?: "$type#$unitId",
                    count = count,
                    type = type,
                    housingSpace = meta?.housingSpace ?: 1,
                    isSuper = meta?.isSuper ?: false,
                    isFlying = meta?.isFlying ?: false,
                )
            )
        }
        return out
    }

    private data class ArmyClassification(
        val coreUnits: List<String>,
        val style: String,
        val archetypeKey: String,
    )

    private fun classifyArmy(
        troops: List<ParsedUnit>,
        spells: List<ParsedUnit>,
        sieges: List<ParsedUnit>,
        ccTroops: List<ParsedUnit>,
    ): ArmyClassification {
        val sortedMain = troops.sortedByDescending { it.count * it.housingSpace.coerceAtLeast(1) }
        val meaningful = sortedMain.filter { it.count * it.housingSpace >= 10 }
        val coreUnits = (meaningful.ifEmpty { sortedMain }).take(3).map { it.name }

        val unitCounts = HashMap<String, Int>()
        for (u in troops + sieges + ccTroops) {
            val k = u.name.lowercase()
            unitCounts[k] = (unitCounts[k] ?: 0) + u.count
        }
        val spellCounts = HashMap<String, Int>()
        for (s in spells) {
            val k = s.name.lowercase()
            spellCounts[k] = (spellCounts[k] ?: 0) + s.count
        }
        fun hasUnit(needle: String, minCount: Int = 1): Boolean =
            (unitCounts[needle.lowercase()] ?: 0) >= minCount
        fun hasSpell(needle: String, minCount: Int = 1): Boolean =
            (spellCounts[needle.lowercase()] ?: 0) >= minCount

        val totalMainSpace = troops.sumOf { it.count * it.housingSpace.coerceAtLeast(1) }
        val flyingSpace = troops.filter { it.isFlying }.sumOf { it.count * it.housingSpace.coerceAtLeast(1) }

        val archetypeKey = when {
            hasUnit("Sneaky Goblin", 15) || hasUnit("Goblin", 40) || hasUnit("Super Barbarian", 15) -> "farming"
            hasUnit("Root Rider", 2) -> "root_rider"
            hasUnit("Electro Dragon", 3) -> "electro_dragon"
            hasUnit("Super Archer", 2) && hasUnit("Battle Blimp", 1) && hasSpell("Invisibility", 3) -> "super_archer_blimp"
            hasUnit("Super Wizard", 2) && hasUnit("Battle Blimp", 1) && hasSpell("Invisibility", 3) -> "super_archer_blimp"
            (hasUnit("Miner", 5) || hasUnit("Super Miner", 2)) &&
                (hasUnit("Hog Rider", 5) || hasUnit("Super Hog Rider", 3)) -> "hybrid"
            hasUnit("Super Witch", 2) -> "super_witch"
            hasUnit("Super Bowler", 2) || hasUnit("Bowler", 6) -> "bowler"
            hasUnit("Dragon", 5) || hasUnit("Super Dragon", 3) || hasUnit("Dragon Rider", 3) -> "dragon"
            hasUnit("Lava Hound", 1) && hasUnit("Balloon", 12) -> "lava_loon"
            hasUnit("Yeti", 3) || hasUnit("Thrower", 3) -> "yeti_smash"
            hasUnit("Witch", 5) -> "witch"
            hasUnit("Valkyrie", 6) -> "valkyrie"
            hasUnit("Electro Titan", 2) -> "electro_titan"
            hasUnit("Healer", 4) -> "queen_charge"
            coreUnits.isNotEmpty() -> coreUnits.first().lowercase().replace(Regex("[^a-z0-9]+"), "_")
            else -> "general"
        }

        val style = when {
            archetypeKey == "farming" -> "farming"
            hasUnit("Battle Blimp", 1) && (hasSpell("Invisibility", 3) || hasSpell("Clone", 1)) -> "blimp"
            totalMainSpace > 0 && flyingSpace.toDouble() / totalMainSpace >= 0.58 -> "air"
            hasUnit("Healer", 4) && archetypeKey != "super_witch" -> "queen_charge"
            archetypeKey == "hybrid" -> "hybrid"
            archetypeKey in setOf("super_witch", "bowler", "yeti_smash", "electro_titan") -> "smash"
            archetypeKey in setOf("root_rider", "witch", "valkyrie") -> "spam"
            else -> "ground"
        }
        return ArmyClassification(coreUnits = coreUnits, style = style, archetypeKey = archetypeKey)
    }

    fun parseBaseLinkOrCode(raw: String): ParsedBaseRef? {
        val clean = unescapeHtmlEntities(raw)
        if (clean.isBlank()) return null
        CN_SHORT_REGEX.matchEntire(clean)?.let { m ->
            val kind = m.groupValues[2].uppercase()
            val th = m.groupValues[3].toIntOrNull() ?: 0
            val layoutType = m.groupValues[4].uppercase()
            return ParsedBaseRef(
                thLevel = th,
                village = if (kind == "BH") "builder" else "home",
                isWarBase = layoutType == "WB",
                region = "cn",
                layoutId = m.groupValues[1],
                copyUrl = null,
                cnShortCode = m.groupValues[1],
            )
        }
        if (!clean.contains("clashofclans.com", ignoreCase = true)) return null
        val params = extractQueryParams(clean)
        if (!params["action"].equals("openlayout", ignoreCase = true)) return null
        val rawId = params["id"].orEmpty()
        if (rawId.isBlank()) return null
        val idMatch = LAYOUT_ID_PREFIX_REGEX.find(rawId)
        val kind = idMatch?.groupValues?.getOrNull(1)?.uppercase() ?: "TH"
        val thLevel = idMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
        val layoutType = idMatch?.groupValues?.getOrNull(3)?.uppercase() ?: "HV"
        val isCn = params["platform"].equals("tencent", ignoreCase = true)
        return ParsedBaseRef(
            thLevel = thLevel,
            village = if (kind == "BH") "builder" else "home",
            isWarBase = layoutType == "WB",
            region = if (isCn) "cn" else "global",
            layoutId = rawId,
            copyUrl = clean,
            cnShortCode = if (isCn) rawId else null,
        )
    }
}
