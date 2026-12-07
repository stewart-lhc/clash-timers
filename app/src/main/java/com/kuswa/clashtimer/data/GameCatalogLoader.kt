package com.kuswa.clashtimer.data

import android.content.Context
import com.kuswa.clashtimer.core.GameCatalog

/** Loads and caches `assets/game_catalog.json` once per process. */
object GameCatalogLoader {
    @Volatile
    private var cached: GameCatalog? = null

    fun get(context: Context): GameCatalog = cached ?: synchronized(this) {
        cached ?: runCatching {
            context.applicationContext.assets.open("game_catalog.json")
                .bufferedReader()
                .use { GameCatalog.fromJson(it.readText()) }
        }.getOrDefault(GameCatalog.EMPTY).also { cached = it }
    }
}
