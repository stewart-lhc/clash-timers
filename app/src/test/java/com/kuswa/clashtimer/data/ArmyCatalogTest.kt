package com.kuswa.clashtimer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class ArmyCatalogTest {

    private fun loadCatalogFromAssets(): ArmyCatalog {
        val candidates = listOf(
            File("src/main/assets/online_catalog.json"),
            File("app/src/main/assets/online_catalog.json"),
        )
        val assetFile = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate online_catalog.json for test")
        return ArmyCatalog.fromEntries(ArmyCatalog.parseJson(assetFile.readText()))
    }

    @Test
    fun resolvesAllCopyArmySpellsPetsEquipmentAndSquads() {
        val catalog = loadCatalogFromAssets()

        val spells = listOf(
            "Lightning", "Healing", "Rage", "Jump", "Freeze", "Poison", "Earthquake",
            "Haste", "Clone", "Skeleton", "Bat", "Invisibility", "Recall",
            "Overgrowth", "Revive", "Ice Block", "Totem", "Angry Spell", "Heroic",
        )
        for (spell in spells) {
            assertNotNull("Missing icon for spell '$spell'", catalog.iconFor(spell))
        }
        assertEquals("狂暴法术", catalog.displayName("Rage", zh = true))
        assertEquals("冰冻法术", catalog.displayName("Freeze", zh = true))
        assertEquals("图腾法术", catalog.displayName("Totem", zh = true))

        assertNotNull("Missing icon for Lassi", catalog.iconFor("Lassi"))
        assertEquals("莱希", catalog.displayName("Lassi", zh = true))

        assertNotNull("Missing icon for Hog Rider Doll", catalog.iconFor("Hog Rider Doll"))
        assertEquals("野猪骑士木偶", catalog.displayName("Hog Rider Doll", zh = true))

        val squads = listOf(
            "Wall Breaker Squad",
            "Minion Squad",
            "Balloon Squad",
            "Golem Witch Squad",
            "Hog Rider Squad",
            "Miner Squad",
            "Healer Squad",
            "P.E.K.K.A Titan Squad",
            "Dragon Squad",
            "Baby Dragon Squad",
        )
        for (squad in squads) {
            assertNotNull("Missing icon for squad '$squad'", catalog.iconFor(squad))
        }
        assertEquals("飞龙小队", catalog.displayName("Dragon Squad", zh = true))
        assertEquals("石巫小队", catalog.displayName("Golem Witch Squad", zh = true))
    }
}
