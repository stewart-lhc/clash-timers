package com.kuswa.clashtimer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
        val iconsDir = listOf(
            File("src/main/assets/icons"),
            File("app/src/main/assets/icons"),
        ).firstOrNull { it.isDirectory } ?: error("Could not locate assets/icons for test")

        val spells = listOf(
            "Lightning", "Healing", "Rage", "Jump", "Freeze", "Poison", "Earthquake",
            "Haste", "Clone", "Skeleton", "Bat", "Invisibility", "Recall",
            "Overgrowth", "Revive", "Ice Block", "Totem", "Angry Spell", "Heroic",
        )
        for (spell in spells) {
            val icon = catalog.iconFor(spell)
            assertNotNull("Missing icon for spell '$spell'", icon)
            assertTrue("Missing icon file $icon.webp for spell '$spell'", File(iconsDir, "$icon.webp").isFile)
        }
        assertEquals("26000153", catalog.iconFor("Heroic"))
        assertEquals("26000153", catalog.iconFor("Heroic Spell"))
        assertEquals("狂暴法术", catalog.displayName("Rage", zh = true))
        assertEquals("冰冻法术", catalog.displayName("Freeze", zh = true))
        assertEquals("图腾法术", catalog.displayName("Totem", zh = true))

        assertNotNull("Missing icon for Lassi", catalog.iconFor("Lassi"))
        assertEquals("莱希", catalog.displayName("Lassi", zh = true))

        assertNotNull("Missing icon for Hog Rider Doll", catalog.iconFor("Hog Rider Doll"))
        assertEquals("野猪骑士木偶", catalog.displayName("Hog Rider Doll", zh = true))

        val expectedSquads = mapOf(
            "Barch Squad" to "4000195",
            "Giant Wizard Squad" to "4000196",
            "Wall Breaker Squad" to "4000197",
            "Minion Squad" to "4000198",
            "Balloon Squad" to "4000199",
            "Golem Witch Squad" to "4000200",
            "Hog Rider Squad" to "4000201",
            "Miner Squad" to "4000202",
            "Healer Squad" to "4000203",
            "P.E.K.K.A Titan Squad" to "4000204",
            "Dragon Squad" to "4000205",
            "Baby Dragon Squad" to "4000206",
        )
        for ((squad, expectedIcon) in expectedSquads) {
            assertEquals("Wrong icon for squad '$squad'", expectedIcon, catalog.iconFor(squad))
            assertTrue("Missing icon file $expectedIcon.webp for squad '$squad'", File(iconsDir, "$expectedIcon.webp").isFile)
        }
        assertEquals("4000196", catalog.iconFor("Giant & Wizard Squad"))
        assertEquals("4000200", catalog.iconFor("Golem & Witch Squad"))
        assertEquals("4000204", catalog.iconFor("P.E.K.K.A & Electro Titan Squad"))
        assertEquals("4000205", catalog.iconFor("Dragons Squad"))
        assertEquals("飞龙小队", catalog.displayName("Dragon Squad", zh = true))
        assertEquals("女巫戈仑小队", catalog.displayName("Golem Witch Squad", zh = true))

        assertEquals("th_19", ArmyCatalog.townHallIcon(19))
        for (th in 1..19) {
            val iconName = ArmyCatalog.townHallIcon(th)
            assertEquals("th_$th", iconName)
            assertTrue("Missing Town Hall icon $iconName.webp", File(iconsDir, "$iconName.webp").isFile)
        }
    }
}
