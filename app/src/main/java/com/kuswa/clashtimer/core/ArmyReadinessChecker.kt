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
    val underleveled: List<MissingRequirement> = emptyList(),
    val matchedActiveSuperTroops: List<String> = emptyList(),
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

    fun evaluate(army: ParsedArmy?, player: OnlinePlayer?): ArmyReadiness =
        evaluate(army, player, catalog = null)

    fun evaluate(army: ParsedArmy?, player: OnlinePlayer?, catalog: GameCatalog?): ArmyReadiness {
        if (army == null || player == null) {
            return ArmyReadiness(ReadinessLevel.UNKNOWN, 0, 0, emptyList())
        }
        val th = player.townHallLevel.coerceAtLeast(1)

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

        val activeSuperKeys = player.activeSuperTroops.map { normalizeKey(it) }.toSet()
        val matchedSupers = ArrayList<String>()
        val missing = ArrayList<MissingRequirement>()
        val underleveled = ArrayList<MissingRequirement>()
        var total = 0
        var ready = 0
        val seenKeys = HashSet<String>()

        fun recordCheck(
            uniqueKey: String,
            displayName: String,
            category: String,
            satisfied: Boolean,
            ownedLevel: Int = 0,
            thCapLevel: Int = 0,
        ) {
            if (!seenKeys.add(uniqueKey)) return
            total += 1
            if (satisfied) {
                ready += 1
                if (thCapLevel > 0 && ownedLevel > 0 && thCapLevel - ownedLevel >= 3) {
                    underleveled.add(
                        MissingRequirement(
                            name = "$displayName (Lv.$ownedLevel/$thCapLevel)",
                            category = category,
                            reason = "underleveled",
                        )
                    )
                }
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
            val ownedH = ownedHeroes[heroKey]
            val cap = catalog?.itemByName(hero.name)?.second?.maxLevelForTh(th) ?: 0
            recordCheck("hero:$heroKey", hero.name, "hero", ownedH != null, ownedH?.level ?: 0, cap)

            val petName = hero.petName
            if (!petName.isNullOrBlank()) {
                val petKey = normalizeKey(petName)
                val ownedP = ownedPets[petKey]
                val pCap = catalog?.itemByName(petName)?.second?.maxLevelForTh(th) ?: 0
                recordCheck("pet:$petKey", petName, "pet", ownedP != null, ownedP?.level ?: 0, pCap)
            }

            for (eqName in hero.equipmentNames) {
                val eqKey = normalizeKey(eqName)
                val ownedEq = ownedEquipment[eqKey]
                recordCheck("equip:$eqKey", eqName, "equipment", ownedEq != null)
            }
        }

        for (troop in army.troops) {
            val tKey = normalizeKey(troop.name)
            if (troop.isSuper && tKey in activeSuperKeys) {
                matchedSupers += troop.name
            }
            val direct = ownedTroopsAndSieges[tKey]
            val baseUnit = SUPER_BASE_ALIASES[tKey]?.let { ownedTroopsAndSieges[it] }
            val unitObj = direct ?: baseUnit
            val lookupName = baseUnit?.name ?: troop.name
            val tCap = catalog?.itemByName(lookupName)?.second?.maxLevelForTh(th) ?: 0
            recordCheck("troop:$tKey", troop.name, "troop", unitObj != null, unitObj?.level ?: 0, tCap)
        }

        for (siege in army.sieges) {
            val sKey = normalizeKey(siege.name)
            val ownedS = ownedTroopsAndSieges[sKey]
            val sCap = catalog?.itemByName(siege.name)?.second?.maxLevelForTh(th) ?: 0
            recordCheck("siege:$sKey", siege.name, "siege", ownedS != null, ownedS?.level ?: 0, sCap)
        }

        for (spell in army.spells) {
            val spKey = normalizeKey(spell.name, isSpell = true)
            val ownedSp = ownedSpells[spKey]
            val spCap = catalog?.itemByName(ownedSp?.name ?: "${spell.name} Spell")?.second?.maxLevelForTh(th) ?: 0
            recordCheck("spell:$spKey", spell.name, "spell", ownedSp != null, ownedSp?.level ?: 0, spCap)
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
            underleveled = underleveled,
            matchedActiveSuperTroops = matchedSupers.distinct(),
        )
    }

    /**
     * Offline / CN-server readiness check synthesized directly from [VillageExport] + [GameCatalog].
     */
    fun evaluateOffline(
        army: ParsedArmy?,
        export: VillageExport?,
        catalog: GameCatalog,
    ): ArmyReadiness {
        if (army == null || export == null || export.inventory.isEmpty()) {
            return ArmyReadiness(ReadinessLevel.UNKNOWN, 0, 0, emptyList())
        }
        val th = (export.townHallLevel ?: 1).coerceAtLeast(1)
        val heroes = mutableListOf<OnlineHero>()
        val units = mutableListOf<OnlineUnit>()
        for (entry in export.inventory) {
            if (entry.village != "home" || entry.level <= 0) continue
            val itemMeta = catalog.item(entry.dataId) ?: continue
            val maxLvl = itemMeta.maxLevelForTh(th).coerceAtLeast(entry.level)
            when (entry.kind) {
                ItemKind.HERO -> heroes += OnlineHero(itemMeta.name, entry.level, maxLvl, "home")
                ItemKind.PET -> units += OnlineUnit(itemMeta.name, entry.level, maxLvl, "pet")
                ItemKind.SPELL -> units += OnlineUnit(itemMeta.name, entry.level, maxLvl, "spell")
                ItemKind.SIEGE_MACHINE -> units += OnlineUnit(itemMeta.name, entry.level, maxLvl, "siege")
                ItemKind.TROOP -> units += OnlineUnit(itemMeta.name, entry.level, maxLvl, "troop")
                else -> Unit
            }
        }
        val equip = export.equipment.mapNotNull { eq ->
            val meta = catalog.equipment(eq.dataId) ?: return@mapNotNull null
            OnlineEquipment(meta.name, eq.level, meta.maxLevel, meta.isEpic)
        }
        val synthetic = OnlinePlayer(
            tag = export.tag,
            name = export.playerName ?: "",
            townHallLevel = th,
            heroes = heroes,
            heroEquipment = equip,
            units = units,
        )
        return evaluate(army, synthetic, catalog)
    }
}
