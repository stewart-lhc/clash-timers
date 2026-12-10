package com.kuswa.clashtimer.core

import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class ProgressCategory {
    OVERALL,
    DEFENSES,
    TRAPS,
    BUILDINGS,
    WALLS,
    HEROES,
    EQUIPMENT,
    LAB,
    PETS,
    BUILDER_BASE,
}

data class ProgressCategoryStat(
    val category: ProgressCategory,
    val currentLevels: Int = 0,
    val maxLevels: Int = 0,
    val maxedCount: Int = 0,
    val totalCount: Int = 0,
    val remainingTimeSec: Long = 0L,
    val remainingCost: Long = 0L,
    val pct: Int = 100,
)

enum class MagicItemKind {
    BOOK_OF_BUILDING,
    BOOK_OF_FIGHTING,
    BOOK_OF_SPELLS,
    BOOK_OF_HEROES,
}

data class MagicItemRecommendation(
    val kind: MagicItemKind,
    val dataId: Int,
    val name: String,
    val targetLevel: Int,
    val timeSavedSec: Long,
    val costSaved: Long,
    val resource: String,
)

data class BuilderCollision(
    val firstName: String,
    val secondName: String,
    val gapSec: Long,
    val finishAt: Long,
    val firstIconIds: List<Int> = emptyList(),
    val secondIconIds: List<Int> = emptyList(),
)

data class VillageProgressReport(
    val townHallLevel: Int,
    val builderHallLevel: Int?,
    val builderCount: Int,
    val goldPassBoostPct: Int,
    val categories: Map<ProgressCategory, ProgressCategoryStat>,
    val remainingBuilderSecRaw: Long,
    val remainingBuilderSecEffective: Long,
    val remainingLabSec: Long,
    val remainingPetSec: Long,
    val remainingBbBuilderSec: Long,
    val remainingBbLabSec: Long,
    val remainingGold: Long,
    val remainingElixir: Long,
    val remainingDarkElixir: Long,
    val remainingWallGold: Long,
    val magicItemTop: List<MagicItemRecommendation>,
    val builderCollisions: List<BuilderCollision>,
) {
    val overall: ProgressCategoryStat
        get() = categories[ProgressCategory.OVERALL] ?: ProgressCategoryStat(ProgressCategory.OVERALL)
}

/**
 * Computes full-village TH/BH maxing percentages, remaining builder/lab/pet time,
 * Gold/Elixir/DE costs (with Gold Pass boost), Magic Item ROI recommendations, and builder finish collisions.
 * Works 100% offline from [VillageExport] for both Global and CN-server accounts.
 */
object VillageProgressEngine {

    private const val COLLISION_WINDOW_SEC = 7200L

    private class Accumulator {
        var curLvls = 0
        var maxLvls = 0
        var maxed = 0
        var total = 0
        var remTime = 0L
        var remCost = 0L

        fun add(cur: Int, max: Int, time: Long, cost: Long, units: Int) {
            if (max <= 0 || units <= 0) return
            val clampedCur = cur.coerceIn(0, max)
            curLvls += clampedCur * units
            maxLvls += max * units
            total += units
            if (clampedCur >= max) maxed += units
            remTime += time.coerceAtLeast(0L) * units
            remCost += cost.coerceAtLeast(0L) * units
        }

        fun toStat(category: ProgressCategory): ProgressCategoryStat {
            val pct = if (maxLvls > 0) ((curLvls * 100.0) / maxLvls).roundToInt().coerceIn(0, 100) else 100
            return ProgressCategoryStat(
                category = category,
                currentLevels = curLvls,
                maxLevels = maxLvls,
                maxedCount = maxed,
                totalCount = total,
                remainingTimeSec = remTime,
                remainingCost = remCost,
                pct = pct,
            )
        }
    }

