package com.kuswa.clashtimer.core

import com.kuswa.clashtimer.data.ExtraNames
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class LocalizationCompletenessTest {

    private fun resolveAppDir(): File = listOf(
        File("src/main"),
        File("app/src/main"),
    ).firstOrNull { it.isDirectory }
        ?: error("Cannot locate app/src/main from ${File(".").absolutePath}")

    @Test
    fun all22LocalesHaveResCoreStringsAndDictionaries() {
        val mainDir = resolveAppDir()
        val assetsI18n = File(mainDir, "assets/i18n")
        val termsMap = OfficialGameTerms.parseAll(File(assetsI18n, "game_terms.json").readText())
        val bundlesMap = CoreStringBundle.parseAll(File(assetsI18n, "core_strings.json").readText())

        val valuesDirs = mapOf(
            "EN" to "values",
            "CN" to "values-zh-rCN",
            "CNT" to "values-zh-rTW",
            "JP" to "values-ja",
            "KR" to "values-ko",
            "FR" to "values-fr",
            "DE" to "values-de",
            "ES" to "values-es",
            "IT" to "values-it",
            "PT" to "values-pt",
            "RU" to "values-ru",
            "TR" to "values-tr",
            "NL" to "values-nl",
            "NO" to "values-nb",
            "FI" to "values-fi",
            "PL" to "values-pl",
            "AR" to "values-ar",
            "FA" to "values-fa",
            "ID" to "values-in",
            "MS" to "values-ms",
            "VI" to "values-vi",
            "TH" to "values-th",
        )

        val enKeys = Regex("""<string name="([^"]+)">""")
            .findAll(File(mainDir, "res/values/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()
        assertTrue("Expected >= 500 UI keys in en strings.xml, got ${enKeys.size}", enKeys.size >= 500)

        val rawPlaceholders = Regex("""\{[a-zA-Z_]+\}""")
        for (lang in AppLanguage.supported) {
            val code = lang.cocCode!!
            val dirName = valuesDirs[code] ?: error("No res values mapping for $code")
            val stringsXml = File(mainDir, "res/$dirName/strings.xml")
            assertTrue("Missing $stringsXml", stringsXml.isFile)
            val langKeys = Regex("""<string name="([^"]+)">""")
                .findAll(stringsXml.readText())
                .map { it.groupValues[1] }
                .toSet()
            assertTrue("$code missing UI keys: ${enKeys - langKeys}", langKeys.containsAll(enKeys))

            val namesFile = File(assetsI18n, "names_${code.lowercase(Locale.ROOT)}.json")
            val extraFile = File(assetsI18n, "extra_names_${code.lowercase(Locale.ROOT)}.json")
            assertTrue("Missing $namesFile", namesFile.isFile)
            assertTrue("Missing $extraFile", extraFile.isFile)
            val extraMap = Json.decodeFromString<Map<String, String>>(extraFile.readText())
            assertTrue("$code extra_names should have >= 200 entries", extraMap.size >= 200)
            assertTrue("$code ExtraNames.resolve should localize Barbarian King", ExtraNames.resolve(extraMap, "Barbarian King").isNotBlank())
            val electroName = ExtraNames.resolve(extraMap, "Electro League 32")
            assertTrue("$code ExtraNames.resolve should localize Electro League 32", electroName.isNotBlank())
            if (code == "CN") {
                org.junit.Assert.assertEquals("雷龙联赛32", electroName)
            }

            val terms = termsMap[code] ?: error("Missing game_terms for $code")
            val bundle = bundlesMap[code] ?: error("Missing core_strings for $code")
            val cs = LocalizedCoreStrings(lang, lang.toLocale(), terms, bundle)

            val samples = listOf(
                cs.formatDurationShort(3665L),
                cs.formatShortTimeLeft(90000L),
                cs.formatCompactNumber(125_000L),
                cs.roleLabel("coLeader"),
                cs.thShort(17),
                cs.bhShort(10),
                cs.syncFailureCodeMessage(SyncFailureCode.PARSE_ERROR),
            )
            for (s in samples) {
                assertTrue("$code formatted sample must be non-blank", s.isNotBlank())
                assertFalse("$code sample leaked placeholder: $s", rawPlaceholders.containsMatchIn(s))
            }
        }
    }
}
