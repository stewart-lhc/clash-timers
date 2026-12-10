package com.kuswa.clashtimer.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ShareArtAssetsTest {

    private fun resolveShareArtDir(): File {
        val candidates = listOf(
            File("src/main/assets/share_art"),
            File("app/src/main/assets/share_art"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate share_art asset directory from ${File(".").absolutePath}")
    }

    @Test
    fun allShareArtWebpAssetsExistAndHaveValidWebpHeaders() {
        val dir = resolveShareArtDir()
        val expectedKeys = listOf(
            ShareCardTheme.ART_BG_WAR,
            ShareCardTheme.ART_BG_VILLAGE,
            ShareCardTheme.ART_BG_CWL,
            ShareCardTheme.ART_BG_LEGEND,
            ShareCardTheme.ART_BG_TACTICS,
            ShareCardTheme.ART_VS_CLASH,
            ShareCardTheme.ART_STAR_GOLD,
            ShareCardTheme.ART_STAR_EMPTY,
            ShareCardTheme.ART_CROWN_GOLD,
            ShareCardTheme.ART_CORNER_GOLD,
            ShareCardTheme.ART_QR_GITHUB,
        )

        for (key in expectedKeys) {
            val file = File(dir, "$key.webp")
            assertTrue("Missing asset ${file.path}", file.isFile)
            val bytes = file.readBytes()
            val minBytes = if (key == ShareCardTheme.ART_QR_GITHUB) 128 else 512
            assertTrue("Asset ${file.name} is too small (${bytes.size} B)", bytes.size > minBytes)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBP", String(bytes, 8, 4, Charsets.US_ASCII))
        }
    }
}
