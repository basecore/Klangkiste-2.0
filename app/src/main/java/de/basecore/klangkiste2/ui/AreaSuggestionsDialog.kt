package de.basecore.klangkiste2.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.AreaSuggestion

@Composable
internal fun AreaSuggestionsDialog(
    suggestions: List<AreaSuggestion>,
    onDismiss: () -> Unit,
    onApply: (List<AreaSuggestion>) -> Unit
) {
    var accepted by remember { mutableStateOf(suggestions.map { it.name }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bereichsvorschläge") },
        text = {
            if (suggestions.isEmpty()) {
                Text("Keine passenden Gruppen gefunden. Vorschläge entstehen, wenn mindestens zwei Hörspiele einen gemeinsamen Serien- oder Titelnamen haben und noch nicht im passenden Bereich liegen.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Gemeinsame Serien- oder Titelnamen. Nur markierte Vorschläge werden zugeordnet; vorhandene Bereiche bleiben erhalten.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(suggestions, key = { it.name.lowercase() }) { s ->
                            Row(verticalAlignment = Alignment.Top) {
                                Checkbox(
                                    checked = s.name in accepted,
                                    onCheckedChange = { on -> accepted = if (on) accepted + s.name else accepted - s.name }
                                )
                                Column(Modifier.padding(top = 12.dp)) {
                                    Text(s.name + " (" + s.trackIds.size + ")", fontWeight = FontWeight.Bold)
                                    Text(
                                        if (s.existingArea) "Bestehender Bereich" else "Neuer Bereich",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        s.titles.take(3).joinToString(" · ") + if (s.titles.size > 3) " …" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = accepted.isNotEmpty(),
                onClick = { onApply(suggestions.filter { it.name in accepted }) }
            ) { Text("${accepted.size} übernehmen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
