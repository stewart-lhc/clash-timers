package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2AssetsTest {

    @Test
    fun battleRecord_computesRatesSafely() {
        val empty = BattleRecord()
        assertEquals(0, empty.total)
        assertNull(empty.winRatePct)

        val record = BattleRecord(wins = 3, losses = 1)
        assertEquals(4, record.total)
        assertEquals(75, record.winRatePct)
    }

    @Test
    fun vaultLinkDetector_identifiesBaseArmyAndTh() {
        val armyText = "推荐一套强力 17本配兵 https://link.clashofclans.com/cn?action=OpenArmy&army=u10x5"
        assertEquals(VaultItemKind.ARMY, VaultLinkDetector.detectKind(armyText))
        assertEquals("https://link.clashofclans.com/cn?action=OpenArmy&army=u10x5", VaultLinkDetector.extractFirstUrlOrCode(armyText))
        assertEquals(17, VaultLinkDetector.extractThHint(armyText))

        val baseText = "TH16 War Anti-3 https://link.clashofclans.com/en?action=OpenLayout&id=TH16"
        assertEquals(VaultItemKind.BASE, VaultLinkDetector.detectKind(baseText))
        assertEquals(16, VaultLinkDetector.extractThHint(baseText))
    }

    @Test
    fun personalVault_crudRecordsAndMerge() {
        val v0 = PersonalVault()
        val item1 = PersonalVaultItem(
            id = "id1",
            kind = VaultItemKind.BASE,
            title = "CWL Ring Base",
            hallLevel = 17,
            linkOrCode = "https://link.clashofclans.com/en?action=OpenLayout&id=TH17",
            createdAt = 100L,
            updatedAt = 100L,
        )
        val v1 = v0.upsertItem(item1).recordWin("id1", 110L).recordWin("id1", 120L).recordLoss("id1", 130L)
        assertEquals(1, v1.items.size)
        assertEquals(66, v1.items.first().record.winRatePct)

        val other = PersonalVault(
            items = listOf(
                PersonalVaultItem(
                    id = "id2",
                    kind = VaultItemKind.ARMY,
                    title = "Root Smash",
                    hallLevel = 16,
                    linkOrCode = "https://link.clashofclans.com/en?action=OpenArmy",
                    createdAt = 200L,
                    updatedAt = 200L,
                ),
            ),
            favoriteMeta = mapOf("fav1" to FavoriteTacticalMeta(note = "Use siege barrack", record = BattleRecord(2, 0))),
        )
        val merged = v1.mergeWith(other)
        assertEquals(2, merged.items.size)
        assertEquals("Use siege barrack", merged.favoriteMeta["fav1"]?.note)
        assertEquals(100, merged.favoriteMeta["fav1"]?.record?.winRatePct)
    }

    @Test
    fun villageChronicle_tracksMilestonesStreaksAndUtil() {
        var store = VillageChronicleStore()
        store = store.record(
            "#P1",
            ChronicleSnapshot("2026-12-01", 1000L, townHallLevel = 15, overallPct = 90, buildersBusy = 5, buildersTotal = 5),
        )
        store = store.record(
            "#P1",
            ChronicleSnapshot("2026-12-02", 2000L, townHallLevel = 15, overallPct = 93, buildersBusy = 4, buildersTotal = 5),
        )
        store = store.record(
            "#P1",
            ChronicleSnapshot("2026-12-03", 3000L, townHallLevel = 16, overallPct = 45, buildersBusy = 5, buildersTotal = 5),
        )
        val c = store.forTag("#P1")
        assertNotNull(c)
        assertEquals(3, c!!.snapshots.size)
        assertEquals(2, c.milestones.size)
        assertEquals(15, c.milestones[0].townHallLevel)
        assertEquals(16, c.milestones[1].townHallLevel)
        assertEquals(2, c.milestones[1].daysAtPreviousTh)

        val summary = c.summarize()
        assertEquals(3, summary.currentStreakDays)
        assertEquals(3, summary.bestStreakDays)
        assertEquals(93, summary.avgBuilderUtilPct)
    }

    @Test
    fun backupCodec_roundTripAndInvalidHandling() {
        val bundle = PersonalAssetBackup(
            exportedAt = 1796000000L,
            vault = PersonalVault(
                items = listOf(
                    PersonalVaultItem("v1", VaultItemKind.BASE, "Anti-Dragon", 17, linkOrCode = "#CODE123"),
                ),
            ),
            chronicles = VillageChronicleStore().record(
                "#TAG9",
                ChronicleSnapshot("2026-12-09", 1796000000L, townHallLevel = 17, overallPct = 81),
            ),
            displayNames = mapOf("#TAG9" to "Main"),
            verifiedTags = setOf("#TAG9"),
        )
        val code = BackupCodec.encodeToCode(bundle)
        assertTrue(code.startsWith(BackupCodec.PREFIX))
        val decoded = BackupCodec.decodeFromCode(code).getOrThrow()
        assertEquals(1, decoded.vault.items.size)
        assertEquals("Anti-Dragon", decoded.vault.items.first().title)
        assertEquals(81, decoded.chronicles.forTag("#TAG9")?.snapshots?.first()?.overallPct)
        assertTrue("#TAG9" in decoded.verifiedTags)

        assertTrue(BackupCodec.decodeFromCode("not-a-valid-backup").isFailure)
        assertTrue(BackupCodec.decodeFromCode("   ").isFailure)
    }
}
