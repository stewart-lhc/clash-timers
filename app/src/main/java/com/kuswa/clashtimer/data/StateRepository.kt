package com.kuswa.clashtimer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kuswa.clashtimer.core.Accounts
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.AppSettings
import com.kuswa.clashtimer.core.AppState
import com.kuswa.clashtimer.core.EventsMetaResponse
import com.kuswa.clashtimer.core.NameMap
import com.kuswa.clashtimer.core.SyncLog
import com.kuswa.clashtimer.core.SyncLogEntry
import com.kuswa.clashtimer.core.UpgradeTimes
import com.kuswa.clashtimer.core.UserItems
import com.kuswa.clashtimer.core.WidgetConfigs
import com.kuswa.clashtimer.core.normalizePlayerTagKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "clash_timers")

/**
 * All persisted state lives in one Preferences DataStore, each part a JSON string under its own key:
 * [Accounts] (one [AppState] per village tag, since 1.1), [AppSettings], the sync log and [UserItems].
 * 1.0.x kept a single [AppState] under `state_json`; it is moved into its account on first use.
 */
class StateRepository(context: Context) {
    private val appContext = context.applicationContext
    private val store = appContext.dataStore

    val accounts: Flow<Accounts> = store.data.map(::accountsOf).distinctUntilChanged()
    /** The account the widget shows (the most recently synced one). */
    val state: Flow<AppState> = accounts.map { it.currentState }.distinctUntilChanged()
    val settings: Flow<AppSettings> = store.data.map { AppSettings.decode(it[SETTINGS]) }.distinctUntilChanged()
    val syncLog: Flow<SyncLog> = store.data.map { SyncLog.decode(it[SYNC_LOG]) }.distinctUntilChanged()

    suspend fun currentAccounts(): Accounts = accounts.first()
    suspend fun currentState(): AppState = state.first()
    suspend fun currentSettings(): AppSettings = settings.first()

    /** Atomically read-modify-write all accounts; returns the value [transform] produced. */
    suspend fun <R> updateAccounts(transform: (Accounts) -> Pair<Accounts, R>): R {
        var result: R? = null
        store.edit { prefs ->
            val (next, r) = transform(accountsOf(prefs))
            prefs[ACCOUNTS] = next.encode()
            prefs.remove(STATE) // migrated (1.0.x single state)
            result = r
        }
        @Suppress("UNCHECKED_CAST")
        return result as R
    }

    /** Atomically read-modify-write the shown account's state; returns the value [transform] produced. */
    suspend fun <R> updateState(transform: (AppState) -> Pair<AppState, R>): R = updateAccounts { accounts ->
        var r: R? = null
        val next = accounts.updateCurrent { state -> transform(state).also { r = it.second }.first }
        @Suppress("UNCHECKED_CAST")
        next to (r as R)
    }

    private fun accountsOf(prefs: Preferences): Accounts = Accounts.load(prefs[ACCOUNTS], prefs[STATE])

