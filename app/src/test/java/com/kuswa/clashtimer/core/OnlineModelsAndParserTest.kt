package com.kuswa.clashtimer.core

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineModelsAndParserTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `decodes worker bundle response with heroes equipment war and raid`() {
        val raw = """
            {
              "fetchedAt": 1764672000,
              "player": {
                "tag": "#R0PYUPCUG",
                "name": "DarkKnight",
                "townHallLevel": 17,
                "builderHallLevel": 10,
                "expLevel": 245,
                "trophies": 5420,
                "bestTrophies": 5890,
                "warStars": 1820,
                "warPreference": "in",
                "donations": 4200,
                "donationsReceived": 3100,
                "clanCapitalContributions": 2100000,
                "leagueName": "Legend League",
                "leagueIconUrl": "https://api-assets.clashofclans.com/leagues/legend.png",
                "legendRank": 12450,
                "clan": {
                  "tag": "#2PP",
                  "name": "DragonSlayers",
                  "level": 24,
                  "role": "coLeader",
                  "warWinStreak": 7,
                  "warLeague": "Champion League III"
                },
                "heroes": [
                  {
                    "name": "Barbarian King",
                    "level": 95,
                    "maxLevel": 100,
                    "village": "home",
                    "equipment": [
                      { "name": "Giant Gauntlet", "level": 27, "maxLevel": 27, "isEpic": true },
                      { "name": "Rage Vial", "level": 18, "maxLevel": 18, "isEpic": false }
                    ]
                  }
                ],
                "heroEquipment": [
                  { "name": "Giant Gauntlet", "level": 27, "maxLevel": 27, "isEpic": true },
                  { "name": "Rage Vial", "level": 18, "maxLevel": 18, "isEpic": false }
                ],
                "units": [
                  { "name": "Root Rider", "level": 3, "maxLevel": 3, "category": "troop" }
                ],
                "maxing": {
                  "overall": { "currentLevels": 143, "maxLevels": 148, "maxedCount": 3, "totalCount": 4, "pct": 97 },
                  "heroes": { "currentLevels": 95, "maxLevels": 100, "maxedCount": 0, "totalCount": 1, "pct": 95 },
                  "equipment": { "currentLevels": 45, "maxLevels": 45, "maxedCount": 2, "totalCount": 2, "pct": 100 }
                }
              },
              "war": {
                "warType": "cwl",
                "state": "inWar",
                "cwlRound": 3,
                "teamSize": 15,
                "attacksPerMember": 1,
                "startTime": 1764650000,
                "endTime": 1764736400,
                "clanName": "DragonSlayers",
                "clanStars": 31,
                "opponentName": "NightWatch",
                "opponentStars": 29,
                "playerInWar": true,
                "playerAttacksUsed": 0,
                "playerAttacksTotal": 1,
                "unattackedMembers": [
                  { "tag": "#R0PYUPCUG", "name": "DarkKnight", "townHallLevel": 17, "mapPosition": 2, "attacksUsed": 0, "attacksTotal": 1 }
                ]
              },
              "raid": {
                "state": "ongoing",
                "endTime": 1764800000,
                "capitalTotalLoot": 850000,
                "raidsCompleted": 8,
                "enemyDistrictsDestroyed": 34,
                "offensiveReward": 180,
                "defensiveReward": 240,
                "playerAttacksUsed": 2,
                "playerAttacksTotal": 6,
                "playerLooted": 18500
              }
            }
        """.trimIndent()

        val snap = json.decodeFromString(OnlineAccountSnapshot.serializer(), raw)
        assertEquals("DarkKnight", snap.player.name)
        assertEquals("DragonSlayers", snap.player.clan?.name)
        assertEquals("副首领", snap.player.clan?.roleLabel(zh = true))
        assertTrue(snap.war.isCwl)
        assertEquals(1, snap.warRemainingAttacks)
        assertTrue(snap.isWarActionNeeded(1764672000L))
        assertEquals(4, snap.raidRemainingAttacks)
        assertTrue(snap.isRaidActionNeeded(1764672000L))
        assertEquals(1320, snap.raid.estimatedMedals)
        assertEquals(97, snap.player.maxing.overall.pct)
    }

    @Test
    fun `raid snapshot respects 5-attack limit without bonus and scales estimated medals`() {
        val ongoingFiveOfFive = """
            {
              "fetchedAt": 1764672000,
              "player": { "tag": "#R0PYUPCUG", "name": "DarkKnight" },
              "raid": {
                "state": "ongoing",
                "endTime": 1764800000,
                "offensiveReward": 180,
                "defensiveReward": 240,
                "playerAttacksUsed": 5,
                "playerAttacksTotal": 5,
                "playerAttackLimit": 5,
                "playerBonusAttackLimit": 0
              }
            }
        """.trimIndent()

        val snap5 = json.decodeFromString(OnlineAccountSnapshot.serializer(), ongoingFiveOfFive)
        assertEquals(0, snap5.raidRemainingAttacks)
        assertFalse(snap5.isRaidActionNeeded(1764672000L))
        assertEquals(5, snap5.raid.playerAttackLimit)
        assertEquals(0, snap5.raid.playerBonusAttackLimit)
        assertEquals(180 * 5 + 240, snap5.raid.estimatedMedals)

        val endedThreeOfFive = OnlineRaidSnapshot(
            state = "ended",
            offensiveReward = 180,
            defensiveReward = 240,
            playerAttacksUsed = 3,
            playerAttacksTotal = 5,
        )
        assertEquals(180 * 3 + 240, endedThreeOfFive.estimatedMedals)

        val endedZero = OnlineRaidSnapshot(
            state = "ended",
            offensiveReward = 180,
            defensiveReward = 240,
            playerAttacksUsed = 0,
            playerAttacksTotal = 0,
        )
        assertEquals(0, endedZero.estimatedMedals)
    }

    @Test
    fun `displayLabel prefers manual name then online real name then numbered village`() {
        val online = OnlineAccountSnapshot(
            fetchedAt = 1000L,
            player = OnlinePlayer(tag = "#AAA", name = "SkyWalker"),
        )
        val accounts = Accounts(
            byTag = mapOf(
                "#AAA" to AppState(exportJson = SampleExports.text("export_1.json"), online = online),
                "#BBB" to AppState(exportJson = SampleExports.text("alt_export_1.json")),
            ),
            current = "#AAA",
        )
        assertEquals("SkyWalker", accounts.displayLabel("#AAA", "Chief", ChineseCoreStrings))
        assertEquals("村庄 2", accounts.displayLabel("#BBB", "Chief", ChineseCoreStrings))

        val renamed = accounts.withDisplayName("#AAA", "MyAlias")
        assertEquals("MyAlias", renamed.displayLabel("#AAA", "Chief", ChineseCoreStrings))
        assertEquals("SkyWalker", renamed.onlineNameFor("#AAA"))

        val reverted = renamed.withDisplayName("#AAA", "")
        assertEquals("SkyWalker", reverted.displayLabel("#AAA", "Chief", ChineseCoreStrings))
    }

    @Test
    fun `SyncLogic preserves online snapshot across fresh clipboard sync`() {
        val online = OnlineAccountSnapshot(
            fetchedAt = 1764672000L,
            player = OnlinePlayer(tag = "#R0PYUPCUG", name = "DarkKnight"),
        )
        val old = AppState(
            exportJson = SampleExports.text("export_1.json"),
            online = online,
            onlineSyncError = "stale error",
        )
        val outcome = SyncLogic.apply(old, SampleExports.text("export_2.json"))
        assertTrue(outcome is SyncLogic.Outcome.Synced)
        assertEquals("DarkKnight", outcome.state.online?.player?.name)
        assertEquals("stale error", outcome.state.onlineSyncError)
    }

    @Test
    fun `online catalog parses icons and zh names cleanly`() {
        val raw = java.io.File("src/main/assets/online_catalog.json").readText(Charsets.UTF_8)
        val parsed = com.kuswa.clashtimer.data.ArmyCatalog.parseJson(raw)
        assertEquals("90000010", parsed["giant gauntlet"]?.icon)
        assertEquals("巨型手套", parsed["giant gauntlet"]?.zh)
        assertEquals("28000000", parsed["barbarian king"]?.icon)
        assertEquals("野蛮人之王", parsed["barbarian king"]?.zh)
        assertEquals("4000196", parsed["giant wizard squad"]?.icon)
        assertEquals("th_17", com.kuswa.clashtimer.data.ArmyCatalog.townHallIcon(17))
        assertEquals("th_19", com.kuswa.clashtimer.data.ArmyCatalog.townHallIcon(19))
    }

    @Test
    fun `decodes leagueTierId, isLegendRanked, and expanded rankedHistory fields`() {
        val electro = json.decodeFromString(
            OnlinePlayer.serializer(),
            """{"tag":"#R0PYUPCUG","name":"Chief","trophies":624,"leagueTierId":105000032,"leagueName":"Electro League 32"}""",
        )
        assertEquals(105000032, electro.leagueTierId)
        assertFalse(electro.isLegendRanked)

        val legendTier = json.decodeFromString(
            OnlinePlayer.serializer(),
            """{"tag":"#LEG1","name":"Ace","trophies":400,"leagueTierId":105000034,"leagueName":"Legend League III"}""",
        )
        assertTrue(legendTier.isLegendRanked)

        val insightsRaw = """
            {
              "fetchedAt": 1798000000,
              "playerTag": "#R0PYUPCUG",
              "rankedHistory": [
                {
                  "season": "2026-W50",
                  "leagueId": 105000032,
                  "leagueName": "Electro League 32",
                  "rank": 12,
                  "trophies": 640,
                  "attacks": 18,
                  "maxBattles": 18,
                  "attackWins": 15,
                  "attackLosses": 3,
                  "attackStars": 46,
                  "defenseWins": 2,
                  "defenseLosses": 10,
                  "defenseStars": 26
                }
              ]
            }
        """.trimIndent()
        val insights = json.decodeFromString(PlayerInsightsResponse.serializer(), insightsRaw)
        assertEquals(1, insights.rankedHistory.size)
        val r = insights.rankedHistory[0]
        assertEquals("2026-W50", r.season)
        assertEquals(105000032, r.leagueId)
        assertEquals("Electro League 32", r.leagueName)
        assertEquals(12, r.rank)
        assertEquals(640, r.trophies)
        assertEquals(18, r.maxBattles)
        assertEquals(15, r.attackWins)
        assertEquals(46, r.attackStars)
        assertEquals(2, r.defenseWins)
    }
}