    fun evaluate(
        export: VillageExport,
        catalog: GameCatalog,
        builderCount: Int = 6,
        goldPassBoostPct: Int = 0,
        names: NameMap = NameMap(emptyMap()),
        now: Long = export.timestamp,
        model: WidgetModel? = null,
    ): VillageProgressReport {
        val th = (export.townHallLevel ?: 1).coerceAtLeast(1)
        val bh = export.builderHallLevel?.takeIf { it >= 1 }
        val boostFactor = (100 - goldPassBoostPct.coerceIn(0, 20)) / 100.0
        val effectiveBuilders = builderCount.coerceAtLeast(1)

        val accs = ProgressCategory.entries.associateWith { Accumulator() }
        var remBuilderSec = 0L
        var remLabSec = 0L
        var remPetSec = 0L
        var remBbBuilderSec = 0L
        var remBbLabSec = 0L

        var remGold = 0L
        var remElixir = 0L
        var remDarkElixir = 0L
        var remWallGold = 0L

        val roiCandidates = HashMap<Pair<MagicItemKind, Int>, MagicItemRecommendation>()

        // Map owned inventory entries by (village, dataId)
        val ownedByKey = HashMap<Pair<String, Int>, MutableList<InventoryEntry>>()
        for (entry in export.inventory) {
            ownedByKey.getOrPut(entry.village to entry.dataId) { mutableListOf() }.add(entry)
        }

        // Running remaining seconds lookup by (dataId, targetLevel)
        val runningJobs = (export.jobs + export.bbJobs).groupBy { it.dataId to it.targetLevel }

        for ((dataId, item) in catalog.itemsById) {
            // Skip Town Hall & Builder Hall themselves in maxing denominator when at target hall
            if (item.category == "town-hall" || item.category == "builder-hall") continue
            val isBuilderBase = item.village == "builder"
            if (isBuilderBase && bh == null) continue

            val hallLvl = if (isBuilderBase) bh!! else th
            val maxLvl = item.maxLevelForTh(hallLvl)
            val expectedCount = item.expectedCountForTh(hallLvl)
            if (maxLvl <= 0 || expectedCount <= 0) continue

            val progressCat = mapCategory(item)
            val acc = accs[progressCat] ?: continue

            val ownedInstances = ArrayList<Pair<Int, Boolean>>()
            val entries = ownedByKey[item.village to dataId].orEmpty()
            for (e in entries) {
                repeat(e.count.coerceAtLeast(1)) {
                    ownedInstances.add(e.level.coerceIn(0, maxLvl) to e.isUpgrading)
                }
            }

            // Expand missing (unbuilt) instances up to expectedCount, guarding against merged defenses exceeding count
            val missingCount = (expectedCount - ownedInstances.size).coerceAtLeast(0)
            repeat(missingCount) {
                ownedInstances.add(0 to false)
            }

            // If export has more instances (rare event/crafted), keep all owned or expected
            for ((curLvl, isUpgrading) in ownedInstances) {
                var itemTime = 0L
                var itemCost = 0L

                val startNext = if (isUpgrading) curLvl + 2 else curLvl + 1
                if (isUpgrading) {
                    val activeJob = runningJobs[dataId to (curLvl + 1)]?.firstOrNull()
                    if (activeJob != null) {
                        val elapsed = (now - export.timestamp).coerceAtLeast(0L)
                        itemTime += (activeJob.remainingAtT0 - elapsed).coerceAtLeast(0L)
                    }
                }

                var bestNextLvlTime = 0L
                var bestNextLvlCost = 0L
                var bestNextLvl = 0
                for (lvl in startNext..maxLvl) {
                    val info = item.levelInfo(lvl) ?: continue
                    val adjTime = (info.time * boostFactor).roundToLong()
                    val adjCost = (info.cost * boostFactor).roundToLong()
                    itemTime += adjTime
                    itemCost += adjCost
                    if (adjTime > bestNextLvlTime) {
                        bestNextLvlTime = adjTime
                        bestNextLvlCost = adjCost
                        bestNextLvl = lvl
                    }
                }
                // Check immediate next unstarted level for Magic Item ROI (curLvl + 1 if not upgrading, or curLvl + 2)
                val immediateTarget = if (isUpgrading) curLvl + 2 else curLvl + 1
                if (immediateTarget <= maxLvl) {
                    val nextInfo = item.levelInfo(immediateTarget)
                    if (nextInfo != null && nextInfo.time > 0L) {
                        val magicKind = mapMagicItemKind(item)
                        if (magicKind != null) {
                            val adjTime = (nextInfo.time * boostFactor).roundToLong()
                            val adjCost = (nextInfo.cost * boostFactor).roundToLong()
                            val candidate = MagicItemRecommendation(
                                kind = magicKind,
                                dataId = dataId,
                                name = names.nameOrNull(dataId) ?: item.name,
                                targetLevel = immediateTarget,
                                timeSavedSec = adjTime,
                                costSaved = adjCost,
                                resource = item.resource,
                            )
                            val prev = roiCandidates[magicKind to dataId]
                            if (prev == null || candidate.timeSavedSec > prev.timeSavedSec) {
                                roiCandidates[magicKind to dataId] = candidate
                            }
                        }
                    }
                }

                acc.add(curLvl, maxLvl, itemTime, itemCost, 1)

                if (!isBuilderBase) {
                    when (progressCat) {
                        ProgressCategory.WALLS -> remWallGold += itemCost
                        ProgressCategory.LAB -> remLabSec += itemTime
                        ProgressCategory.PETS -> remPetSec += itemTime
                        ProgressCategory.EQUIPMENT -> Unit
                        else -> remBuilderSec += itemTime
                    }
                    when (item.resource) {
                        "gold" -> if (progressCat == ProgressCategory.WALLS) remWallGold += 0L else remGold += itemCost
                        "elixir" -> remElixir += itemCost
                        "dark_elixir" -> remDarkElixir += itemCost
                    }
                } else {
                    if (item.category == "troops") remBbLabSec += itemTime
                    else remBbBuilderSec += itemTime
                }
            }
        }

        // Equipment progress from export
        val eqAcc = accs[ProgressCategory.EQUIPMENT]!!
        for (eqEntry in export.equipment) {
            val eqMeta = catalog.equipment(eqEntry.dataId) ?: continue
            eqAcc.add(eqEntry.level, eqMeta.maxLevel, 0L, 0L, 1)
        }

        val categoryStats = LinkedHashMap<ProgressCategory, ProgressCategoryStat>()
        var overallCur = 0
        var overallMax = 0
        var overallMaxed = 0
        var overallTotal = 0
        var overallTime = 0L
        var overallCost = 0L

        for (cat in ProgressCategory.entries) {
            if (cat == ProgressCategory.OVERALL) continue
            val st = accs[cat]!!.toStat(cat)
            categoryStats[cat] = st
            if (cat != ProgressCategory.BUILDER_BASE && st.maxLevels > 0) {
                overallCur += st.currentLevels
                overallMax += st.maxLevels
                overallMaxed += st.maxedCount
                overallTotal += st.totalCount
                overallTime += st.remainingTimeSec
                overallCost += st.remainingCost
            }
        }
        val overallPct = if (overallMax > 0) ((overallCur * 100.0) / overallMax).roundToInt().coerceIn(0, 100) else 100
        categoryStats[ProgressCategory.OVERALL] = ProgressCategoryStat(
            category = ProgressCategory.OVERALL,
            currentLevels = overallCur,
            maxLevels = overallMax,
            maxedCount = overallMaxed,
            totalCount = overallTotal,
            remainingTimeSec = overallTime,
            remainingCost = overallCost,
            pct = overallPct,
        )

        val magicItemTop = roiCandidates.values
            .sortedWith(compareByDescending<MagicItemRecommendation> { it.timeSavedSec }.thenByDescending { it.costSaved })
            .take(5)

        val collisions = detectBuilderCollisions(model, now)

        return VillageProgressReport(
            townHallLevel = th,
            builderHallLevel = bh,
            builderCount = effectiveBuilders,
            goldPassBoostPct = goldPassBoostPct.coerceIn(0, 20),
            categories = categoryStats,
            remainingBuilderSecRaw = remBuilderSec,
            remainingBuilderSecEffective = (remBuilderSec.toDouble() / effectiveBuilders).roundToLong(),
            remainingLabSec = remLabSec,
            remainingPetSec = remPetSec,
            remainingBbBuilderSec = remBbBuilderSec,
            remainingBbLabSec = remBbLabSec,
            remainingGold = remGold,
            remainingElixir = remElixir,
            remainingDarkElixir = remDarkElixir,
            remainingWallGold = remWallGold,
            magicItemTop = magicItemTop,
            builderCollisions = collisions,
        )
    }

