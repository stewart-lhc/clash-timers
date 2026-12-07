package com.kuswa.clashtimer.core

enum class ReadinessLevel {
    READY,
    PARTIAL,
    LOW,
    UNKNOWN,
}

data class MissingRequirement(
    val name: String,
    val category: String,
    val reason: String,
)

data class ArmyReadiness(
    val level: ReadinessLevel,
    val readyCount: Int,
    val totalCount: Int,
    val missing: List<MissingRequirement>,
) {
    val readinessPct: Int
        get() = if (totalCount > 0) (readyCount * 100 / totalCount) else 0
}

object ArmyReadinessChecker {
    private val PUNCT_REGEX = Regex("[^a-z0-9]")

    private val SUPER_BASE_ALIASES = mapOf(
        "superbarbarian" to "barbarian",
        "superarcher" to "archer",
        "sneakygoblin" to "goblin",
        "superwallbreaker" to "wallbreaker",
        "supergiant" to "giant",
        "rocketballoon" to "balloon",
        "superwizard" to "wizard",
        "superdragon" to "dragon",
        "infernodragon" to "babydragon",
        "superminion" to "minion",
        "supervalkyrie" to "valkyrie",
        "superwitch" to "witch",
        "icehound" to "lavahound",
        "superbowler" to "bowler",
        "superminer" to "miner",
        "superhogrider" to "hogrider",
        "superyeti" to "yeti",
    )

    private val PET_ALIASES = mapOf(
        "lassi" to "lassi",
    )

    internal fun normalizeKey(raw: String, isSpell: Boolean = false): String {
        var cleaned = raw.trim().lowercase()
        if (isSpell && cleaned.endsWith(" spell")) {
            cleaned = cleaned.removeSuffix(" spell")
        }
        val compact = PUNCT_REGEX.replace(cleaned, "")
        return PET_ALIASES[compact] ?: compact
    }

    fun evaluate(army: ParsedArmy?, player: OnlinePlayer?): ArmyReadiness {
        if (army == null || player == null) {
            return ArmyReadiness(ReadinessLevel.UNKNOWN, 0, 0, emptyList())
        }

        val ownedHeroes = HashMap<String, OnlineHero>()
        for (h in player.heroes) {
            if (h.village != "builderBase" && h.level > 0) {
                ownedHeroes[normalizeKey(h.name)] = h
            }
        }

        val ownedEquipment = HashMap<String, OnlineEquipment>()
        for (eq in player.heroEquipment) {
            if (eq.level > 0) {
                ownedEquipment[normalizeKey(eq.name)] = eq
            }
        }
        for (h in player.heroes) {
            for (eq in h.equipment) {
                if (eq.level > 0) {
                    ownedEquipment.putIfAbsent(normalizeKey(eq.name), eq)
                }
            }
        }

        val ownedTroopsAndSieges = HashMap<String, OnlineUnit>()
        val ownedPets = HashMap<String, OnlineUnit>()
        val ownedSpells = HashMap<String, OnlineUnit>()
        for (u in player.units) {
            if (u.level <= 0) continue
            when (u.category) {
                "pet" -> ownedPets[normalizeKey(u.name)] = u
                "spell" -> ownedSpells[normalizeKey(u.name, isSpell = true)] = u
                "troop", "siege" -> ownedTroopsAndSieges[normalizeKey(u.name)] = u
            }
        }

        val missing = ArrayList<MissingRequirement>()
        var total = 0
        var ready = 0
        val seenKeys = HashSet<String>()

        fun recordCheck(uniqueKey: String, displayName: String, category: String, satisfied: Boolean) {
            if (!seenKeys.add(uniqueKey)) return
            total += 1
            if (satisfied) {
                ready += 1
            } else {
                missing.add(
                    MissingRequirement(
                        name = displayName,
                        category = category,
                        reason = "not_unlocked",
                    )
                )
            }
        }

        for (hero in army.heroes) {
            val heroKey = normalizeKey(hero.name)
            val heroOwned = ownedHeroes.containsKey(heroKey)
            recordCheck("hero:$heroKey", hero.name, "hero", heroOwned)

            val petName = hero.petName
            if (!petName.isNullOrBlank()) {
                val petKey = normalizeKey(petName)
                recordCheck("pet:$petKey", petName, "pet", ownedPets.containsKey(petKey))
            }

            for (eqName in hero.equipmentNames) {
                val eqKey = normalizeKey(eqName)
                recordCheck("equip:$eqKey", eqName, "equipment", ownedEquipment.containsKey(eqKey))
            }
        }

        for (troop in army.troops) {
            val tKey = normalizeKey(troop.name)
            val satisfied = ownedTroopsAndSieges.containsKey(tKey) ||
                (troop.isSuper && SUPER_BASE_ALIASES[tKey]?.let { ownedTroopsAndSieges.containsKey(it) } == true) ||
                SUPER_BASE_ALIASES[tKey]?.let { ownedTroopsAndSieges.containsKey(it) } == true
            recordCheck("troop:$tKey", troop.name, "troop", satisfied)
        }

        for (siege in army.sieges) {
            val sKey = normalizeKey(siege.name)
            recordCheck("siege:$sKey", siege.name, "siege", ownedTroopsAndSieges.containsKey(sKey))
        }

        for (spell in army.spells) {
            val spKey = normalizeKey(spell.name, isSpell = true)
            recordCheck("spell:$spKey", spell.name, "spell", ownedSpells.containsKey(spKey))
        }

        if (total == 0) {
            return ArmyReadiness(ReadinessLevel.UNKNOWN, 0, 0, emptyList())
        }

        val pct = ready * 100 / total
        val level = when {
            missing.isEmpty() -> ReadinessLevel.READY
            pct >= 75 -> ReadinessLevel.PARTIAL
            else -> ReadinessLevel.LOW
        }
        return ArmyReadiness(
            level = level,
            readyCount = ready,
            totalCount = total,
            missing = missing,
        )
    }
}
