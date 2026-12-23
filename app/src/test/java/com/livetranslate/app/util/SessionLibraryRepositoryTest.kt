package com.livetranslate.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SessionLibraryRepositoryTest {
    private fun context() = RuntimeEnvironment.getApplication()
    private fun clean() {
        File(context().filesDir, "session_library").deleteRecursively()
        File(context().filesDir, "history_cache").deleteRecursively()
    }

    @Test fun savesAndRestoresIndependentSessions() {
        clean()
        val first = SessionLibraryRepository.create("First", targetLanguageCode = "th")
            .copy(cues = listOf(SrtCue(1, 0, 1500, "hello", "สวัสดี")))
        val second = SessionLibraryRepository.create("Second", targetLanguageCode = "ja")
            .copy(cues = listOf(SrtCue(1, 100, 1800, "hello", "こんにちは")))
        SessionLibraryRepository.save(context(), first)
        SessionLibraryRepository.save(context(), second)
        val records = SessionLibraryRepository.list(context())
        assertEquals(2, records.size)
        assertEquals(setOf(first.id, second.id), records.map { it.id }.toSet())
        assertEquals("สวัสดี", SessionLibraryRepository.get(context(), first.id)?.cues?.single()?.translatedText)
    }

    @Test fun deleteAndClearOnlyAffectCacheRecords() {
        clean()
        val session = SessionLibraryRepository.create("Keep export")
            .copy(cues = listOf(SrtCue(1, 0, 1200, "a", "b")))
        SessionLibraryRepository.save(context(), session)
        val export = File(context().filesDir, "exported.srt").apply { writeText("export") }
        assertTrue(SessionLibraryRepository.delete(context(), session.id))
        assertTrue(export.exists())
        assertEquals(0, SessionLibraryRepository.clearAll(context()))
        assertFalse(File(context().filesDir, "session_library/${session.id}.json").exists())
    }

    @Test fun quarantinesCorruptRecordAndStillMigratesLegacyCache() {
        clean()
        val library = File(context().filesDir, "session_library").apply { mkdirs() }
        File(library, "broken.json").writeText("{not-valid-json")

        SrtExporter.startSession()
        SrtExporter.recordCue("legacy source", "legacy translation")
        assertTrue(SrtExporter.persist(context()))

        val sessions = SessionLibraryRepository.list(context())

        assertNotNull(sessions.firstOrNull { it.id == "legacy-last-session" })
        assertTrue(library.listFiles().orEmpty().any { it.name.contains(".corrupt-") })
        assertTrue(File(context().filesDir, "history_cache/last_session_cues.json").exists())
    }

    @Test fun repairRestoresNewestValidBackupWhenCanonicalIsCorrupt() {
        clean()
        val session = SessionLibraryRepository.create("Backup recovery")
            .copy(cues = listOf(SrtCue(1, 0, 1000, "source", "translation")))
        SessionLibraryRepository.save(context(), session)
        val library = File(context().filesDir, "session_library")
        val canonical = File(library, "${session.id}.json")
        val backup = File(library, "${session.id}.json.bak-test")
        canonical.copyTo(backup)
        canonical.writeText("{broken")

        val report = SessionLibraryRepository.repair(context())

        assertEquals(1, report.restored)
        assertEquals("translation", SessionLibraryRepository.get(context(), session.id)?.cues?.single()?.translatedText)
        assertFalse(backup.exists())
        assertTrue(library.listFiles().orEmpty().any { it.name.contains(".corrupt-") })
    }

    @Test fun repairRestoresValidInterruptedTempWhenCanonicalIsMissing() {
        clean()
        val session = SessionLibraryRepository.create("Temp recovery")
            .copy(cues = listOf(SrtCue(1, 0, 1000, "source", "restored")))
        SessionLibraryRepository.save(context(), session)
        val library = File(context().filesDir, "session_library")
        val canonical = File(library, "${session.id}.json")
        val temp = File(library, "${session.id}.json.tmp")
        canonical.copyTo(temp)
        canonical.delete()

        val report = SessionLibraryRepository.repair(context())

        assertEquals(1, report.restored)
        assertEquals("restored", SessionLibraryRepository.get(context(), session.id)?.cues?.single()?.translatedText)
        assertFalse(temp.exists())
    }


    @Test fun restoreSelectedSessionReplacesLatestExportCache() {
        clean()
        val first = listOf(SrtCue(1, 0, 1200, "old", "เก่า"))
        val restored = listOf(SrtCue(1, 100, 1500, "source one", "คำแปลหนึ่ง"), SrtCue(2, 1600, 2800, "source two", "คำแปลสอง"))
        SrtExporter.restore(context(), first)
        assertEquals("old", SrtExporter.loadCache(context()).single().sourceText)
        SrtExporter.restore(context(), restored)
        assertEquals(2, SrtExporter.loadCache(context()).size)
        assertEquals("source one", SrtExporter.loadCache(context()).first().sourceText)
        assertEquals("คำแปลสอง", SrtExporter.loadCache(context()).last().translatedText)
    }

    @Test fun zipContainsOriginalAndTranslationTracks() {
        val bytes = SessionExport.buildZip(listOf(SrtCue(1, 0, 1000, "hello", "สวัสดี")))
        val entries = mutableSetOf<String>()
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries += entry.name
                zip.closeEntry()
            }
        }
        assertEquals(setOf("original.srt", "translation.srt", "manifest.txt"), entries)
    }

    @Test fun migratesLegacyCacheWithoutRemovingIt() {
        clean()
        SrtExporter.startSession()
        SrtExporter.recordCue("source", "translation")
        assertTrue(SrtExporter.persist(context()))
        assertTrue(SessionLibraryRepository.migrateLegacy(context()))
        val migrated = SessionLibraryRepository.list(context())
        assertNotNull(migrated.firstOrNull { it.id == "legacy-last-session" })
        assertTrue(File(context().filesDir, "history_cache/last_session_cues.json").exists())
    }
}
