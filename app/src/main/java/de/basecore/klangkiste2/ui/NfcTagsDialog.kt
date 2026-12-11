package de.basecore.klangkiste2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.data.NfcConflict
import de.basecore.klangkiste2.data.NfcTagEntity
import java.text.DateFormat
import java.util.Date

@Composable
fun NfcTagsDialog(title: String, tags: List<NfcTagEntity>, onAdd: () -> Unit, onDelete: (String) -> Unit, onClose: () -> Unit) {
    var pending by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("NFC-Tags: $title") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tags.isEmpty()) Text("Diesem Hörbuch ist kein NFC-Tag zugeordnet.")
                tags.forEach { tag ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tag.uid, style = MaterialTheme.typography.bodyMedium)
                            Text("Angelernt: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(tag.createdAt))}", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { pending = tag.uid }) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onAdd) { Text("Neuen Tag anlernen") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Schließen") } }
    )
    pending?.let { uid ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("NFC-Tag löschen?") },
            text = { Text("Der Tag $uid wird von „$title“ entfernt. Das Hörbuch selbst bleibt erhalten.") },
            confirmButton = { Button(onClick = { onDelete(uid); pending = null }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Abbrechen") } }
        )
    }
}

@Composable
fun NfcConflictDialog(conflict: NfcConflict, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("NFC-Tag schon vergeben") },
        text = { Text("Dieser Tag (${conflict.uid}) ist bereits für ${conflict.ownerLabel} angelernt. Dort entfernen und für ${conflict.targetLabel} verwenden?") },
        confirmButton = { Button(onClick = onConfirm) { Text("Umhängen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } }
    )
}