    /** Appends to the on-screen sync log; never throws (it is diagnostics only). */
    suspend fun log(source: String, ok: Boolean?, message: String) {
        runCatching {
            store.edit { prefs ->
                val entry = SyncLogEntry(System.currentTimeMillis() / 1000, source, ok, message)
                prefs[SYNC_LOG] = SyncLog.decode(prefs[SYNC_LOG]).add(entry).encode()
            }
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        var nextLang: com.kuswa.clashtimer.core.AppLanguage? = null
        store.edit { prefs ->
            val next = transform(AppSettings.decode(prefs[SETTINGS]))
            prefs[SETTINGS] = next.encode()
            nextLang = next.language
        }
        nextLang?.let { LocaleController.setLanguage(appContext, it) }
    }

    /** Names and icons the player added on the "Unknown items" screen (all accounts share them). */
    val userItems: Flow<UserItems> = store.data.map { UserItems.decode(it[USER_ITEMS]) }.distinctUntilChanged()

    suspend fun currentUserItems(): UserItems = userItems.first()

    suspend fun updateUserItems(transform: (UserItems) -> UserItems) {
        store.edit { prefs -> prefs[USER_ITEMS] = transform(UserItems.decode(prefs[USER_ITEMS])).encode() }
    }

    val widgetConfigs: Flow<WidgetConfigs> = store.data.map { WidgetConfigs.decode(it[WIDGET_CONFIGS]) }.distinctUntilChanged()
    val libraryFavorites: Flow<com.kuswa.clashtimer.core.LibraryFavorites> =
        store.data.map { com.kuswa.clashtimer.core.LibraryFavorites.decode(it[LIBRARY_FAVORITES]) }.distinctUntilChanged()

    suspend fun updateLibraryFavorites(
        transform: (com.kuswa.clashtimer.core.LibraryFavorites) -> com.kuswa.clashtimer.core.LibraryFavorites,
    ) {
        store.edit { prefs ->
            val current = com.kuswa.clashtimer.core.LibraryFavorites.decode(prefs[LIBRARY_FAVORITES])
            prefs[LIBRARY_FAVORITES] = transform(current).encode()
        }
    }

    suspend fun currentWidgetConfigs(): WidgetConfigs = widgetConfigs.first()

    suspend fun updateWidgetConfigs(transform: (WidgetConfigs) -> WidgetConfigs) {
        store.edit { prefs -> prefs[WIDGET_CONFIGS] = transform(WidgetConfigs.decode(prefs[WIDGET_CONFIGS])).encode() }
    }

    val eventsMeta: Flow<EventsMetaResponse?> =
        store.data.map { EventsMetaResponse.decode(it[EVENTS_META]) }.distinctUntilChanged()

    suspend fun currentEventsMeta(): EventsMetaResponse? = eventsMeta.first()

    suspend fun saveEventsMeta(meta: EventsMetaResponse) {
        store.edit { prefs -> prefs[EVENTS_META] = meta.encode() }
    }

    val personalVault: Flow<com.kuswa.clashtimer.core.PersonalVault> =
        store.data.map { com.kuswa.clashtimer.core.PersonalVault.decode(it[PERSONAL_VAULT]) }.distinctUntilChanged()

    suspend fun currentPersonalVault(): com.kuswa.clashtimer.core.PersonalVault = personalVault.first()

    suspend fun updatePersonalVault(
        transform: (com.kuswa.clashtimer.core.PersonalVault) -> com.kuswa.clashtimer.core.PersonalVault,
    ) {
        store.edit { prefs ->
            val cur = com.kuswa.clashtimer.core.PersonalVault.decode(prefs[PERSONAL_VAULT])
            prefs[PERSONAL_VAULT] = transform(cur).encode()
        }
    }

    val chronicles: Flow<com.kuswa.clashtimer.core.VillageChronicleStore> =
        store.data.map { com.kuswa.clashtimer.core.VillageChronicleStore.decode(it[CHRONICLES]) }.distinctUntilChanged()

    suspend fun currentChronicles(): com.kuswa.clashtimer.core.VillageChronicleStore = chronicles.first()

    suspend fun updateChronicles(
        transform: (com.kuswa.clashtimer.core.VillageChronicleStore) -> com.kuswa.clashtimer.core.VillageChronicleStore,
    ) {
        store.edit { prefs ->
            val cur = com.kuswa.clashtimer.core.VillageChronicleStore.decode(prefs[CHRONICLES])
            prefs[CHRONICLES] = transform(cur).encode()
        }
    }

    val verifiedTags: Flow<Set<String>> =
        store.data.map { decodeTagSet(it[VERIFIED_TAGS]) }.distinctUntilChanged()

    suspend fun currentVerifiedTags(): Set<String> = verifiedTags.first()

    suspend fun addVerifiedTag(tag: String) {
        val clean = normalizePlayerTagKey(tag) ?: return
        store.edit { prefs ->
            val cur = decodeTagSet(prefs[VERIFIED_TAGS])
            prefs[VERIFIED_TAGS] = (cur + clean).joinToString(",")
        }
    }

    private fun decodeTagSet(raw: String?): Set<String> =
        raw?.split(',')?.mapNotNull { normalizePlayerTagKey(it) }?.toSet() ?: emptySet()

    suspend fun exportPersonalBackup(): com.kuswa.clashtimer.core.PersonalAssetBackup {
        val data = store.data.first()
        val accs = accountsOf(data)
        return com.kuswa.clashtimer.core.PersonalAssetBackup(
            exportedAt = System.currentTimeMillis() / 1000,
            vault = com.kuswa.clashtimer.core.PersonalVault.decode(data[PERSONAL_VAULT]),
            favorites = com.kuswa.clashtimer.core.LibraryFavorites.decode(data[LIBRARY_FAVORITES]),
            chronicles = com.kuswa.clashtimer.core.VillageChronicleStore.decode(data[CHRONICLES]),
            displayNames = accs.displayNames,
            userItems = UserItems.decode(data[USER_ITEMS]),
            verifiedTags = decodeTagSet(data[VERIFIED_TAGS]),
        )
    }

    /** Non-destructive merge: existing local data is never overwritten by an older backup. */
    suspend fun importPersonalBackup(backup: com.kuswa.clashtimer.core.PersonalAssetBackup) {
        store.edit { prefs ->
            val vault = com.kuswa.clashtimer.core.PersonalVault.decode(prefs[PERSONAL_VAULT]).mergeWith(backup.vault)
            prefs[PERSONAL_VAULT] = vault.encode()

            val chron = com.kuswa.clashtimer.core.VillageChronicleStore.decode(prefs[CHRONICLES]).mergeWith(backup.chronicles)
            prefs[CHRONICLES] = chron.encode()

            val curFav = com.kuswa.clashtimer.core.LibraryFavorites.decode(prefs[LIBRARY_FAVORITES])
            val mergedFav = curFav.copy(
                baseIds = curFav.baseIds + backup.favorites.baseIds,
                armyIds = curFav.armyIds + backup.favorites.armyIds,
                savedBases = curFav.savedBases + backup.favorites.savedBases.filter { b -> curFav.savedBases.none { it.id == b.id } },
                savedArmies = curFav.savedArmies + backup.favorites.savedArmies.filter { a -> curFav.savedArmies.none { it.id == a.id } },
            )
            prefs[LIBRARY_FAVORITES] = mergedFav.encode()

            val curItems = UserItems.decode(prefs[USER_ITEMS])
            prefs[USER_ITEMS] = curItems.copy(
                names = backup.userItems.names + curItems.names,
                icons = curItems.icons + backup.userItems.icons,
            ).encode()

            val curAccs = accountsOf(prefs)
            val mergedNames = backup.displayNames + curAccs.displayNames
            if (mergedNames != curAccs.displayNames) {
                prefs[ACCOUNTS] = curAccs.copy(displayNames = mergedNames).encode()
                prefs.remove(STATE)
            }

            val importedTags = backup.verifiedTags.mapNotNull { normalizePlayerTagKey(it) }
            prefs[VERIFIED_TAGS] = (decodeTagSet(prefs[VERIFIED_TAGS]) + importedTags).joinToString(",")
        }
    }

    private companion object {
        val PERSONAL_VAULT = stringPreferencesKey("personal_vault_json")
        val CHRONICLES = stringPreferencesKey("village_chronicles_json")
        val VERIFIED_TAGS = stringPreferencesKey("verified_tags")
        /** 1.0.x single state; read once for the migration, then removed. */
        val STATE = stringPreferencesKey("state_json")
        val ACCOUNTS = stringPreferencesKey("accounts_json")
        val SETTINGS = stringPreferencesKey("settings_json")
        val SYNC_LOG = stringPreferencesKey("sync_log_json")
        val USER_ITEMS = stringPreferencesKey("user_items_json")
        val WIDGET_CONFIGS = stringPreferencesKey("widget_configs_json")
        val LIBRARY_FAVORITES = stringPreferencesKey("library_favorites_json")
        val EVENTS_META = stringPreferencesKey("events_meta_json")
    }
}

/** Bundled `assets/names.json` + `assets/names_bb.json` + `assets/i18n/names_<lang>.json`. */
object Names {
    private val cache = java.util.concurrent.ConcurrentHashMap<AppLanguage, NameMap>()
    @Volatile private var baseEn: Map<Int, String>? = null
    @Volatile private var overridesEn: Map<Int, String>? = null

