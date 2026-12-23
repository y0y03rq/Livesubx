package com.livetranslate.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExportFileNamingTest {
    @Test fun stripsOnlyFinalExtensionAndPreservesMeaningfulDots() {
        assertEquals("Interstellar.2014", ExportFileNaming.sanitizeBaseName("Interstellar.2014.mkv"))
    }

    @Test fun sanitizesIllegalCharactersAndEmptyNames() {
        assertEquals("A_B_C", ExportFileNaming.sanitizeBaseName("A:B/C"))
        assertEquals("Live-session", ExportFileNaming.sanitizeBaseName("..."))
    }

    @Test fun mapsLanguagePrefixes() {
        assertEquals("TH_Movie.Name.srt", ExportFileNaming.fileName("Movie.Name.mp4", "th"))
        assertEquals("JP_Movie.Name.srt", ExportFileNaming.fileName("Movie.Name.mp4", "ja"))
        assertEquals("ZH_Movie.Name.srt", ExportFileNaming.fileName("Movie.Name.mp4", "zh-CN"))
        assertEquals("KO_Movie.Name.srt", ExportFileNaming.fileName("Movie.Name.mp4", "ko"))
    }

    @Test fun supportsDisabledAndCustomPrefixes() {
        assertEquals("Movie.srt", ExportFileNaming.fileName("Movie.mp4", "th", prefixesEnabled = false))
        assertEquals("XX_Movie.srt", ExportFileNaming.fileName("Movie.mp4", "th", customPrefixes = mapOf("th" to "xx")))
    }

    @Test fun resolvesCollisionWithoutSilentOverwrite() {
        val names = setOf("TH_Movie.srt", "TH_Movie (2).srt")
        assertEquals("TH_Movie (3).srt", ExportFileNaming.resolveCollision("TH_Movie.srt", names, CollisionPolicy.APPEND_NUMBER))
        assertNull(ExportFileNaming.resolveCollision("TH_Movie.srt", names, CollisionPolicy.SKIP))
        assertEquals("TH_Movie.srt", ExportFileNaming.resolveCollision("TH_Movie.srt", names, CollisionPolicy.REPLACE))
    }
}
