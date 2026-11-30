package com.kuswa.clashtimer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class ChineseI18nTest {

    private val zhNames: NameMap by lazy {
        val en = NameMap.parse(SampleExports.file("src/main/assets/names.json", "app/src/main/assets/names.json").readText())
        val ov = NameMap.parse(SampleExports.file("src/main/assets/names_overrides.json", "app/src/main/assets/names_overrides.json").readText())
        val zh = NameMap.parse(SampleExports.file("src/main/assets/names_zh.json", "app/src/main/assets/names_zh.json").readText())
        NameMap(en + ov, zh)
    }

    @Test fun chineseDictionaryCoversEveryHomeAndTh19Entity() {
        val en = NameMap.parse(SampleExports.file("src/main/assets/names.json", "app/src/main/assets/names.json").readText())
        val ov = NameMap.parse(SampleExports.file("src/main/assets/names_overrides.json", "app/src/main/assets/names_overrides.json").readText())
        val zh = NameMap.parse(SampleExports.file("src/main/assets/names_zh.json", "app/src/main/assets/names_zh.json").readText())

        val missing = (en.keys + ov.keys).filterNot { it in zh }
        assertTrue("missing ZH keys: $missing", missing.isEmpty())
        assertEquals("小队兵营", zh[1000106])
        assertEquals("尖刺塔", zh[1000107])
        assertEquals("爆竹塔", zh[1000108])
        assertEquals("野蛮人弓箭手小队", zh[4000195])
        assertEquals("炼金术士", zh[93000003])
    }

    @Test fun chineseWidgetModelAndNoticesRenderCleanly() {
        val state = (SyncLogic.apply(AppState(), SampleExports.text("export_2.json")) as SyncLogic.Outcome.Synced).state
        val t0 = SampleExports.export2.timestamp
        val m = WidgetModelBuilder.build(
            state = state,
            settings = AppSettings(language = AppLanguage.ZH_CN),
            names = zhNames,
            times = SampleExports.times,
            now = t0 + 3600,
            zone = ZoneOffset.UTC,
            strings = ChineseCoreStrings,
        )
        assertEquals("首领 TH18", m.title)
        assertEquals("建筑工人 6/6", m.buildersLabel)
        assertEquals("同步于1小时前", m.footerRight)
        assertEquals("蛋糕投石机 伤害 → 8", m.builderRows.first().label)
        assertEquals("超级法师塔 (新)", m.builderRows.first { it.name == "超级法师塔" }.label)
        assertTrue(m.footerLeft.first().text.startsWith("学徒: "))

        val notice = FinishNotices.notice(SampleExports.export2.labJob!!, zhNames, ChineseCoreStrings)
        assertEquals("实验室研究完成", notice.title)
        assertEquals("飞龙 已升至 13 级。", notice.text)
    }

    @Test fun unknownIdFallbackDoesNotCrashAndFormatsCleanly() {
        val unknown = Job(JobCategory.BUILDER, JobSource.BUILDING, 1000999, 0, 1200, false)
        assertEquals("新建筑 (新)", zhNames.label(unknown, ChineseCoreStrings))
        assertEquals("未知项目 (#1000999)", ChineseCoreStrings.unknownItemWithId(1000999))
        assertFalse(zhNames.isKnown(unknown))
    }

    @Test fun appLanguageRoundTripsInSettings() {
        val s = AppSettings(language = AppLanguage.ZH_CN)
        assertEquals(s, AppSettings.decode(s.encode()))
        assertEquals(AppLanguage.SYSTEM, AppSettings.decode("{}").language)
    }
}