    private fun ensureBase(context: Context): Pair<Map<Int, String>, Map<Int, String>> {
        val b = baseEn
        val o = overridesEn
        if (b != null && o != null) return b to o
        return synchronized(this) {
            val assets = context.applicationContext.assets
            val curB = baseEn ?: run {
                val generated = assets.open("names.json").bufferedReader().use { it.readText() }
                val bbNames = runCatching { assets.open("names_bb.json").bufferedReader().use { it.readText() } }.getOrNull()
                (NameMap.parse(generated) + (bbNames?.let(NameMap::parse) ?: emptyMap())).also { baseEn = it }
            }
            val curO = overridesEn ?: run {
                val ovText = runCatching { assets.open("names_overrides.json").bufferedReader().use { it.readText() } }.getOrNull()
                (ovText?.let(NameMap::parse) ?: emptyMap()).also { overridesEn = it }
            }
            curB to curO
        }
    }

    /** Bundled names for [lang] (using official Supercell translations in `assets/i18n/`). */
    fun get(context: Context, lang: AppLanguage = LocaleController.resolvedLanguage(context)): NameMap {
        val normalized = if (lang == AppLanguage.SYSTEM) LocaleController.resolvedLanguage(context) else lang
        cache[normalized]?.let { return it }
        return synchronized(this) {
            cache[normalized]?.let { return it }
            val (base, ov) = ensureBase(context)
            val assets = context.applicationContext.assets
            val map = if (normalized == AppLanguage.EN) {
                NameMap(base, ov)
            } else {
                val code = normalized.cocCode?.lowercase(java.util.Locale.ROOT)
                val i18nText = code?.let { c ->
                    runCatching { assets.open("i18n/names_$c.json").bufferedReader().use { it.readText() } }.getOrNull()
                } ?: if (normalized == AppLanguage.ZH_CN) {
                    runCatching { assets.open("names_zh.json").bufferedReader().use { it.readText() } }.getOrNull()
                } else null
                if (i18nText != null) {
                    NameMap(base + ov, NameMap.parse(i18nText))
                } else {
                    NameMap(base, ov)
                }
            }
            cache[normalized] = map
            map
        }
    }

