package com.kuswa.clashtimer.core

/** All four Village Helpers tracked across home village exports. */
enum class VillageHelperKind(
    val dataId: Int,
    val shortName: String,
    val compactCode: String,
    val fullName: String,
    val assignableCategory: JobCategory?,
) {
    APPRENTICE(GameIds.HELPER_BUILDERS_APPRENTICE, "Apprentice", "Ap", "Builder's Apprentice", JobCategory.BUILDER),
    LAB_ASSISTANT(GameIds.HELPER_LAB_ASSISTANT, "Assistant", "Lb", "Lab Assistant", JobCategory.LAB),
    PROSPECTOR(GameIds.HELPER_PROSPECTOR, "Prospector", "Pr", "Prospector", null),
    ALCHEMIST(GameIds.HELPER_ALCHEMIST, "Alchemist", "Al", "Alchemist", null);

    val isUtilityHelper: Boolean get() = assignableCategory == null

    fun toHelperKind(): HelperKind? = when (this) {
        APPRENTICE -> HelperKind.APPRENTICE
        LAB_ASSISTANT -> HelperKind.LAB_ASSISTANT
        PROSPECTOR, ALCHEMIST -> null
    }
}

sealed interface AllHelperStatus {
    val kind: VillageHelperKind
    val level: Int
    val cooldownAtT0: Long?

    data class Working(
        override val kind: VillageHelperKind,
        override val level: Int,
        override val cooldownAtT0: Long?,
        val job: Job,
        val nextSession: Long?,
        val isRecurrent: Boolean,
    ) : AllHelperStatus

    data class Cooldown(
        override val kind: VillageHelperKind,
        override val level: Int,
        override val cooldownAtT0: Long?,
        val readyAt: Long,
    ) : AllHelperStatus

    data class Ready(
        override val kind: VillageHelperKind,
        override val level: Int,
        override val cooldownAtT0: Long?,
        val readyAt: Long,
        val hasExplicitCooldown: Boolean,
    ) : AllHelperStatus
}

/**
 * Full 4-helper status resolver covering Apprentice, Lab Assistant, Prospector, and Alchemist.
 * Each helper evaluates its own nullable `helper_cooldown` independently so missing fields
 * (such as Alchemist omitting `helper_cooldown` when idle/ready) never affect the others.
 */
object AllHelpers {

    fun of(state: AppState, settings: BoostSettings, now: Long): List<AllHelperStatus> {
        val export = state.export ?: return emptyList()
        val engine = TimerEngine(settings)
        val period = settings.helperPeriodSec.coerceAtLeast(settings.helperWindowSec)
        return VillageHelperKind.entries.mapNotNull { kind ->
            val helper = export.helper(kind.dataId)
            val firstSession = helper?.cooldown?.let { export.timestamp + it }
            val helperKind = kind.toHelperKind()

            if (helperKind != null) {
                val linkedJob = helperKind.linkedKey(state.links)
                    ?.let { key -> export.jobs.firstOrNull { it.key == key } }
                    ?.takeIf { it.category == helperKind.category && !(helperKind == HelperKind.LAB_ASSISTANT && it.isGoblin) }
                val activeJob = export.jobs.firstOrNull { job ->
                    job.category == helperKind.category &&
                        !(helperKind == HelperKind.LAB_ASSISTANT && job.isGoblin) &&
                        job.isHelperSessionActiveAt(export.timestamp, now)
                }
                val activeFinish = activeJob?.let { engine.finishTime(it, export, state.links, state.boosts) }
                if (activeJob != null && activeFinish != null && !Finish.isDone(activeFinish, now)) {
                    val nextSession = if (activeJob.key == linkedJob?.key) {
                        firstSession?.let { HelperStatuses.startAtOrAfter(it, period, now + 1) }
                    } else {
                        null
                    }
                    return@mapNotNull AllHelperStatus.Working(
                        kind = kind,
                        level = helper?.level ?: 1,
                        cooldownAtT0 = helper?.cooldown,
                        job = activeJob,
                        nextSession = nextSession,
                        isRecurrent = activeJob.helperLinked,
                    )
                }
                val finish = linkedJob?.let { engine.finishTime(it, export, state.links, state.boosts) }
                if (linkedJob != null && finish != null && !Finish.isDone(finish, now)) {
                    return@mapNotNull AllHelperStatus.Working(
                        kind = kind,
                        level = helper?.level ?: 1,
                        cooldownAtT0 = helper?.cooldown,
                        job = linkedJob,
                        nextSession = firstSession?.let { HelperStatuses.startAtOrAfter(it, period, now + 1) },
                        isRecurrent = linkedJob.helperLinked,
                    )
                }
                if (helper == null) return@mapNotNull null
                val idleFrom = maxOf(finish ?: export.timestamp, export.timestamp)
                val readyAt = firstSession?.let { HelperStatuses.startAtOrAfter(it, period, idleFrom) } ?: export.timestamp
                return@mapNotNull if (now < readyAt) {
                    AllHelperStatus.Cooldown(kind, helper.level, helper.cooldown, readyAt)
                } else {
                    AllHelperStatus.Ready(kind, helper.level, helper.cooldown, readyAt, helper.cooldown != null)
                }
            }

            // Utility helpers (Prospector & Alchemist) have no job link; track cooldown -> Ready directly.
            if (helper == null) return@mapNotNull null
            val readyAt = firstSession ?: export.timestamp
            if (now < readyAt) {
                AllHelperStatus.Cooldown(kind, helper.level, helper.cooldown, readyAt)
            } else {
                AllHelperStatus.Ready(kind, helper.level, helper.cooldown, readyAt, helper.cooldown != null)
            }
        }
    }

    fun utilityReadyKey(kind: VillageHelperKind, readyAt: Long): String = "helper:${kind.name}:$readyAt"

    fun utilityReadyNotice(status: AllHelperStatus.Ready): FinishNotice = FinishNotice(
        jobKey = utilityReadyKey(status.kind, status.readyAt),
        title = "${status.kind.fullName} is ready",
        text = when (status.kind) {
            VillageHelperKind.PROSPECTOR -> "Assign the Prospector to convert ores in Clash."
            VillageHelperKind.ALCHEMIST -> "Open the Helper Hut to convert resources with the Alchemist."
            VillageHelperKind.APPRENTICE -> "Assign it to an upgrade in Clash."
            VillageHelperKind.LAB_ASSISTANT -> "Assign it to a research in Clash."
        },
    )

    fun compactUtilitySummary(statuses: List<AllHelperStatus>, now: Long): Pair<String, Boolean>? {
        val util = statuses.filter { it.kind.isUtilityHelper }
        if (util.isEmpty()) return null
        val hasReady = util.any { it is AllHelperStatus.Ready }
        val text = util.joinToString("  ·  ") { s ->
            when (s) {
                is AllHelperStatus.Ready -> "${s.kind.compactCode} ready"
                is AllHelperStatus.Cooldown -> "${s.kind.compactCode} ${HelperStatuses.formatCooldown(s.readyAt - now)}"
                is AllHelperStatus.Working -> "${s.kind.compactCode} busy"
            }
        }
        return text to hasReady
    }
}
