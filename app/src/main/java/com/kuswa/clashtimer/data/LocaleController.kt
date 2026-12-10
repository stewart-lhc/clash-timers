package com.kuswa.clashtimer.data

import android.content.Context
import android.content.res.Configuration
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.ChineseCoreStrings
import com.kuswa.clashtimer.core.CoreStringBundle
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.EnglishCoreStrings
import com.kuswa.clashtimer.core.LocalizedCoreStrings
import com.kuswa.clashtimer.core.OfficialGameTerms
import java.util.Locale

/**
 * Persists [AppLanguage] in synchronous SharedPreferences so [Activity.attachBaseContext],
 * [WidgetRenderer], and [Notifier] can apply any of the 22 official Clash of Clans locales
 * without blocking on DataStore.
 */
object LocaleController {
    private const val PREFS = "clash_locale"
    private const val KEY = "app_language"

    @Volatile private var termsCache: Map<String, OfficialGameTerms>? = null
    @Volatile private var coreStringsCache: Map<String, CoreStringBundle>? = null

    fun getLanguage(context: Context): AppLanguage {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
        return AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.SYSTEM
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, language.name)
            .apply()
    }

    fun resolvedLanguage(context: Context): AppLanguage = when (val pref = getLanguage(context)) {
        AppLanguage.SYSTEM -> {
            val sys = context.applicationContext.resources.configuration.locales[0] ?: Locale.getDefault()
            AppLanguage.fromLocale(sys)
        }
        else -> pref
    }

    fun resolveLocale(context: Context): Locale = when (val pref = getLanguage(context)) {
        AppLanguage.SYSTEM -> {
            val resolved = resolvedLanguage(context)
            resolved.toLocale()
        }
        else -> pref.toLocale()
    }

    fun isChinese(context: Context): Boolean = when (resolvedLanguage(context)) {
        AppLanguage.ZH_CN, AppLanguage.ZH_TW -> true
        else -> false
    }

    private fun loadTerms(context: Context): Map<String, OfficialGameTerms> {
        termsCache?.let { return it }
        return synchronized(this) {
            termsCache ?: runCatching {
                context.applicationContext.assets.open("i18n/game_terms.json").bufferedReader().use {
                    OfficialGameTerms.parseAll(it.readText())
                }
            }.getOrDefault(emptyMap()).also { termsCache = it }
        }
    }

    private fun loadCoreBundles(context: Context): Map<String, CoreStringBundle> {
        coreStringsCache?.let { return it }
        return synchronized(this) {
            coreStringsCache ?: runCatching {
                context.applicationContext.assets.open("i18n/core_strings.json").bufferedReader().use {
                    CoreStringBundle.parseAll(it.readText())
                }
            }.getOrDefault(emptyMap()).also { coreStringsCache = it }
        }
    }

    fun coreStrings(context: Context): CoreStrings {
        return when (val lang = resolvedLanguage(context)) {
            AppLanguage.EN -> EnglishCoreStrings
            AppLanguage.ZH_CN -> ChineseCoreStrings
            else -> {
                val code = lang.cocCode ?: "EN"
                val terms = loadTerms(context)[code] ?: OfficialGameTerms()
                val bundle = loadCoreBundles(context)[code] ?: CoreStringBundle()
                LocalizedCoreStrings(lang, lang.toLocale(), terms, bundle)
            }
        }
    }

    fun wrap(base: Context): Context {
        val lang = getLanguage(base)
        if (lang == AppLanguage.SYSTEM) return base
        val locale = lang.toLocale()
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