    /** Backwards-compatible boolean selector overload. */
    fun get(context: Context, zh: Boolean): NameMap =
        get(context, if (zh) AppLanguage.ZH_CN else AppLanguage.EN)

    /** What the widget shows: bundled names with the player's own names on top. */
    suspend fun load(context: Context): NameMap =
        get(context).withUser(StateRepository(context).currentUserItems().names)
}

/**
 * Bundled `assets/i18n/extra_names_<coc>.json` mapping lowercase English Clash entity names
 * (War Leagues, Capital Districts, Achievements, Heroes, Equipment, Troops, Spells, Pets, Squads)
 * to authentic per-locale translations across all 22 official languages.
 */
object ExtraNames {
    private val cache = mutableMapOf<AppLanguage, Map<String, String>>()
    private val json = Json { ignoreUnknownKeys = true }

    fun get(context: Context, lang: AppLanguage = LocaleController.resolvedLanguage(context)): Map<String, String> {
        val normalized = if (lang == AppLanguage.SYSTEM) LocaleController.resolvedLanguage(context) else lang
        cache[normalized]?.let { return it }
        return synchronized(this) {
            cache[normalized]?.let { return it }
            val code = (normalized.cocCode ?: "EN").lowercase(java.util.Locale.ROOT)
            val parsed = runCatching {
                context.applicationContext.assets.open("i18n/extra_names_$code.json").bufferedReader().use {
                    json.decodeFromString<Map<String, String>>(it.readText())
                }
            }.getOrDefault(emptyMap())
            cache[normalized] = parsed
            parsed
        }
    }

    fun resolve(map: Map<String, String>, englishName: String?): String {
        val raw = englishName?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val key = raw.lowercase(java.util.Locale.US)
        return map[key]?.takeIf { it.isNotBlank() } ?: raw
    }
}

/** Bundled `assets/upgrade_times.json` + `assets/upgrade_times_bb.json` (full upgrade durations), loaded once. */
object Times {
    @Volatile private var cached: UpgradeTimes? = null

    fun get(context: Context): UpgradeTimes = cached ?: synchronized(this) {
        val assets = context.applicationContext.assets
        cached ?: runCatching {
            val home = assets.open("upgrade_times.json").bufferedReader().use { UpgradeTimes.fromJson(it.readText()) }
            val bb = runCatching {
                assets.open("upgrade_times_bb.json").bufferedReader().use { UpgradeTimes.fromJson(it.readText()) }
            }.getOrDefault(UpgradeTimes.EMPTY)
            home.merge(bb)
        }.getOrDefault(UpgradeTimes.EMPTY).also { cached = it }
    }
}
