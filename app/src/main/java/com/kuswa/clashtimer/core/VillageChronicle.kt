package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val chronicleJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class ChronicleSnapshot(
    val dayKey: String,
    val timestamp: Long,
    val townHallLevel: Int,
    val builderHallLevel: Int? = null,
    val overallPct: Int = 0,
    val heroLevelsSum: Int = 0,
    val equipLevelsSum: Int = 0,
    val buildersBusy: Int = 0,
    val buildersTotal: Int = 5,
    val labBusy: Boolean = false,
    val petBusy: Boolean = false,
    val trophies: Int = 0,
    val warStars: Int = 0,
    val donations: Int = 0,
)

@Serializable
data class TownHallMilestone(
    val townHallLevel: Int,
    val reachedDayKey: String,
    val daysAtPreviousTh: Int? = null,
)

data class ChronicleSummary(
    val totalDaysRecorded: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val avgBuilderUtilPct: Int,
    val overallDeltaPct: Int,
    val totalSyncCount: Int,
)

@Serializable
data class AccountChronicle(
    val tag: String,
    val snapshots: List<ChronicleSnapshot> = emptyList(),
    val milestones: List<TownHallMilestone> = emptyList(),
    val totalSyncCount: Int = 0,
) {
    fun recordSnapshot(snap: ChronicleSnapshot): AccountChronicle {
        val byDay = LinkedHashMap<String, ChronicleSnapshot>()
        for (existing in snapshots) {
            byDay[existing.dayKey] = existing
        }
        val prevForDay = byDay[snap.dayKey]
        byDay[snap.dayKey] = if (prevForDay == null || snap.timestamp >= prevForDay.timestamp) {
            snap
        } else {
            prevForDay
        }
        val sortedSnaps = byDay.values
            .sortedBy { it.dayKey }
            .takeLast(MAX_SNAPSHOT_DAYS)

        val highestKnownTh = milestones.maxOfOrNull { it.townHallLevel } ?: 0
        val nextMilestones = if (snap.townHallLevel > highestKnownTh && snap.townHallLevel > 0) {
            val prevMilestone = milestones.maxByOrNull { it.townHallLevel }
            val daysSpent = prevMilestone?.let { prev ->
                runCatching {
                    val d0 = LocalDate.parse(prev.reachedDayKey)
                    val d1 = LocalDate.parse(snap.dayKey)
                    ChronoUnit.DAYS.between(d0, d1).toInt().coerceAtLeast(0)
                }.getOrNull()
            }
            milestones + TownHallMilestone(
                townHallLevel = snap.townHallLevel,
                reachedDayKey = snap.dayKey,
                daysAtPreviousTh = daysSpent,
            )
        } else {
            milestones
        }

        return copy(
            snapshots = sortedSnaps,
            milestones = nextMilestones.sortedBy { it.townHallLevel },
            totalSyncCount = totalSyncCount + 1,
        )
    }

    fun summarize(): ChronicleSummary {
        if (snapshots.isEmpty()) {
            return ChronicleSummary(
                totalDaysRecorded = 0,
                currentStreakDays = 0,
                bestStreakDays = 0,
                avgBuilderUtilPct = 0,
                overallDeltaPct = 0,
                totalSyncCount = totalSyncCount,
            )
        }
        val ordered = snapshots.sortedBy { it.dayKey }
        val dates = ordered.mapNotNull { runCatching { LocalDate.parse(it.dayKey) }.getOrNull() }.distinct()
        var bestStreak = if (dates.isNotEmpty()) 1 else 0
        var run = if (dates.isNotEmpty()) 1 else 0
        for (i in 1 until dates.size) {
            if (ChronoUnit.DAYS.between(dates[i - 1], dates[i]) == 1L) {
                run += 1
                if (run > bestStreak) bestStreak = run
            } else {
                run = 1
            }
        }
        val currentStreak = run

        val avgUtil = ordered
            .map { s ->
                val tot = s.buildersTotal.coerceAtLeast(1)
                ((s.buildersBusy.coerceIn(0, tot) * 100.0) / tot).toInt()
            }
            .average()
            .toInt()
            .coerceIn(0, 100)

        val deltaPct = (ordered.last().overallPct - ordered.first().overallPct).coerceAtLeast(0)

        return ChronicleSummary(
            totalDaysRecorded = ordered.size,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            avgBuilderUtilPct = avgUtil,
            overallDeltaPct = deltaPct,
            totalSyncCount = totalSyncCount.coerceAtLeast(ordered.size),
        )
    }

    fun mergeWith(other: AccountChronicle): AccountChronicle {
        val byDay = LinkedHashMap<String, ChronicleSnapshot>()
        for (s in snapshots) byDay[s.dayKey] = s
        for (s in other.snapshots) {
            val cur = byDay[s.dayKey]
            if (cur == null || s.timestamp > cur.timestamp) {
                byDay[s.dayKey] = s
            }
        }
        val byTh = LinkedHashMap<Int, TownHallMilestone>()
        for (m in milestones + other.milestones) {
            val cur = byTh[m.townHallLevel]
            if (cur == null || m.reachedDayKey < cur.reachedDayKey) {
                byTh[m.townHallLevel] = m
            }
        }
        return AccountChronicle(
            tag = tag.ifBlank { other.tag },
            snapshots = byDay.values.sortedBy { it.dayKey }.takeLast(MAX_SNAPSHOT_DAYS),
            milestones = byTh.values.sortedBy { it.townHallLevel },
            totalSyncCount = maxOf(totalSyncCount, other.totalSyncCount),
        )
    }

    companion object {
        const val MAX_SNAPSHOT_DAYS = 365
        private val DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

        fun dayKeyOf(epochSec: Long, zone: ZoneId = ZoneId.systemDefault()): String =
            Instant.ofEpochSecond(epochSec).atZone(zone).toLocalDate().format(DAY_FMT)
    }
}

