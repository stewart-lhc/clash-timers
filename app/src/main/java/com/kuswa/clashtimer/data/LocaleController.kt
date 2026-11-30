package com.kuswa.clashtimer.data

import android.content.Context
import android.content.res.Configuration
import com.kuswa.clashtimer.core.AppLanguage
import com.kuswa.clashtimer.core.ChineseCoreStrings
import com.kuswa.clashtimer.core.CoreStrings
import com.kuswa.clashtimer.core.EnglishCoreStrings
import java.util.Locale

/**
 * Persists [AppLanguage] in synchronous SharedPreferences so [Activity.attachBaseContext],
 * [WidgetRenderer], and [Notifier] can apply the chosen locale without blocking on DataStore.
 */
object LocaleController {
    private const val PREFS = "clash_locale"
    private const val KEY = "app_language"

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

    fun resolveLocale(context: Context): Locale = when (getLanguage(context)) {
        AppLanguage.ZH_CN -> Locale.SIMPLIFIED_CHINESE
        AppLanguage.EN -> Locale.ENGLISH
        AppLanguage.SYSTEM -> {
            val sys = context.applicationContext.resources.configuration.locales[0] ?: Locale.getDefault()
            if (sys.language.equals("zh", ignoreCase = true)) Locale.SIMPLIFIED_CHINESE else sys
        }
    }

    fun isChinese(context: Context): Boolean = resolveLocale(context).language.equals("zh", ignoreCase = true)

    fun coreStrings(context: Context): CoreStrings =
        if (isChinese(context)) ChineseCoreStrings else EnglishCoreStrings

    fun wrap(base: Context): Context {
        val lang = getLanguage(base)
        if (lang == AppLanguage.SYSTEM) return base
        val locale = resolveLocale(base)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
