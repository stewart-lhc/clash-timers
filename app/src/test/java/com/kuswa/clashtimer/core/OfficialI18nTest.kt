package com.kuswa.clashtimer.core

import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialI18nTest {

    private fun assetFile(relPath: String): File = listOf(
        File("src/main/assets/$relPath"),
        File("app/src/main/assets/$relPath"),
    ).firstOrNull { it.isFile }
        ?: error("Missing test asset: $relPath from cwd=${File(".").absolutePath}")

    @Test
    fun all22LanguagesRoundTripAndMetadata() {
        assertEquals(22, AppLanguage.supported.size)
        val codes = AppLanguage.supported.mapNotNull { it.cocCode }.toSet()
        assertEquals(22, codes.size)

        for (lang in AppLanguage.supported) {
            assertNotNull("${lang.name} cocCode", lang.cocCode)
            assertNotNull("${lang.name} bcp47Tag", lang.bcp47Tag)
            assertTrue("${lang.name} nativeName", lang.nativeName.isNotBlank())
            assertEquals(lang, AppLanguage.fromCocCode(lang.cocCode!!))

            val decoded = AppSettings.decode(AppSettings(language = lang).encode())
            assertEquals(lang, decoded.language)
        }
        assertEquals(AppLanguage.SYSTEM, AppSettings.decode(AppSettings(language = AppLanguage.SYSTEM).encode()).language)
    }

    @Test
    fun fromLocaleMapsAllSupportedAndLegacyCodes() {
        val cases = listOf(
            Locale.SIMPLIFIED_CHINESE to AppLanguage.ZH_CN,
            Locale.forLanguageTag("zh-Hans-CN") to AppLanguage.ZH_CN,
            Locale.TRADITIONAL_CHINESE to AppLanguage.ZH_TW,
            Locale.forLanguageTag("zh-Hant-HK") to AppLanguage.ZH_TW,
            Locale.JAPANESE to AppLanguage.JA,
            Locale.KOREAN to AppLanguage.KO,
            Locale.GERMAN to AppLanguage.DE,
            Locale.FRENCH to AppLanguage.FR,
            Locale.forLanguageTag("es-ES") to AppLanguage.ES,
            Locale.ITALIAN to AppLanguage.IT,
            Locale.forLanguageTag("pt-BR") to AppLanguage.PT,
            Locale.forLanguageTag("ru-RU") to AppLanguage.RU,
            Locale.forLanguageTag("tr-TR") to AppLanguage.TR,
            Locale.forLanguageTag("nl-NL") to AppLanguage.NL,
            Locale.forLanguageTag("nb-NO") to AppLanguage.NO,
            Locale.forLanguageTag("no-NO") to AppLanguage.NO,
            Locale.forLanguageTag("fi-FI") to AppLanguage.FI,
            Locale.forLanguageTag("pl-PL") to AppLanguage.PL,
            Locale.forLanguageTag("ar-SA") to AppLanguage.AR,
            Locale.forLanguageTag("fa-IR") to AppLanguage.FA,
            Locale.forLanguageTag("id-ID") to AppLanguage.ID,
            Locale("in", "ID") to AppLanguage.ID,
            Locale.forLanguageTag("ms-MY") to AppLanguage.MS,
            Locale.forLanguageTag("vi-VN") to AppLanguage.VI,
            Locale.forLanguageTag("th-TH") to AppLanguage.TH,
            Locale.US to AppLanguage.EN,
        )
        for ((locale, expected) in cases) {
            assertEquals("Locale ${locale.toLanguageTag()}", expected, AppLanguage.fromLocale(locale))
        }
    }

    @Test
    fun all22OfficialAssetDictionariesAndGameTermsLoad() {
        val termsByCode = OfficialGameTerms.parseAll(assetFile("i18n/game_terms.json").readText())
        assertEquals(22, termsByCode.size)

        for (lang in AppLanguage.supported) {
            val code = lang.cocCode!!
            val namesFile = assetFile("i18n/names_${code.lowercase(Locale.ROOT)}.json")
            val entries = NameMap.parse(namesFile.readText())
            assertTrue("Expected >= 240 entries for $code, got ${entries.size}", entries.size >= 240)

            val terms = termsByCode[code] ?: error("Missing game_terms for $code")
            assertTrue("$code town_hall", terms.town_hall.isNotBlank())
            assertTrue("$code builder_hall", terms.builder_hall.isNotBlank())
            assertTrue("$code laboratory", terms.laboratory.isNotBlank())
            assertTrue("$code goblin", terms.goblin.isNotBlank())
            assertTrue("$code helper_apprentice", terms.helper_apprentice.isNotBlank())
            assertTrue(
                "$code helper_apprentice must not contain literal line breaks",
                !terms.helper_apprentice.contains("\\n") && !terms.helper_apprentice.contains('\n'),
            )
            assertTrue(
                "$code entries must not contain literal line breaks",
                entries.values.none { it.contains("\\n") || it.contains('\n') },
            )
        }

        val spotChecks = mapOf(
            "EN" to ("Town Hall" to "Laboratory"),
            "CN" to ("大本营" to "实验室"),
            "CNT" to ("大本營" to "實驗室"),
            "JP" to ("タウンホール" to "ラボ"),
            "KR" to ("마을회관" to "연구소"),
            "DE" to ("Rathaus" to "Labor"),
            "FR" to ("Hôtel de ville" to "Laboratoire"),
            "ES" to ("Ayuntamiento" to "Laboratorio"),
            "AR" to ("قاعة المدينة" to "معمل"),
            "RU" to ("Ратуша" to "Лаборатория"),
        )
        for ((code, expected) in spotChecks) {
            val terms = termsByCode[code]!!
            assertEquals("$code town_hall", expected.first, terms.town_hall)
            assertEquals("$code laboratory", expected.second, terms.laboratory)
        }
    }

    @Test
    fun craftedModuleTitleDeduplicatesLeadingDefenseName() {
        val cnMap = NameMap(NameMap.parse(assetFile("i18n/names_cn.json").readText()))
        val enMap = NameMap(NameMap.parse(assetFile("i18n/names_en.json").readText()))
        val moduleJob = Job(
            category = JobCategory.BUILDER,
            source = JobSource.MODULE,
            dataId = 102000040,
            currentLevel = 1,
            remainingAtT0 = 3600L,
            helperLinked = false,
            parentDataId = 103000013,
        )
        val cnTitle = cnMap.title(moduleJob)
        val cnDefense = cnMap.name(103000013, ItemKind.BUILDING)
        val cnModule = cnMap.name(102000040, ItemKind.MODULE)
        assertTrue("Expected CN module '$cnModule' to match title '$cnTitle'", cnTitle == cnModule || cnTitle == "$cnDefense $cnModule")
        assertTrue("Must not repeat '$cnDefense' twice in '$cnTitle'", !cnTitle.startsWith("$cnDefense $cnDefense"))

        val fakePrefixed = NameMap(mapOf(103000013 to "蛋糕投掷器", 102000040 to "蛋糕投掷器伤害"))
        assertEquals("蛋糕投掷器伤害", fakePrefixed.title(moduleJob))

        val enDefense = enMap.name(103000013, ItemKind.BUILDING)
        val enModule = enMap.name(102000040, ItemKind.MODULE)
        if (!enModule.startsWith(enDefense, ignoreCase = true)) {
            assertEquals("$enDefense $enModule", enMap.title(moduleJob))
        }
    }
}