/** Builds a daily [ChronicleSnapshot] from a freshly synced export (works offline, Global and CN). */
object ChronicleRecorder {
    fun snapshotOf(
        export: VillageExport,
        catalog: GameCatalog,
        online: OnlinePlayer? = null,
    ): ChronicleSnapshot {
        val builderTotal = (export.derivedTotalBuilders ?: 5).coerceAtLeast(1)
        val busy = export.regularBuilderJobs.count { it.remainingAtT0 > 0L }.coerceIn(0, builderTotal)
        val pct = runCatching {
            VillageProgressEngine.evaluate(export, catalog, builderCount = builderTotal).overall.pct
        }.getOrDefault(0)
        val heroSum = export.inventory.filter { it.kind == ItemKind.HERO && it.village != "builder" }.sumOf { it.level }
        val equipSum = export.equipment.sumOf { it.level }
        return ChronicleSnapshot(
            dayKey = AccountChronicle.dayKeyOf(export.timestamp),
            timestamp = export.timestamp,
            townHallLevel = (export.townHallLevel ?: 1).coerceAtLeast(1),
            builderHallLevel = export.builderHallLevel,
            overallPct = pct.coerceIn(0, 100),
            heroLevelsSum = heroSum,
            equipLevelsSum = equipSum,
            buildersBusy = busy,
            buildersTotal = builderTotal,
            labBusy = export.labJob != null,
            petBusy = export.petJob != null,
            trophies = online?.trophies ?: 0,
            warStars = online?.warStars ?: 0,
            donations = online?.donations ?: 0,
        )
    }
}

@Serializable
data class VillageChronicleStore(
    val byTag: Map<String, AccountChronicle> = emptyMap(),
) {
    fun forTag(tag: String?): AccountChronicle? = tag?.let { byTag[it] }

    fun record(tag: String, snapshot: ChronicleSnapshot): VillageChronicleStore {
        val current = byTag[tag] ?: AccountChronicle(tag = tag)
        return copy(byTag = byTag + (tag to current.recordSnapshot(snapshot)))
    }

    fun mergeWith(other: VillageChronicleStore): VillageChronicleStore {
        val merged = LinkedHashMap<String, AccountChronicle>(byTag)
        for ((tag, chronicle) in other.byTag) {
            val existing = merged[tag]
            merged[tag] = existing?.mergeWith(chronicle) ?: chronicle
        }
        return VillageChronicleStore(merged)
    }

    fun encode(): String = chronicleJson.encodeToString(this)

    companion object {
        fun decode(raw: String?): VillageChronicleStore {
            if (raw.isNullOrBlank()) return VillageChronicleStore()
            return runCatching { chronicleJson.decodeFromString<VillageChronicleStore>(raw) }
                .getOrDefault(VillageChronicleStore())
        }
    }
}
