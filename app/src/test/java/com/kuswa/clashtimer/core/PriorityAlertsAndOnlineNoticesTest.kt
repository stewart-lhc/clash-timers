package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriorityAlertsAndOnlineNoticesTest {

    private fun baseModel(idleBuilders: Int = 0, labIdle: Boolean = false): WidgetModel = WidgetModel(
        hasData = true,
        playerName = "DarkKnight",
        townHall = 17,
        buildersBusy = 6 - idleBuilders,
        buildersTotal = 6,
        goblinWorking = false,
        bite = BoostPill(BoostType.BUILDER_BITE, null),
        builderPotion = BoostPill(BoostType.BUILDER_POTION, null),
        researchPotion = BoostPill(BoostType.RESEARCH_POTION, null),
        petPotion = BoostPill(BoostType.PET_POTION, null),
        studySoup = BoostPill(BoostType.STUDY_SOUP, null),
        builderRows = emptyList(),
        labRow = if (labIdle) WidgetModelBuilder.idleRow("Lab", GameIds.LABORATORY) else WidgetRow(
            kind = RowKind.RUNNING,
            name = "Dragon",
            levelText = "11",
            showArrow = true,
            iconIds = listOf(4000008),
            initials = "DR",
            finishAt = 10_000L,
            remaining = 9_000L,
            progress = 0.5f,
            button = RowButton.NONE,
        ),
        petRow = WidgetRow(
            kind = RowKind.RUNNING,
            name = "Unicorn",
            levelText = "10",
            showArrow = true,
            iconIds = listOf(7300003),
            initials = "UN",
            finishAt = 10_000L,
            remaining = 9_000L,
            progress = 0.5f,
            button = RowButton.NONE,
        ),
        footerLeft = emptyList(),
        footerRight = "",
        syncFailed = false,
        nextChangeAt = null,
    )

    @Test
    fun `PriorityAlerts ranks critical war ending soon above idle lab`() {
        val now = 1_000_000L
        val online = OnlineAccountSnapshot(
            fetchedAt = now,
            player = OnlinePlayer(tag = "#AAA", name = "DarkKnight"),
            war = OnlineWarSnapshot(
                warType = "regular",
                state = "inWar",
                endTime = now + 3600L,
                clanName = "Clans",
                clanStars = 20,
                opponentStars = 19,
                playerInWar = true,
                playerAttacksUsed = 1,
                playerAttacksTotal = 2,
            ),
            raid = OnlineRaidSnapshot(
                state = "ongoing",
                endTime = now + 36_000L,
                playerAttacksUsed = 2,
                playerAttacksTotal = 6,
            ),
        )
        val alerts = PriorityAlerts.evaluate(baseModel(idleBuilders = 1, labIdle = true), online, now, ChineseCoreStrings)
        assertTrue(alerts.size >= 4)
        assertEquals(AlertSeverity.CRITICAL, alerts[0].severity)
        assertEquals(AlertTarget.WAR, alerts[0].target)
        assertTrue(alerts.any { it.target == AlertTarget.RAID })
        assertTrue(alerts.any { it.target == AlertTarget.BUILDERS })
        assertTrue(alerts.any { it.target == AlertTarget.LAB })
        assertEquals(AlertSeverity.CRITICAL, PriorityAlerts.accountUrgency(baseModel(), online, now))
    }

    @Test
    fun `OnlineNotices fires war and raid reminders within configured lead hours and deduplicates`() {
        val now = 2_000_000L
        val online = OnlineAccountSnapshot(
            fetchedAt = now,
            player = OnlinePlayer(tag = "#AAA", name = "DarkKnight"),
            war = OnlineWarSnapshot(
                warType = "cwl",
                state = "inWar",
                endTime = now + 5400L, // 1.5h left
                clanName = "Dragon",
                playerInWar = true,
                playerAttacksUsed = 0,
                playerAttacksTotal = 1,
            ),
            raid = OnlineRaidSnapshot(
                state = "ongoing",
                endTime = now + 4 * 3600L, // 4h left
                playerAttacksUsed = 1,
                playerAttacksTotal = 6,
            ),
        )
        val settings = AppSettings(
            notifications = NotificationPrefs(
                warReminderEnabled = true,
                warReminderLeadHours = 2,
                raidReminderEnabled = true,
                raidReminderLeadHours = 6,
            ),
        )
        val state = AppState(online = online)
        val r1 = OnlineNotices.check(state, settings, now, ChineseCoreStrings)
        assertEquals(2, r1.notices.size)
        assertEquals(NoticeChannel.WAR_REMINDER, r1.notices[0].channel)
        assertEquals(NoticeChannel.RAID_REMINDER, r1.notices[1].channel)

        // Second check with updated notified set must NOT duplicate
        val r2 = OnlineNotices.check(state.copy(notified = r1.activeKeys), settings, now + 60, ChineseCoreStrings)
        assertTrue(r2.notices.isEmpty())

        // Earlier check outside lead hours schedules wakeup alarm accurately
        val earlyAlarm = OnlineNotices.nextAlarmAt(state, settings, now - 5 * 3600L)
        assertNotNull(earlyAlarm)
    }

    @Test
    fun `accountUrgency returns null when everything busy and no pending attacks`() {
        val now = 3_000_000L
        val online = OnlineAccountSnapshot(
            fetchedAt = now,
            player = OnlinePlayer(tag = "#AAA", name = "DarkKnight"),
            war = OnlineWarSnapshot(
                warType = "regular",
                state = "inWar",
                endTime = now + 3600L,
                playerInWar = true,
                playerAttacksUsed = 2,
                playerAttacksTotal = 2,
            ),
            raid = OnlineRaidSnapshot(
                state = "ongoing",
                endTime = now + 3600L,
                playerAttacksUsed = 6,
                playerAttacksTotal = 6,
            ),
        )
        assertNull(PriorityAlerts.accountUrgency(baseModel(idleBuilders = 0, labIdle = false), online, now))
    }

    @Test
    fun `raid with 5 of 5 attacks and no bonus emits no alert or reminder, and 3 of 5 displays 3 slash 5`() {
        val now = 4_000_000L
        val settings = AppSettings(
            notifications = NotificationPrefs(
                warReminderEnabled = false,
                raidReminderEnabled = true,
                raidReminderLeadHours = 6,
            ),
        )

        val done5of5 = OnlineAccountSnapshot(
            fetchedAt = now,
            player = OnlinePlayer(tag = "#AAA", name = "DarkKnight"),
            raid = OnlineRaidSnapshot(
                state = "ongoing",
                endTime = now + 3600L,
                playerAttacksUsed = 5,
                playerAttacksTotal = 5,
                playerAttackLimit = 5,
                playerBonusAttackLimit = 0,
            ),
        )
        val alertsDone = PriorityAlerts.evaluate(baseModel(), done5of5, now, ChineseCoreStrings)
        assertTrue(alertsDone.none { it.target == AlertTarget.RAID })
        assertNull(PriorityAlerts.accountUrgency(baseModel(), done5of5, now))

        val noticesDone = OnlineNotices.check(AppState(online = done5of5), settings, now, ChineseCoreStrings)
        assertTrue(noticesDone.notices.isEmpty())
        assertNull(OnlineNotices.nextAlarmAt(AppState(online = done5of5), settings, now - 7200L))

        val partial3of5 = done5of5.copy(
            raid = done5of5.raid.copy(playerAttacksUsed = 3),
        )
        val raidAlert = PriorityAlerts.evaluate(baseModel(), partial3of5, now, ChineseCoreStrings)
            .firstOrNull { it.target == AlertTarget.RAID }
        assertNotNull(raidAlert)
        assertTrue(raidAlert!!.shortChipText.contains("3/5"))
        assertTrue(!raidAlert.shortChipText.contains("3/6"))
        assertTrue(raidAlert.detail.contains("3/5"))
        assertTrue(!raidAlert.detail.contains("3/6"))

        val noticePartial = OnlineNotices.check(AppState(online = partial3of5), settings, now, ChineseCoreStrings)
        assertEquals(1, noticePartial.notices.size)
        assertTrue(noticePartial.notices[0].title.contains("还剩 2 刀"))
        assertTrue(noticePartial.notices[0].text.contains("3/5"))
    }
}
