package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val vaultJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
enum class VaultItemKind {
    BASE,
    ARMY,
}

@Serializable
data class BattleRecord(
    val wins: Int = 0,
    val losses: Int = 0,
) {
    val total: Int get() = (wins + losses).coerceAtLeast(0)
    val winRatePct: Int?
        get() = if (total > 0) ((wins.coerceAtLeast(0) * 100) / total).coerceIn(0, 100) else null
}

@Serializable
data class PersonalVaultItem(
    val id: String,
    val kind: VaultItemKind,
    val title: String,
    val hallLevel: Int = 16,
    val village: String = "home",
    val linkOrCode: String,
    val categoryTag: String = "",
    val note: String = "",
    val record: BattleRecord = BattleRecord(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class FavoriteTacticalMeta(
    val note: String = "",
    val record: BattleRecord = BattleRecord(),
)

@Serializable
data class PersonalVault(
    val items: List<PersonalVaultItem> = emptyList(),
    val favoriteMeta: Map<String, FavoriteTacticalMeta> = emptyMap(),
) {
    fun upsertItem(item: PersonalVaultItem): PersonalVault {
        val cleaned = item.copy(
            title = item.title.trim().take(64),
            linkOrCode = item.linkOrCode.trim().take(512),
            categoryTag = item.categoryTag.trim().take(24),
            note = item.note.trim().take(240),
            hallLevel = item.hallLevel.coerceIn(1, 20),
        )
        val rest = items.filterNot { it.id == cleaned.id }
        return copy(items = listOf(cleaned) + rest)
    }

    fun deleteItem(id: String): PersonalVault =
        copy(items = items.filterNot { it.id == id })

    fun recordWin(id: String, nowSec: Long = System.currentTimeMillis() / 1000): PersonalVault =
        copy(
            items = items.map {
                if (it.id == id) it.copy(record = it.record.copy(wins = it.record.wins + 1), updatedAt = nowSec)
                else it
            },
        )

    fun recordLoss(id: String, nowSec: Long = System.currentTimeMillis() / 1000): PersonalVault =
        copy(
            items = items.map {
                if (it.id == id) it.copy(record = it.record.copy(losses = it.record.losses + 1), updatedAt = nowSec)
                else it
            },
        )

    fun resetRecord(id: String, nowSec: Long = System.currentTimeMillis() / 1000): PersonalVault =
        copy(
            items = items.map {
                if (it.id == id) it.copy(record = BattleRecord(), updatedAt = nowSec) else it
            },
        )

    fun updateFavoriteNote(itemId: String, note: String): PersonalVault {
        val prev = favoriteMeta[itemId] ?: FavoriteTacticalMeta()
        val next = prev.copy(note = note.trim().take(240))
        return if (next.note.isEmpty() && next.record.total == 0) {
            copy(favoriteMeta = favoriteMeta - itemId)
        } else {
            copy(favoriteMeta = favoriteMeta + (itemId to next))
        }
    }

    fun recordFavoriteWin(itemId: String): PersonalVault {
        val prev = favoriteMeta[itemId] ?: FavoriteTacticalMeta()
        return copy(favoriteMeta = favoriteMeta + (itemId to prev.copy(record = prev.record.copy(wins = prev.record.wins + 1))))
    }

    fun recordFavoriteLoss(itemId: String): PersonalVault {
        val prev = favoriteMeta[itemId] ?: FavoriteTacticalMeta()
        return copy(favoriteMeta = favoriteMeta + (itemId to prev.copy(record = prev.record.copy(losses = prev.record.losses + 1))))
    }

    fun mergeWith(other: PersonalVault): PersonalVault {
        val mergedById = LinkedHashMap<String, PersonalVaultItem>()
        for (item in items) mergedById[item.id] = item
        for (item in other.items) {
            val cur = mergedById[item.id]
            if (cur == null || item.updatedAt > cur.updatedAt) {
                mergedById[item.id] = item
            }
        }
        val mergedFavMeta = LinkedHashMap<String, FavoriteTacticalMeta>(favoriteMeta)
        for ((k, v) in other.favoriteMeta) {
            val cur = mergedFavMeta[k]
            if (cur == null) {
                mergedFavMeta[k] = v
            } else {
                mergedFavMeta[k] = FavoriteTacticalMeta(
                    note = cur.note.ifBlank { v.note },
                    record = BattleRecord(
                        wins = maxOf(cur.record.wins, v.record.wins),
                        losses = maxOf(cur.record.losses, v.record.losses),
                    ),
                )
            }
        }
        return PersonalVault(
            items = mergedById.values.sortedByDescending { maxOf(it.updatedAt, it.createdAt) },
            favoriteMeta = mergedFavMeta,
        )
    }

    fun encode(): String = vaultJson.encodeToString(this)

    companion object {
        fun decode(raw: String?): PersonalVault {
            if (raw.isNullOrBlank()) return PersonalVault()
            return runCatching { vaultJson.decodeFromString<PersonalVault>(raw) }.getOrDefault(PersonalVault())
        }
    }
}

object VaultLinkDetector {
    private val URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val TH_REGEX = Regex("""(?:TH|th|BH|bh)\s*(\d{1,2})|(\d{1,2})\s*[本夜]""")

    fun extractFirstUrlOrCode(raw: String): String {
        val trimmed = raw.trim()
        val match = URL_REGEX.find(trimmed)
        return match?.value?.trimEnd(')', ']', '>', '，', '。', '"', '\'') ?: trimmed
    }

    fun detectKind(raw: String): VaultItemKind {
        val lower = raw.lowercase()
        return when {
            "openarmy" in lower || "action=openarmy" in lower -> VaultItemKind.ARMY
            "openlayout" in lower || "action=openlayout" in lower -> VaultItemKind.BASE
            "配兵" in raw || "流派" in raw || "army" in lower -> VaultItemKind.ARMY
            else -> VaultItemKind.BASE
        }
    }

    fun extractThHint(raw: String): Int? {
        val m = TH_REGEX.find(raw) ?: return null
        val n = (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull() ?: return null
        return n.takeIf { it in 2..20 }
    }
}
