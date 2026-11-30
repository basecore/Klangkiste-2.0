package de.basecore.klangkiste2.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.ErrorReport
import java.net.URLEncoder

private val ReportBackground = Color(0xFF2D3436)
private val ReportBlue = Color(0xFF74B9FF)
private val ReportGreen = Color(0xFF2ECC71)
private val ReportColors = darkColorScheme(
    primary = ReportBlue, onPrimary = ReportBackground,
    background = ReportBackground, onBackground = Color.White,
    surface = ReportBackground, onSurface = Color.White,
    surfaceVariant = Color(0xFF42494C), onSurfaceVariant = Color(0xFFDFE6E9)
)

@Composable
fun ErrorReportDialog(report: ErrorReport, appVersion: String, onDismiss: () -> Unit) {
    MaterialTheme(colorScheme = ReportColors) {
        val context = LocalContext.current
        var text by remember(report) { mutableStateOf(report.buildReportText(appVersion)) }
        var note by remember { mutableStateOf("") }

        fun launchSafely(intent: Intent) {
            runCatching { context.startActivity(intent) }.onFailure { note = "Keine passende App gefunden. Nutze Kopieren." }
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(report.title, color = ReportBlue) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(report.userMessage)
                    Text("Nächster Schritt: ${report.nextStep}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDFE6E9))
                    Text("Der Bericht entsteht nur auf diesem Gerät. Es wird nichts automatisch gesendet.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDFE6E9))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                        label = { Text("Fehlerbericht (editierbar)") }
                    )
                    if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val url = "https://github.com/basecore/Klangkiste-2.0/issues/new?title=" +
                                URLEncoder.encode("KlangKiste: ${report.title}", "UTF-8") +
                                "&body=" + URLEncoder.encode(text.take(5000), "UTF-8")
                            launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ReportGreen, contentColor = ReportBackground)
                    ) { Text("GitHub-Issue vorbereiten") }
                    OutlinedButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("KlangKiste Fehlerbericht", text))
                        note = "Bericht kopiert."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Kopieren") }
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "KlangKiste: ${report.title}")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        launchSafely(Intent.createChooser(send, "Fehlerbericht teilen"))
                    }, modifier = Modifier.fillMaxWidth()) { Text("Teilen (z. B. per E-Mail)") }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Abbrechen") }
                }
            },
            dismissButton = {}
        )
    }
}

@Composable
fun ChildErrorNotice(onDismiss: () -> Unit, onPlay: () -> Unit) {
    MaterialTheme(colorScheme = ReportColors) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Oh, ein Fehler ist passiert.", color = ReportBlue) },
            text = { Text("Bitte hole einen Erwachsenen.") },
            confirmButton = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onPlay(); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ReportGreen, contentColor = ReportBackground)
                    ) { Text("Erwachsenen holen") }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Schließen") }
                }
            },
            dismissButton = {}
        )
    }
}
