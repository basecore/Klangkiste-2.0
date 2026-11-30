package de.basecore.klangkiste2.core

import android.os.Build
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

enum class ErrorKind(val childTitle: String, val parentTitle: String) {
    MISSING_AUDIO("Hier fehlt die Audiodatei.", "Fehlende Audiodatei"),
    INVALID_INPUT("Das passt noch nicht.", "Ungültige Eingabe"),
    IMPORT_FAILED("Das hat leider nicht geklappt.", "Import fehlgeschlagen"),
    PLAYBACK_FAILED("Das Hörspiel spielt gerade nicht.", "Wiedergabefehler"),
    CRASH("Die App hat leider einen Fehler gemacht.", "App-Absturz"),
    MANUAL("Fehler melden.", "Fehler melden"),
    GENERIC("Da ist etwas schiefgegangen.", "Unerwarteter Fehler")
}

data class ErrorReport(
    val kind: ErrorKind,
    val userMessage: String,
    val nextStep: String,
    val technicalDetail: String = "",
    val logText: String = "",
    val lastAction: String = "",
    val screen: String = "",
    val freeStorageBytes: Long = -1L,
    val trackCount: Int = -1,
    val createdAt: Long = System.currentTimeMillis()
) {
    val title: String get() = kind.parentTitle

    fun buildReportText(appVersion: String): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.GERMANY).format(Date(createdAt))
        val parts = mutableListOf(
            "## Fehlerbericht",
            "",
            "**Art:** ${kind.parentTitle}",
            "**Zeit:** $time",
            "**App-Version:** $appVersion",
            "**Android-Version:** ${Build.VERSION.RELEASE}",
            "**Gerät:** ${Build.MANUFACTURER} ${Build.MODEL}",
            "**Letzte Aktion:** ${lastAction.ifBlank { "unbekannt" }}",
            "**Bereich:** ${screen.ifBlank { "unbekannt" }}"
        )
        if (freeStorageBytes >= 0) parts += "**Freier App-Speicher:** ${freeStorageBytes / 1024 / 1024} MB"
        if (trackCount >= 0) parts += "**Anzahl Titel:** $trackCount"
        parts += listOf("", "### Was ist passiert?", userMessage, "", "### Eigene Beschreibung / Schritte", "(bitte ergänzen)")
        if (technicalDetail.isNotBlank()) parts += listOf("", "### Technische Details", "```", ErrorReportRedactor.redact(technicalDetail), "```")
        if (logText.isNotBlank()) parts += listOf("", "### Log (bereinigt)", "```", ErrorReportRedactor.redact(logText), "```")
        return parts.joinToString("\n")
    }
}

object ErrorMessages {
    fun missingAudio(): ErrorReport = ErrorReport(
        kind = ErrorKind.MISSING_AUDIO,
        userMessage = "Für diesen Titel ist keine Audiodatei hinterlegt oder die Datei ist nicht mehr erreichbar.",
        nextStep = "Öffne im Elternbereich „Fehlende Audiodateien verknüpfen“ und wähle den Ordner mit der Audiodatei."
    )

    fun invalidInput(field: String, reason: String): ErrorReport = ErrorReport(
        kind = ErrorKind.INVALID_INPUT,
        userMessage = "Die Eingabe im Feld „$field“ ist ungültig: $reason",
        nextStep = "Bitte korrigiere die Eingabe und versuche es erneut."
    )

    fun importFailed(detail: String): ErrorReport = ErrorReport(
        kind = ErrorKind.IMPORT_FAILED,
        userMessage = "Der Import konnte nicht abgeschlossen werden. Eine Datei ist möglicherweise nicht lesbar, nicht erreichbar oder der Speicherplatz reicht nicht.",
        nextStep = "Prüfe, ob die Dateien noch vorhanden sind, und starte den Import erneut. Bleibt das Problem, erstelle einen Fehlerbericht.",
        technicalDetail = detail
    )

