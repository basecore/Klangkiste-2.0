package de.basecore.klangkiste2.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun StatsResetPanel(eventCount: Int, onReset: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Statistik zurücksetzen?") },
            text = { Text("Alle gespeicherten Nutzungsereignisse ($eventCount) werden gelöscht. Bibliothek, Einstellungen, Hörfortschritt und das Tageslimit bleiben erhalten. Das lässt sich nicht rückgängig machen.") },
            confirmButton = { TextButton(onClick = { confirm = false; onReset() }) { Text("Zurücksetzen") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Abbrechen") } }
        )
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(enabled = eventCount > 0, onClick = { confirm = true }) { Text("Statistik zurücksetzen") }
        Text(
            if (eventCount > 0) "Löscht nur die Nutzungsstatistik, nicht das Tageslimit." else "Keine Statistik vorhanden.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