    fun detectBuilderCollisions(model: WidgetModel?, now: Long): List<BuilderCollision> {
        if (model == null || !model.hasData) return emptyList()
        val running = model.builderRows
            .filter { it.kind == RowKind.RUNNING && (it.finishAt ?: 0L) > now }
            .sortedBy { it.finishAt!! }
        if (running.size < 2) return emptyList()
        val out = mutableListOf<BuilderCollision>()
        for (i in 0 until running.lastIndex) {
            val a = running[i]
            val b = running[i + 1]
            val gap = (b.finishAt!! - a.finishAt!!).coerceAtLeast(0L)
            if (gap <= COLLISION_WINDOW_SEC) {
                out += BuilderCollision(
                    firstName = a.name,
                    secondName = b.name,
                    gapSec = gap,
                    finishAt = a.finishAt,
                    firstIconIds = a.iconIds,
                    secondIconIds = b.iconIds,
                )
            }
        }
        return out
    }

    private fun mapCategory(item: CatalogItem): ProgressCategory {
        if (item.village == "builder") return ProgressCategory.BUILDER_BASE
        return when (item.category) {
            "defenses", "guardians" -> ProgressCategory.DEFENSES
            "traps" -> ProgressCategory.TRAPS
            "walls" -> ProgressCategory.WALLS
            "heroes" -> ProgressCategory.HEROES
            "troops", "spells", "siege-machines" -> ProgressCategory.LAB
            "pets" -> ProgressCategory.PETS
            else -> ProgressCategory.BUILDINGS
        }
    }

    private fun mapMagicItemKind(item: CatalogItem): MagicItemKind? {
        if (item.village != "home") return null
        return when (item.category) {
            "defenses", "traps", "army-buildings", "resource-buildings", "other", "guardians" -> MagicItemKind.BOOK_OF_BUILDING
            "troops", "siege-machines" -> MagicItemKind.BOOK_OF_FIGHTING
            "spells" -> MagicItemKind.BOOK_OF_SPELLS
            "heroes" -> MagicItemKind.BOOK_OF_HEROES
            else -> null
        }
    }
}
