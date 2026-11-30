package de.basecore.klangkiste2

import de.basecore.klangkiste2.core.CrashReportStore
import de.basecore.klangkiste2.core.ErrorKind
import de.basecore.klangkiste2.core.ErrorLog
import de.basecore.klangkiste2.core.ErrorMessages
import de.basecore.klangkiste2.core.ErrorReportRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ErrorReportingTest {

    @Test
    fun missingAudioHasNextStep() {
        val report = ErrorMessages.missingAudio()
        assertTrue(report.nextStep.contains("verknüpfen"))
        assertEquals("Fehlende Audiodatei", report.title)
    }

    @Test
    fun importAndPlaybackReportsHaveNextStep() {
        val imp = ErrorMessages.importFailed("Datei kann nicht geöffnet werden")
        val play = ErrorMessages.playbackFailed("Source error")
        assertEquals("Import fehlgeschlagen", imp.title)
        assertEquals("Wiedergabefehler", play.title)
        assertTrue(imp.nextStep.isNotBlank())
        assertTrue(play.nextStep.isNotBlank())
    }

    @Test
    fun invalidInputNamesFieldAndReason() {
        val report = ErrorMessages.invalidInput("Schlaf-Timer", "Bitte Minuten eingeben.")
        assertTrue(report.userMessage.contains("Schlaf-Timer"))
        assertTrue(report.userMessage.contains("Minuten"))
    }

    @Test
    fun redactorRemovesSensitiveData() {
        val input = "token=abc123 pin=4321 nfc_id=04:A3:B2 file:///data/user/0/app/files/audio.mp3 /storage/emulated/0/Hörspiele/x.mp3"
        val out = ErrorReportRedactor.redact(input)
        listOf("abc123", "4321", "04:A3:B2", "/data/user/0", "/storage/emulated").forEach { assertFalse(it, out.contains(it)) }
        assertTrue(out.contains("[ENTFERNT]"))
    }

    @Test
    fun logIsRedactedAndLimited() {
        ErrorLog.clear()
        repeat(80) { ErrorLog.add("Eintrag $it token=geheim$it") }
        val snap = ErrorLog.snapshot()
        assertEquals(50, snap.lines().size)
        assertFalse(snap.contains("geheim"))
    }

    @Test
    fun reportTextContainsContextButNoSecrets() {
        val report = ErrorMessages.importFailed("pin=9999 nfc_id=04A3").copy(logText = "token=xyz", lastAction = "Import gestartet", screen = "Elternbereich", freeStorageBytes = 1048576L, trackCount = 5)
        val text = report.buildReportText("2.0.0")
        assertFalse(text.contains("9999"))
        assertFalse(text.contains("xyz"))
        assertTrue(text.contains("Import gestartet"))
        assertTrue(text.contains("Elternbereich"))
        assertTrue(text.contains("**Anzahl Titel:** 5"))
        assertTrue(text.contains("Log (bereinigt)"))
    }

    @Test
    fun crashReportRoundTrip() {
        val dir = File.createTempFile("crashtest", "").parentFile!!
        val report = ErrorMessages.crash("NullPointerException at line 42", "log line").copy(lastAction = "Wiedergabe gestartet", screen = "Kindermodus", freeStorageBytes = 2048L, trackCount = 3)
        CrashReportStore.save(dir, report)
        val loaded = CrashReportStore.load(dir)
        assertNotNull(loaded)
        assertEquals(ErrorKind.CRASH, loaded!!.kind)
        assertEquals("Wiedergabe gestartet", loaded.lastAction)
        assertEquals("Kindermodus", loaded.screen)
        assertEquals(3, loaded.trackCount)
        assertEquals(2048L, loaded.freeStorageBytes)
        CrashReportStore.clear(dir)
    }
}
