package com.kuswa.clashtimer.data

import android.content.Context
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.GameIds
import com.kuswa.clashtimer.core.NameMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Maps Supercell API English hero/equipment/troop/spell/pet/guardian names to
 * bundled official WebP asset base names (`assets/icons/<icon>.webp`) and official Chinese names.
 */
class ArmyCatalog internal constructor(
    private val entries: Map<String, Entry>,
) {
    @Serializable
    data class Entry(
        val icon: String = "",
        val zh: String = "",
    )

    fun lookup(englishName: String, isBuilderBase: Boolean = false): Entry? {
        val key = englishName.trim().lowercase(Locale.US)
        if (key.isEmpty()) return null
        if (isBuilderBase) {
            entries["bb:$key"]?.let { return it }
        }
        entries[key]?.let { return it }
        if (!key.endsWith(" spell")) {
            entries["$key spell"]?.let { return it }
        }
        NAME_ALIASES[key]?.let { alias ->
            entries[alias]?.let { return it }
        }
        FALLBACK_ICON_ENTRIES[key]?.let { (baseKey, zhLabel) ->
            entries[baseKey]?.let { base ->
                return Entry(icon = base.icon, zh = zhLabel)
            }
        }
        if (key.endsWith(" squad")) {
            val baseKey = key.removeSuffix(" squad").trim()
            entries[baseKey]?.let { base ->
                val zhName = if (base.zh.isNotEmpty()) "${base.zh}小队" else englishName
                return Entry(icon = base.icon, zh = zhName)
            }
        }
        return null
    }

    fun iconFor(englishName: String, isBuilderBase: Boolean = false): String? =
        lookup(englishName, isBuilderBase)?.icon?.takeIf { it.isNotBlank() }

    fun displayName(englishName: String, zh: Boolean, isBuilderBase: Boolean = false): String {
        if (!zh) return englishName
        return lookup(englishName, isBuilderBase)?.zh?.takeIf { it.isNotBlank() } ?: englishName
    }

    fun displayName(
        englishName: String,
        names: NameMap,
        extraNames: Map<String, String>,
        lang: AppLanguage,
        isBuilderBase: Boolean = false,
    ): String {
        if (lang == AppLanguage.EN) return englishName
        val key = englishName.trim().lowercase(Locale.US)
        if (key.isEmpty()) return englishName
        if (isBuilderBase) {
            extraNames["bb:$key"]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        extraNames[key]?.takeIf { it.isNotBlank() }?.let { return it }
        if (!key.endsWith(" spell")) {
            extraNames["$key spell"]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        NAME_ALIASES[key]?.let { alias ->
            extraNames[alias]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        // Try numeric ID match from icon asset if available (e.g. icon = "1000015" or "4000008")
        lookup(englishName, isBuilderBase)?.icon?.toIntOrNull()?.let { id ->
            names.nameOrNull(id)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        if (lang == AppLanguage.ZH_CN) {
            lookup(englishName, isBuilderBase)?.zh?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return englishName
    }

    companion object {
        private const val ASSET_FILE = "online_catalog.json"
        private val json = Json { ignoreUnknownKeys = true }
        private val mapSerializer = MapSerializer(String.serializer(), Entry.serializer())

        @Volatile
        private var instance: ArmyCatalog? = null

        fun get(context: Context): ArmyCatalog = instance ?: synchronized(this) {
            instance ?: load(context.applicationContext).also { instance = it }
        }

        internal fun fromEntries(entries: Map<String, Entry>): ArmyCatalog = ArmyCatalog(entries)

        private val NAME_ALIASES = mapOf(
            "lassi" to "l.a.s.s.i",
            "hog rider doll" to "hog rider puppet",
        )

        private val FALLBACK_ICON_ENTRIES = mapOf(
            "wall breaker squad" to ("wall breaker" to "炸弹人小队"),
            "minion squad" to ("minion" to "亡灵小队"),
            "balloon squad" to ("balloon" to "气球小队"),
            "golem witch squad" to ("golem" to "石巫小队"),
            "hog rider squad" to ("hog rider" to "野猪骑士小队"),
            "miner squad" to ("miner" to "矿工小队"),
            "healer squad" to ("healer" to "天使小队"),
            "p.e.k.k.a titan squad" to ("p.e.k.k.a" to "皮卡泰坦小队"),
            "dragon squad" to ("dragon" to "飞龙小队"),
            "baby dragon squad" to ("baby dragon" to "龙宝小队"),
            "heroic" to ("rage spell" to "英雄法术"),
        )

        private fun load(context: Context): ArmyCatalog {
            val raw = runCatching {
                context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            }.getOrNull() ?: return ArmyCatalog(emptyMap())
            return ArmyCatalog(parseJson(raw))
        }

        fun parseJson(raw: String): Map<String, Entry> {
            val decoded = runCatching { json.decodeFromString(mapSerializer, raw) }.getOrNull() ?: return emptyMap()
            return decoded.entries.mapNotNull { (k, v) ->
                val normKey = k.trim().lowercase(Locale.US)
                val normIcon = v.icon.trim()
                if (normKey.isEmpty() || normIcon.isEmpty()) null
                else normKey to Entry(icon = normIcon, zh = v.zh.trim())
            }.toMap()
        }

        fun townHallIcon(level: Int?): String =
            if (level != null && level in 1..18) "th_$level" else GameIds.TOWN_HALL.toString()

        // Official UI / stat icon keys inside assets/icons/
        const val ICON_BLACKSMITH = "ui_blacksmith"
        const val ICON_TROPHY = "ui_trophy"
        const val ICON_WAR_STAR = "ui_war_star"
        const val ICON_CLAN_WAR = "ui_clan_war"
        const val ICON_CWL = "ui_cwl"
        const val ICON_RAID_ATTACK = "ui_raid_attack"
        const val ICON_XP = "ui_xp"
        const val ICON_CAPITAL_GOLD = "ui_capital_gold"
        const val ICON_RAID_MEDALS = "ui_raid_medals"
        const val ICON_LEAGUE_MEDALS = "ui_league_medals"
        const val ICON_BOOK_BUILDING = "book_building"
        const val ICON_BOOK_FIGHTING = "book_fighting"
        const val ICON_BOOK_SPELLS = "book_spells"
        const val ICON_BOOK_HEROES = "book_heroes"
        const val ICON_BOOK_EVERYTHING = "book_everything"
        const val ICON_ORE_SHINY = "ore_shiny"
        const val ICON_ORE_GLOWY = "ore_glowy"
        const val ICON_ORE_STARRY = "ore_starry"
        const val ICON_GOLD = "res_gold"
        const val ICON_ELIXIR = "res_elixir"
        const val ICON_DARK_ELIXIR = "res_dark_elixir"
        const val ICON_GEM = "res_gem"
        const val ICON_GOLD_PASS = "ui_gold_pass"
        const val ICON_CLAN_GAMES = "ui_clan_games"
        const val ICON_CAPITAL_HALL = "ui_capital_hall"
        const val ICON_SUPER_POTION = "ui_super_potion"
        const val ICON_TRADER = "ui_trader"
        const val ICON_HELPER_HUT = "ui_helper_hut"
        const val ICON_WALL_RING = "ui_wall_ring"
        const val ICON_STAR_BONUS = "ui_star_bonus"
    }
}
