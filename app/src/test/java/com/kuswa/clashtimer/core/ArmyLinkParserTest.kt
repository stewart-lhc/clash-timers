package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArmyLinkParserTest {

    private fun loadCatalog(): ArmyLinkCatalog {
        val candidates = listOf(
            File("src/main/assets/army_link_catalog.json"),
            File("app/src/main/assets/army_link_catalog.json"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not find army_link_catalog.json from ${File(".").absolutePath}")
        return ArmyLinkCatalog.fromJsonString(file.readText())
    }

    @Test
    fun `decodes colliding unit and spell IDs accurately across u s i d sections`() {
        val catalog = loadCatalog()
        // u: 5x0 (Barbarian), 3x2 (Goblin), 1x52 (Battle Blimp Siege)
        // s: 2x0 (Lightning), 2x2 (Rage)
        // i: 1x52 (Battle Blimp), 4x5 (Balloon)
        // d: 1x2 (Rage)
        val url = "https://link.clashofclans.com/en?action=CopyArmy&army=h0p1e10_14-1p3e15_39u5x0-3x2-1x52s2x0-2x2i1x52-4x5d1x2"
        val parsed = ArmyLinkParser.parse(url, catalog)
        assertNotNull(parsed)
        parsed!!

        assertEquals(2, parsed.heroes.size)
        assertEquals("Barbarian King", parsed.heroes[0].name)
        assertEquals("Mighty Yak", parsed.heroes[0].petName)
        assertEquals(listOf("Giant Gauntlet", "Spiky Ball"), parsed.heroes[0].equipmentNames)

        assertEquals("Archer Queen", parsed.heroes[1].name)
        assertEquals("Unicorn", parsed.heroes[1].petName)
        assertEquals(listOf("Frozen Arrow", "Magic Mirror"), parsed.heroes[1].equipmentNames)

        assertEquals(listOf("Barbarian", "Goblin"), parsed.troops.map { it.name })
        assertEquals(listOf("Battle Blimp"), parsed.sieges.map { it.name })
        assertEquals(listOf("Lightning", "Rage"), parsed.spells.map { it.name })
        assertEquals(listOf("Battle Blimp", "Balloon"), parsed.ccTroops.map { it.name })
        assertEquals(listOf("Rage"), parsed.ccSpells.map { it.name })
        assertEquals(8, parsed.housingSpace)
    }

    @Test
    fun `unescapes html amp entities and classifies farming vs root rider vs dragon`() {
        val catalog = loadCatalog()

        val rootRiderUrl = "https://link.clashofclans.com/en?action=CopyArmy&amp;army=h0e10_14u6x110-8x12-1x52s2x2-1x70-2x5"
        val rr = ArmyLinkParser.parse(rootRiderUrl, catalog)!!
        assertEquals("root_rider", rr.archetypeKey)
        assertEquals("spam", rr.style)

        val farmingUrl = "https://link.clashofclans.com/en?action=CopyArmy&#038;army=u80x55-8x28s4x3-3x11"
        val farm = ArmyLinkParser.parse(farmingUrl, catalog)!!
        assertEquals("farming", farm.archetypeKey)
        assertEquals("farming", farm.style)

        val blimpDragonUrl = "https://link.clashofclans.com/en?action=CopyArmy&army=u12x8-8x5-1x52s3x16-2x2"
        val blimp = ArmyLinkParser.parse(blimpDragonUrl, catalog)!!
        assertEquals("dragon", blimp.archetypeKey)
        assertEquals("blimp", blimp.style)

        val pureAirUrl = "https://link.clashofclans.com/en?action=CopyArmy&army=u12x8-8x5-1x62s4x2-3x5"
        val air = ArmyLinkParser.parse(pureAirUrl, catalog)!!
        assertEquals("dragon", air.archetypeKey)
        assertEquals("air", air.style)
    }

    @Test
    fun `parses cn short code, cn url, global url, and rejects invalid links`() {
        val shortCn = ArmyLinkParser.parseBaseLinkOrCode("TH18:WB:AAAALwAAAAH1234567890_ab")!!
        assertEquals("cn", shortCn.region)
        assertEquals(18, shortCn.thLevel)
        assertEquals("home", shortCn.village)
        assertTrue(shortCn.isWarBase)
        assertNull(shortCn.copyUrl)
        assertEquals("TH18:WB:AAAALwAAAAH1234567890_ab", shortCn.cnShortCode)

        val urlCn = ArmyLinkParser.parseBaseLinkOrCode("https://link.clashofclans.com/cn?action=OpenLayout&amp;id=TH17%3AHV%3AAAAAGAAAAAFabcdef1234&amp;platform=tencent")!!
        assertEquals("cn", urlCn.region)
        assertEquals(17, urlCn.thLevel)
        assertFalse(urlCn.isWarBase)
        assertNotNull(urlCn.copyUrl)
        assertEquals("TH17:HV:AAAAGAAAAAFabcdef1234", urlCn.cnShortCode)

        val urlGlobal = ArmyLinkParser.parseBaseLinkOrCode("https://link.clashofclans.com/en?action=OpenLayout&id=BH10%3ABB%3AAAAAWQAAAAJxyz")!!
        assertEquals("global", urlGlobal.region)
        assertEquals(10, urlGlobal.thLevel)
        assertEquals("builder", urlGlobal.village)
        assertNull(urlGlobal.cnShortCode)

        assertNull(ArmyLinkParser.parse("https://example.com/not-clash", catalog = loadCatalog()))
        assertNull(ArmyLinkParser.parseBaseLinkOrCode("https://example.com/?action=OpenLayout&id=TH17:WB:123"))
    }
}
