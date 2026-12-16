@file:OptIn(ExperimentalLayoutApi::class)

package de.basecore.klangkiste2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.FaceDownMode
import de.basecore.klangkiste2.core.MotionAction
import de.basecore.klangkiste2.core.MotionControls
import de.basecore.klangkiste2.core.MotionGesture

@Composable
fun MotionControlsSection() {
    val config by MotionControls.config.collectAsState()
    val testing by MotionControls.testActive.collectAsState()
    val last by MotionControls.lastDetected.collectAsState()
    DisposableEffect(Unit) { onDispose { MotionControls.setTestActive(false) } }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Bewegungs-Controls im Kindermodus", style = MaterialTheme.typography.titleSmall)
            MotionNote("Spulen, Titelwechsel und Lautstärke per Kippen oder Anklopfen. Das Gerät sollte dafür ungefähr flach liegen, Display oben oder unten. Die App muss dabei im Vordergrund sein.")
        }
        Switch(config.enabled, { value -> MotionControls.update { it.copy(enabled = value) } })
    }
    HorizontalDivider()

    Text("Spulschritt", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(10 to "10 Sek.", 30 to "30 Sek.").forEach { (seconds, label) ->
            MotionChip(label, config.seekStepSeconds == seconds) { MotionControls.update { it.copy(seekStepSeconds = seconds) } }
        }
    }
    Text("Hörpause zwischen den Sprüngen", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1000 to "1 Sek.", 2000 to "2 Sek.", 3000 to "3 Sek.").forEach { (ms, label) ->
            MotionChip(label, config.listenMs == ms) { MotionControls.update { it.copy(listenMs = ms) } }
        }
    }
    MotionNote("Beim Spulen springt die Wiedergabe um den Spulschritt und läuft dann so lange normal weiter, bevor der nächste Sprung folgt. So hört man, wo man im Hörbuch ist. Gespult wird nur, solange das Hörbuch läuft.")

    Text("Empfindlichkeit", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Empfindlich", 1 to "Normal", 2 to "Kräftig").forEach { (level, label) ->
            MotionChip(label, config.sensitivity == level) { MotionControls.update { it.copy(sensitivity = level) } }
        }
    }

    Text("Display unten", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FaceDownMode.entries.forEach { mode ->
            MotionChip(mode.label, config.faceDownMode == mode) { MotionControls.update { it.copy(faceDownMode = mode) } }
        }
    }
    MotionNote("Legt man das Gerät mit dem Display nach unten, vertauscht sich je nach Umdrehen links und rechts oder vorn und hinten. Mit dem Testmodus prüfen und passend wählen.")
    HorizontalDivider()

    Text("Belegung", style = MaterialTheme.typography.titleSmall)
    MotionGesture.entries.forEach { gesture ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(gesture.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            ActionPicker(config.actions[gesture] ?: MotionAction.NONE) { picked ->
                MotionControls.update { it.copy(actions = it.actions + (gesture to picked)) }
            }
        }
    }
    OutlinedButton(onClick = { MotionControls.resetToDefaults() }) { Text("Belegung zurücksetzen") }
    HorizontalDivider()

    Text("Testmodus", style = MaterialTheme.typography.titleSmall)
    Button(onClick = { MotionControls.setTestActive(!testing) }) {
        Text(if (testing) "Testmodus beenden" else "Testmodus starten")
    }
    if (testing) {
        MotionNote("Test aktiv: Kippen oder Anklopfen spielt nur die passende Ansage ab. Das Hörbuch wird nicht verändert.")
        Text(last.ifBlank { "Noch keine Bewegung erkannt." }, style = MaterialTheme.typography.bodyMedium)
    } else {
        MotionNote("Im Testmodus sagt die Stimme, welche Aktion erkannt wurde, zum Beispiel „Vorwärts spulen“ oder „Nächster Titel“.")
    }
}

@Composable
private fun ActionPicker(current: MotionAction, onPick: (MotionAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(current.label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MotionAction.entries.forEach { action ->
                DropdownMenuItem(text = { Text(action.label) }, onClick = { onPick(action); open = false })
            }
        }
    }
}

@Composable
private fun MotionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected, onClick, { Text(label) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF74B9FF), selectedLabelColor = Color(0xFF17252D))
    )
}

@Composable
private fun MotionNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}
