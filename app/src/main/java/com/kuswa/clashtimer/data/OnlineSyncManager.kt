package com.kuswa.clashtimer.data

import android.content.Context
import com.kuswa.clashtimer.core.OnlineAccountSnapshot
import com.kuswa.clashtimer.widget.WidgetUpdater
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Coordinates refreshing online Supercell API data into DataStore [Accounts]
 * and triggering badge pre-caching + widget redraws.
 */
object OnlineSyncManager {

    const val ERROR_CODE_API_KEY_NOT_CONFIGURED = "API_KEY_NOT_CONFIGURED"
    const val ERROR_CODE_CN_NOT_FOUND = "CN_OR_NOT_FOUND"
    const val ERROR_CODE_MAINTENANCE = "MAINTENANCE"
    const val ERROR_CODE_NETWORK = "NETWORK_ERROR"

    suspend fun refreshAccount(
        context: Context,
        tag: String,
        force: Boolean = false,
        refreshWidget: Boolean = true,
    ): OnlineFetchResult {
        val app = context.applicationContext
        val repo = StateRepository(app)
        val settings = repo.currentSettings()
        if (!settings.online.enabled) {
            return OnlineFetchResult.NetworkError(ERROR_CODE_NETWORK)
        }

        val result = OnlineApiClient.fetchBundle(tag, settings.online, forceRefresh = force)
        when (result) {
            is OnlineFetchResult.Success -> {
                val snap = result.snapshot
                repo.updateAccounts { accounts ->
                    accounts.update(tag) { before ->
                        before.copy(online = snap, onlineSyncError = null)
                    } to Unit
                }
                precacheBadges(app, snap)
                refreshEventsMetaIfNeeded(app, repo, settings.online, force)
                if (refreshWidget) {
                    runCatching { WidgetUpdater.updateForAccount(app, tag, "online") }
                }
            }
            is OnlineFetchResult.ApiKeyNotConfigured -> {
                repo.updateAccounts { accounts ->
                    accounts.update(tag) { it.copy(onlineSyncError = "$ERROR_CODE_API_KEY_NOT_CONFIGURED:${result.whitelistIp}") } to Unit
                }
            }
            is OnlineFetchResult.PlayerNotFoundCnHint -> {
                repo.updateAccounts { accounts ->
                    accounts.update(tag) { it.copy(onlineSyncError = ERROR_CODE_CN_NOT_FOUND) } to Unit
                }
            }
            is OnlineFetchResult.Maintenance -> {
                repo.updateAccounts { accounts ->
                    accounts.update(tag) { it.copy(onlineSyncError = ERROR_CODE_MAINTENANCE) } to Unit
                }
            }
            is OnlineFetchResult.NetworkError -> {
                repo.updateAccounts { accounts ->
                    accounts.update(tag) { it.copy(onlineSyncError = ERROR_CODE_NETWORK) } to Unit
                }
            }
        }
        return result
    }

    suspend fun refreshAllStale(
        context: Context,
        force: Boolean = false,
    ): Int {
        val app = context.applicationContext
        val repo = StateRepository(app)
        val settings = repo.currentSettings()
        if (!settings.online.enabled) return 0

        val accounts = repo.currentAccounts()
        val now = System.currentTimeMillis() / 1000
        val staleSec = settings.online.refreshIntervalMin.coerceAtLeast(5) * 60L

        val targets = accounts.orderedTags.filter { tag ->
            if (force) return@filter true
            val st = accounts.byTag[tag] ?: return@filter false
            val fetchedAt = st.online?.fetchedAt ?: return@filter true
            (now - fetchedAt) >= staleSec
        }
        if (targets.isEmpty()) return 0

        val gate = Semaphore(3)
        var succeeded = 0
        coroutineScope {
            val results = targets.map { tag ->
                async {
                    gate.withPermit {
                        refreshAccount(app, tag, force = force, refreshWidget = false)
                    }
                }
            }.awaitAll()
            succeeded = results.count { it is OnlineFetchResult.Success }
        }
        if (succeeded > 0) {
            runCatching { WidgetUpdater.updateAll(app, "online_batch") }
        }
        return succeeded
    }

    suspend fun refreshEventsMetaIfNeeded(
        context: Context,
        repo: StateRepository = StateRepository(context.applicationContext),
        onlineSettings: com.kuswa.clashtimer.core.OnlineSettings? = null,
        force: Boolean = false,
    ) {
        val settings = onlineSettings ?: repo.currentSettings().online
        if (!settings.enabled) return
        val existing = repo.currentEventsMeta()
        val now = System.currentTimeMillis() / 1000
        val needsUpgradeBackfill = existing != null &&
            existing.seasonalEvents.isEmpty() &&
            existing.news.none { !it.titleZh.isNullOrBlank() }
        if (!force && existing != null && !needsUpgradeBackfill && (now - existing.fetchedAt) < 6 * 3600L) return
        OnlineApiClient.fetchEventsMeta(
            context.applicationContext,
            settings,
            forceRefresh = force || needsUpgradeBackfill,
        ).onSuccess { meta -> repo.saveEventsMeta(meta) }
    }

    private suspend fun precacheBadges(context: Context, snap: OnlineAccountSnapshot) {
        runCatching {
            RemoteImageCache.getOrLoad(context, snap.player.clan?.badgeUrl)
            RemoteImageCache.getOrLoad(context, snap.player.leagueIconUrl)
            RemoteImageCache.getOrLoad(context, snap.war.opponentBadgeUrl)
        }
    }
}
