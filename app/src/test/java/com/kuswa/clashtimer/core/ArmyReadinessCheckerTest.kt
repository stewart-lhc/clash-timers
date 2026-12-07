package com.kuswa.clashtimer.core

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmyReadinessCheckerTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun makePlayer(
        heroes: List<OnlineHero>,
        equipment: List<OnlineEquipment>,
        units: List<OnlineUnit>,
    ): OnlinePlayer {
        val raw = """
            {
              "tag": "#TEST123",
              "name": "Tester",
              "townHallLevel": 17,
              "expLevel": 220,
              "trophies": 5200,
              "bestTrophies": 5500,
              "warStars": 1200,
              "attackWins": 40,
              "defenseWins": 5,
              "donations": 1000,
              "donationsReceived": 800,
              "clanCapitalContributions": 100000
            }
        """.trimIndent()
        return json.decodeFromString<OnlinePlayer>(raw).copy(
            heroes = heroes,
            heroEquipment = equipment,
            units = units,
        )
    }

    @Test
    fun `returns UNKNOWN when player or army is null or empty`() {
        val parsed = ParsedArmy(
            troops = listOf(ParsedUnit(8, "Dragon", 10, "Troop", 20, isFlying = true)),
        )
        assertEquals(ReadinessLevel.UNKNOWN, ArmyReadinessChecker.evaluate(parsed, null).level)
        assertEquals(ReadinessLevel.UNKNOWN, ArmyReadinessChecker.evaluate(null, makePlayer(emptyList(), emptyList(), emptyList())).level)
        assertEquals(ReadinessLevel.UNKNOWN, ArmyReadinessChecker.evaluate(ParsedArmy(), makePlayer(emptyList(), emptyList(), emptyList())).level)
    }

    @Test
    fun `matches Lassi dot alias, Spell suffix alias, and Super Troop base unit`() {
        val army = ParsedArmy(
            heroes = listOf(
                ParsedHero(
                    heroId = 0,
                    name = "Barbarian King",
                    petId = 0,
                    petName = "Lassi",
                    equipmentNames = listOf("Giant Gauntlet", "Spiky Ball"),
                ),
            ),
            troops = listOf(
                ParsedUnit(27, "Super Archer", 6, "Troop", 12, isSuper = true),
            ),
            spells = listOf(
                ParsedUnit(1, "Healing", 2, "Spell", 2),
                ParsedUnit(2, "Rage", 2, "Spell", 2),
            ),
            sieges = listOf(
                ParsedUnit(52, "Battle Blimp", 1, "Siege", 1),
            ),
        )

        val player = makePlayer(
            heroes = listOf(
                OnlineHero("Barbarian King", level = 95, maxLevel = 100, village = "home"),
            ),
            equipment = listOf(
                OnlineEquipment("Giant Gauntlet", level = 27, maxLevel = 27, isEpic = true),
                OnlineEquipment("Spiky Ball", level = 27, maxLevel = 27, isEpic = true),
            ),
            units = listOf(
                OnlineUnit("L.A.S.S.I", level = 10, maxLevel = 15, category = "pet"),
                OnlineUnit("Archer", level = 12, maxLevel = 12, category = "troop"),
                OnlineUnit("Healing Spell", level = 10, maxLevel = 10, category = "spell"),
                OnlineUnit("Rage Spell", level = 6, maxLevel = 6, category = "spell"),
                OnlineUnit("Battle Blimp", level = 4, maxLevel = 4, category = "siege"),
            ),
        )

        val res = ArmyReadinessChecker.evaluate(army, player)
        assertEquals(ReadinessLevel.READY, res.level)
        assertEquals(8, res.readyCount)
        assertEquals(8, res.totalCount)
        assertTrue(res.missing.isEmpty())
    }

    @Test
    fun `classifies PARTIAL when missing 1 epic equipment of 8 checks and LOW when missing core troops`() {
        val army = ParsedArmy(
            heroes = listOf(
                ParsedHero(
                    heroId = 0,
                    name = "Barbarian King",
                    petName = "Lassi",
                    equipmentNames = listOf("Giant Gauntlet", "Spiky Ball"),
                ),
            ),
            troops = listOf(
                ParsedUnit(110, "Root Rider", 6, "Troop", 20),
                ParsedUnit(12, "Valkyrie", 8, "Troop", 8),
            ),
            spells = listOf(
                ParsedUnit(2, "Rage", 2, "Spell", 2),
                ParsedUnit(70, "Overgrowth", 1, "Spell", 2),
            ),
            sieges = listOf(
                ParsedUnit(75, "Siege Barracks", 1, "Siege", 1),
            ),
        )

        val partialPlayer = makePlayer(
            heroes = listOf(OnlineHero("Barbarian King", 90, 100, "home")),
            equipment = listOf(OnlineEquipment("Giant Gauntlet", 24, 27, true)),
            units = listOf(
                OnlineUnit("L.A.S.S.I", 10, 15, "pet"),
                OnlineUnit("Root Rider", 3, 3, "troop"),
                OnlineUnit("Valkyrie", 11, 11, "troop"),
                OnlineUnit("Rage Spell", 6, 6, "spell"),
                OnlineUnit("Overgrowth Spell", 4, 4, "spell"),
                OnlineUnit("Siege Barracks", 5, 5, "siege"),
            ),
        )
        val partial = ArmyReadinessChecker.evaluate(army, partialPlayer)
        assertEquals(ReadinessLevel.PARTIAL, partial.level)
        assertEquals(8, partial.readyCount)
        assertEquals(9, partial.totalCount)
        assertEquals(listOf("Spiky Ball"), partial.missing.map { it.name })

        val lowPlayer = makePlayer(
            heroes = listOf(OnlineHero("Barbarian King", 40, 100, "home")),
            equipment = emptyList(),
            units = listOf(OnlineUnit("Barbarian", 8, 12, "troop")),
        )
        val low = ArmyReadinessChecker.evaluate(army, lowPlayer)
        assertEquals(ReadinessLevel.LOW, low.level)
        assertEquals(1, low.readyCount)
        assertEquals(9, low.totalCount)
    }
}
