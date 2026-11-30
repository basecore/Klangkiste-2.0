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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.ErrorReport
import java.net.URLEncoder

@Composable
fun ErrorReportDialog(report: ErrorReport, appVersion: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember(report) { mutableStateOf(report.buildReportText(appVersion)) }
    var note by remember { mutableStateOf("") }

    fun launchSafely(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure { note = "Keine passende App gefunden. Nutze „Kopieren“." }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(report.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(report.userMessage)
                Text("Nächster Schritt: ${report.nextStep}", style = MaterialTheme.typography.bodySmall)
                Text("Der Bericht entsteht nur auf diesem Gerät und enthält keine PINs, Tokens, privaten Pfade, NFC-IDs oder Hörhistorie. Prüfe und bearbeite ihn. Es wird nichts automatisch gesendet.", style = MaterialTheme.typography.bodySmall)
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
            Column {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("KlangKiste Fehlerbericht", text))
                    note = "Bericht kopiert."
                }) { Text("Kopieren") }
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "KlangKiste: ${report.title}")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    launchSafely(Intent.createChooser(send, "Fehlerbericht teilen"))
                }) { Text("Teilen (z. B. per E-Mail)") }
                TextButton(onClick = {
                    val url = "https://github.com/basecore/Klangkiste-2.0/issues/new?title=" +
                        URLEncoder.encode("KlangKiste: ${report.title}", "UTF-8") +
                        "&body=" + URLEncoder.encode(text.take(5000), "UTF-8")
                    launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }) { Text("GitHub-Issue vorbereiten") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
