package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * In-app language preference. [SYSTEM] follows the Android device locale; all 22 official
 * Clash of Clans game languages map 1:1 to official Supercell translation tables.
 */
@Serializable
enum class AppLanguage(
    val cocCode: String?,
    val nativeName: String,
    val bcp47Tag: String?,
) {
    SYSTEM(null, "System", null),
    EN("EN", "English", "en"),
    ZH_CN("CN", "简体中文", "zh-CN"),
    ZH_TW("CNT", "繁體中文", "zh-TW"),
    JA("JP", "日本語", "ja"),
    KO("KR", "한국어", "ko"),
    FR("FR", "Français", "fr"),
    DE("DE", "Deutsch", "de"),
    ES("ES", "Español", "es"),
    IT("IT", "Italiano", "it"),
    PT("PT", "Português", "pt"),
    RU("RU", "Русский", "ru"),
    TR("TR", "Türkçe", "tr"),
    NL("NL", "Nederlands", "nl"),
    NO("NO", "Norsk", "nb"),
    FI("FI", "Suomi", "fi"),
    PL("PL", "Polski", "pl"),
    AR("AR", "العربية", "ar"),
    FA("FA", "فارسی", "fa"),
    ID("ID", "Bahasa Indonesia", "id"),
    MS("MS", "Bahasa Melayu", "ms"),
    VI("VI", "Tiếng Việt", "vi"),
    TH("TH", "ภาษาไทย", "th");

    fun toLocale(): Locale = bcp47Tag?.let(Locale::forLanguageTag) ?: Locale.getDefault()

    companion object {
        val supported: List<AppLanguage> get() = entries.filter { it != SYSTEM }

        fun fromCocCode(code: String): AppLanguage? =
            supported.firstOrNull { it.cocCode.equals(code, ignoreCase = true) }

        fun fromLocale(locale: Locale): AppLanguage {
            val lang = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            val script = locale.script
            return when (lang) {
                "zh" -> if (script.equals("Hant", ignoreCase = true) || country in setOf("TW", "HK", "MO")) {
                    ZH_TW
                } else {
                    ZH_CN
                }
                "ja" -> JA
                "ko" -> KO
                "fr" -> FR
                "de" -> DE
                "es" -> ES
                "it" -> IT
                "pt" -> PT
                "ru" -> RU
                "tr" -> TR
                "nl" -> NL
                "nb", "nn", "no" -> NO
                "fi" -> FI
                "pl" -> PL
                "ar" -> AR
                "fa" -> FA
                "id", "in" -> ID
                "ms" -> MS
                "vi" -> VI
                "th" -> TH
                else -> EN
            }
        }
    }
}