    fun playbackFailed(detail: String): ErrorReport = ErrorReport(
        kind = ErrorKind.PLAYBACK_FAILED,
        userMessage = "Das Hörspiel konnte nicht abgespielt werden. Die Audiodatei ist möglicherweise beschädigt, nicht mehr erreichbar oder wird nicht unterstützt.",
        nextStep = "Prüfe im Elternbereich, ob die Audiodatei noch vorhanden ist, und verknüpfe sie bei Bedarf erneut.",
        technicalDetail = detail
    )

    fun crash(detail: String, log: String = ""): ErrorReport = ErrorReport(
        kind = ErrorKind.CRASH,
        userMessage = "Die App ist unerwartet abgestürzt.",
        nextStep = "Starte die App neu. Der Absturzbericht wurde lokal gespeichert und kann beim nächsten Start angesehen werden.",
        technicalDetail = detail,
        logText = log
    )

    fun generic(detail: String): ErrorReport = ErrorReport(
        kind = ErrorKind.GENERIC,
        userMessage = "Es ist ein unerwarteter Fehler aufgetreten.",
        nextStep = "Starte die App neu oder melde den Fehler.",
        technicalDetail = detail
    )

    fun manual(): ErrorReport = ErrorReport(
        kind = ErrorKind.MANUAL,
        userMessage = "Du möchtest einen Fehler oder ein Problem melden.",
        nextStep = "Beschreibe kurz, was du getan hast und was nicht funktioniert hat."
    )
}

object ErrorReportRedactor {
    private val patterns = listOf(
        Regex("(?i)(authorization|bearer|token|api[_-]?key|password|passwort|pin)\\s*[:=]\\s*\\S+"),
        Regex("(?i)nfc[\\s_-]*(?:id|uid)\\s*[:=]\\s*[0-9a-f:\\-]+"),
        Regex("(?i)(?:content://|file://)[^\\s\"']+"),
        Regex("(?i)(?:/data/(?:user|data)|/storage/[^\\s/]+|/sdcard)[^\\s\"']*")
    )

    fun redact(text: String): String {
        var result = text
        patterns.forEach { result = result.replace(it, "[ENTFERNT]") }
        return result
    }
}

object ErrorLog {
    private const val MAX_LINES = 50
    private val lines = ArrayDeque<String>()

    @Synchronized
    fun add(entry: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date())
        lines.addLast("$time ${ErrorReportRedactor.redact(entry).take(300)}")
        while (lines.size > MAX_LINES) lines.removeFirst()
    }

    @Synchronized
    fun snapshot(): String = lines.joinToString("\n")

    @Synchronized
    fun clear() = lines.clear()
}

object CrashReportStore {
    private const val FILE_NAME = "crash_report.txt"

    fun file(dir: File): File = File(dir, FILE_NAME)

    fun save(dir: File, report: ErrorReport) {
        val content = listOf(
            "kind" to report.kind.name,
            "userMessage" to report.userMessage,
            "nextStep" to report.nextStep,
            "technicalDetail" to report.technicalDetail,
            "logText" to report.logText,
            "lastAction" to report.lastAction,
            "screen" to report.screen,
            "freeStorageBytes" to report.freeStorageBytes.toString(),
            "trackCount" to report.trackCount.toString(),
            "createdAt" to report.createdAt.toString()
        ).joinToString("\n") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        file(dir).writeText(content)
    }

    fun load(dir: File): ErrorReport? {
        val f = file(dir)
        if (!f.isFile) return null
        return runCatching {
            val map = f.readText().lineSequence().mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx) to URLDecoder.decode(line.substring(idx + 1), "UTF-8")
            }.toMap()
            ErrorReport(
                kind = ErrorKind.valueOf(map["kind"] ?: "GENERIC"),
                userMessage = map["userMessage"] ?: "",
                nextStep = map["nextStep"] ?: "",
                technicalDetail = map["technicalDetail"] ?: "",
                logText = map["logText"] ?: "",
                lastAction = map["lastAction"] ?: "",
                screen = map["screen"] ?: "",
                freeStorageBytes = map["freeStorageBytes"]?.toLongOrNull() ?: -1L,
                trackCount = map["trackCount"]?.toIntOrNull() ?: -1,
                createdAt = map["createdAt"]?.toLongOrNull() ?: System.currentTimeMillis()
            )
        }.getOrNull()
    }

    fun clear(dir: File) { file(dir).delete() }
}
