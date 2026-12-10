package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCardModelsTest {

    private fun samplePlayer(
        th: Int = 16,
        trophies: Int = 4600,
        warStars: Int = 600,
        donations: Int = 300,
        overallPct: Int = 72,
        heroPct: Int = 80,
    ): OnlinePlayer = OnlinePlayer(
        tag = "#P8V2Q9J",
        name = "ChiefTester",
        townHallLevel = th,
        trophies = trophies,
        warStars = warStars,
        donations = donations,
        maxing = MaxingSummary(
            overall = MaxingCategoryStat(72, 100, 18, 25, overallPct),
            heroes = MaxingCategoryStat(heroPct, 100, 2, 4, heroPct),
            equipment = MaxingCategoryStat(60, 100, 4, 10, 60),
            homeTroops = MaxingCategoryStat(75, 100, 10, 15, 75),
        ),
    )

    @Test
    fun maskTag_hidesWhenRequested() {
        assertEquals("#P8V2Q9J", maskTag("#P8V2Q9J", hideTag = false))
        assertEquals("#••••••", maskTag("#P8V2Q9J", hideTag = true))
    }

    @Test
    fun chiefPersona_evaluatesDistinctArchetypes() {
        val maxing = ChiefPersonaEvaluator.evaluate(samplePlayer(overallPct = 95), null, zh = true)
        assertEquals("满本强迫症", maxing.title)

        val legend = ChiefPersonaEvaluator.evaluate(samplePlayer(trophies = 5400, overallPct = 70), null, zh = false)
        assertEquals("Legend Veteran", legend.title)

        val donor = ChiefPersonaEvaluator.evaluate(samplePlayer(donations = 4200, overallPct = 70), null, zh = true)
        assertEquals("捐兵慈善家", donor.title)

        val war = ChiefPersonaEvaluator.evaluate(samplePlayer(warStars = 1500, overallPct = 70), null, zh = false)
        assertEquals("War Carry", war.title)

        val rusher = ChiefPersonaEvaluator.evaluate(samplePlayer(th = 15, overallPct = 42, heroPct = 45), null, zh = true)
        assertEquals("极速冲本党", rusher.title)
    }

    @Test
    fun buildVillageResume_worksWithoutProgressReport() {
        val card = ShareCardBuilder.buildVillageResume(
            player = samplePlayer(),
            progress = null,
            cosmeticsText = "12 skins",
            heroes = listOf(
                ShareHeroEntry("Barbarian King", 95, 95, "28000000"),
                ShareHeroEntry("Archer Queen", 90, 95, "28000001"),
            ),
            zh = false,
            hideTag = true,
            isVerified = true,
            dateText = "2026-12-09",
        )
        assertEquals(ShareCardType.VILLAGE_RESUME, card.type)
        assertTrue(card.hideTag)
        assertTrue(card.isVerified)
        assertEquals(72, card.overallPct)
        assertEquals(2, card.heroes.size)
        assertTrue(card.categories.isNotEmpty())
        assertEquals("2026-12-09", card.dateText)
    }

    @Test
    fun buildWarReminder_capsListsAndPreservesTotals() {
        val unattacked = (1..18).map { idx ->
            OnlineWarMember("#M$idx", "Member$idx", townHallLevel = 16, mapPosition = idx, attacksUsed = 0, attacksTotal = 2)
        }
        val enemies = (1..16).map { idx ->
            OnlineWarEnemyBase("#E$idx", "Enemy$idx", townHallLevel = 16, mapPosition = idx, bestStars = if (idx <= 2) 3 else 2, bestDestruction = 88.0)
        }
        val war = OnlineWarSnapshot(
            warType = "regular",
            state = "inWar",
            teamSize = 20,
            clanName = "Alpha",
            opponentName = "Beta",
            unattackedMembers = unattacked,
            opponentMembers = enemies,
        )
        val card = ShareCardBuilder.buildWarReminder(war, null, null, "2h 10m", zh = true, dateText = "2026-12-09")
        assertEquals(ShareCardType.WAR_REMINDER, card.type)
        assertEquals(18, card.totalUnattackedCount)
        assertEquals(14, card.unattackedMembers.size)
        assertEquals(14, card.totalUnTripledCount) // 16 minus 2 tripled
        assertEquals(12, card.unTripledTargets.size)
    }

    @Test
    fun buildCwlSummary_capsBonusAndMapsStandings() {
        val standings = (1..8).map { i ->
            OnlineCwlStanding("#C$i", "Clan$i", stars = 100 - i, destruction = 2000.0, warsWon = 7 - i / 2, isOurClan = i == 3)
        }
        val bonuses = (1..15).map { i ->
            OnlineCwlMemberStat("#P$i", "Player$i", townHallLevel = 17, stars = 21 - i, attacksUsed = 7, attacksPossible = 7)
        }
        val card = ShareCardBuilder.buildCwlSummary(
            season = "2026-12",
            warLeagueName = "Crystal League I",
            clanName = "Clan3",
            clanBadgeUrl = null,
            standings = standings,
            bonusCandidates = bonuses,
            promoCount = 2,
            demoCount = 2,
            minBonuses = 4,
            dateText = "2026-12-09",
        )
        assertEquals(ShareCardType.CWL_SUMMARY, card.type)
        assertEquals(8, card.standings.size)
        assertTrue(card.standings[2].isOurClan)
        assertEquals(10, card.bonusCandidates.size)
        assertEquals(4, card.minBonuses)
    }

    @Test
    fun buildLegendAndLibraryCards_mapFieldsCleanly() {
        val legend = ShareCardBuilder.buildLegendDay(
            playerName = "LegendAce",
            playerTag = "#TAG1",
            townHallLevel = 17,
            leagueIconUrl = null,
            today = InsightsLegendDay("2026-12-09", attackTrophies = 280, defenseTrophies = 210, netTrophies = 70, trophies = 5620, attackCount = 7, defenseCount = 6),
            season = InsightsLegendSeason(avgOffense = 84.5, avgDefense = 71.2, attackTriples = 42),
            hideTag = false,
            isVerified = true,
            dateText = "2026-12-09",
        )
        assertEquals(70, legend.netTrophies)
        assertEquals(84.5, legend.seasonAvgOffense!!, 0.01)
        assertTrue(legend.isVerified)
        assertFalse(
            ShareCardBuilder.buildLegendDay(
                playerName = "LegendAce",
                playerTag = "#TAG1",
                townHallLevel = 17,
                leagueIconUrl = null,
                today = InsightsLegendDay("2026-12-09", trophies = 5600),
                season = null,
            ).isVerified,
        )

        val base = BaseLayoutItem(
            id = "b1",
            thLevel = 17,
            titleEn = "Anti-3 War Base",
            copyUrl = "https://link.clashofclans.com/en?action=OpenLayout&id=TH17",
            qualityTier = "pro",
        )
        val baseCard = ShareCardBuilder.buildBaseShareCard(base, zh = false, categoryLabel = "War Anti-3", dateText = "2026-12-09")
        assertTrue(baseCard.isBase)
        assertFalse(baseCard.copyUrl.isNullOrBlank())

        val army = ArmyCompItem(
            id = "a1",
            thLevel = 17,
            titleZh = "根骑女武神",
            housingSpace = 320,
            copyUrl = "https://link.clashofclans.com/en?action=OpenArmy",
        )
        val armyCard = ShareCardBuilder.buildArmyShareCard(
            army = army,
            zh = true,
            styleLabel = "地面流",
            units = listOf(LibraryShareUnit("Root Rider", "1000060", 8, "troop")),
            readiness = ArmyReadiness(ReadinessLevel.READY, 6, 6, emptyList()),
            dateText = "2026-12-09",
        )
        assertFalse(armyCard.isBase)
        assertTrue(armyCard.readinessLabel!!.contains("100%"))
    }

    @Test
    fun extraWarClansAndClanWarResponse_serializeRoundTrip() {
        val settings = AppSettings(
            extraWarClans = listOf(
                PinnedWarClan(tag = "#2PP", name = "CWL Sister Clan"),
                PinnedWarClan(tag = "#9QL"),
            ),
        )
        val decodedSettings = AppSettings.decode(settings.encode())
        assertEquals(2, decodedSettings.extraWarClans.size)
        assertEquals("#2PP", decodedSettings.extraWarClans[0].tag)
        assertEquals("CWL Sister Clan", decodedSettings.extraWarClans[0].name)

        val rawJson = """{"fetchedAt":1796800000,"war":{"warType":"cwl","state":"inWar","cwlRound":3,"clanName":"Sister"}}"""
        val warRes = AppState.JSON.decodeFromString(ClanWarResponse.serializer(), rawJson)
        assertEquals(1796800000L, warRes.fetchedAt)
        assertTrue(warRes.war.isCwl)
        assertEquals(3, warRes.war.cwlRound)
        assertEquals("Sister", warRes.war.clanName)
        assertEquals(null, warRes.war.cwlPlayerStats)

        val detailedJson = """{
            "fetchedAt": 1796800100,
            "war": {
                "warType": "cwl",
                "state": "warEnded",
                "cwlRound": 7,
                "clanName": "Sister",
                "cwlPlayerStats": {
                    "tag": "#R0PYUPCUG",
                    "name": "ChiefMe",
                    "townHallLevel": 17,
                    "rankInClan": 2,
                    "rosterSize": 15,
                    "stars": 19,
                    "destruction": 672.5,
                    "avgStars": 2.71,
                    "avgDestruction": 96.1,
                    "attacksUsed": 7,
                    "attacksPossible": 7,
                    "triples": 5,
                    "twoStars": 2,
                    "oneStars": 0,
                    "zeroStars": 0,
                    "defensesTaken": 7,
                    "defenseStarsConceded": 14,
                    "avgDefenseDestruction": 82.4,
                    "rounds": [{
                        "round": 1,
                        "state": "warEnded",
                        "opponentName": "Rivals",
                        "mapPosition": 2,
                        "attacked": true,
                        "stars": 3,
                        "destruction": 100.0,
                        "defenderName": "Opp2",
                        "defenderTownHall": 17,
                        "defenderMapPosition": 2,
                        "defenseStars": 2,
                        "defenseDestruction": 81.0
                    }]
                }
            }
        }"""
        val detailedRes = AppState.JSON.decodeFromString(ClanWarResponse.serializer(), detailedJson)
        val ps = detailedRes.war.cwlPlayerStats!!
        assertEquals("#R0PYUPCUG", ps.tag)
        assertEquals(2, ps.rankInClan)
        assertEquals(19, ps.stars)
        assertEquals(5, ps.triples)
        assertEquals(1, ps.rounds.size)
        assertEquals("Opp2", ps.rounds[0].defenderName)
    }

    @Test
    fun verifiedTagNormalization_handlesHashCaseAndAmbiguousZero() {
        assertEquals("#P8V2Q0J", normalizePlayerTagKey("p8v2qoj"))
        assertEquals("#P8V2Q0J", normalizePlayerTagKey(" #P8V2Q0J "))
        assertEquals(null, normalizePlayerTagKey("  #  "))

        val verified = setOf("#P8V2Q0J")
        assertTrue(verified.containsVerifiedTag("p8v2qoj"))
        assertTrue(verified.containsVerifiedTag("#P8V2Q0J"))
        assertFalse(verified.containsVerifiedTag("#OTHER1"))
        assertFalse(verified.containsVerifiedTag(null))
    }
}
