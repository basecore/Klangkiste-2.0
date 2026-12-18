@file:OptIn(ExperimentalLayoutApi::class)

package de.basecore.klangkiste2.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.FaceDownMode
import de.basecore.klangkiste2.core.MotionAction
import de.basecore.klangkiste2.core.MotionControls
import de.basecore.klangkiste2.core.MotionDebugView
import de.basecore.klangkiste2.core.MotionGesture
import de.basecore.klangkiste2.core.MotionLayout

private val MotionGreen = Color(0xFF55D993)
private val MotionAmber = Color(0xFFFFAD5A)

@Composable
fun MotionControlsSection() {
    val config by MotionControls.config.collectAsState()
    val testing by MotionControls.testActive.collectAsState()
    val last by MotionControls.lastDetected.collectAsState()
    val debug by MotionControls.debug.collectAsState()
    DisposableEffect(Unit) { onDispose { MotionControls.setTestActive(false) } }
    val hostView = LocalView.current
    DisposableEffect(hostView, testing) {
        val previous = hostView.keepScreenOn
        if (testing) hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = previous }
    }

    MotionSwitch(
        "Bewegungs-Controls im Kindermodus",
        "Spulen, Titelwechsel und Lautstärke per Kippen oder Anklopfen. Das Gerät sollte dafür ungefähr flach liegen, Display oben oder unten. Die App muss dabei im Vordergrund sein.",
        config.enabled
    ) { value -> MotionControls.update { it.copy(enabled = value) } }
    MotionSwitch(
        "Bestätigungston",
        "Kurzer Piepton im Kindermodus, sobald eine Bewegung erkannt wurde und eine Aktion ausgelöst wird.",
        config.confirmBeep
    ) { value -> MotionControls.update { it.copy(confirmBeep = value) } }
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

    Text("Aufstellung", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MotionLayout.entries.forEach { layout ->
            MotionChip(layout.label, config.layout == layout) { MotionControls.applyLayout(layout) }
        }
    }
    MotionNote(config.layout.hint + " Die Auswahl überschreibt die Belegung darunter.")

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
        MotionNote("Test aktiv: Kippen oder Anklopfen spielt nur die passende Ansage ab. Das Hörbuch wird nicht verändert. Das Display bleibt währenddessen an.")
        Text(last.ifBlank { "Noch keine Bewegung erkannt." }, style = MaterialTheme.typography.bodyMedium)
        SensorPanel(debug)
        debug?.let { MotionTraceCharts(it) }
    } else {
        MotionNote("Im Testmodus sagt die Stimme, welche Aktion erkannt wurde, und es werden Sensorwerte samt Schwellen angezeigt.")
    }
}

@Composable
private fun SensorPanel(view: MotionDebugView?) {
    HorizontalDivider()
    if (view == null) {
        MotionNote("Warte auf Sensorwerte …")
        return
    }
    val s = view.sample
    Text("Sensorwerte", style = MaterialTheme.typography.titleSmall)
    Text("Beschleunigung (m/s²): x ${fmt(s.x)}   y ${fmt(s.y)}   z ${fmt(s.z)}", style = MaterialTheme.typography.bodyMedium)
    MotionNote(
        if (s.flat) "Lage: flach, Display ${if (s.faceDown) "unten" else "oben"}. Kippen und Anklopfen sind möglich."
        else "Lage: nicht flach genug. Kippen und Anklopfen sind hier deaktiviert."
    )
    MotionNote("Aktive Kippgeste: ${s.activeTilt?.label ?: "keine"}")
    ThresholdMeter(
        "Seitlich kippen (${if (s.roll >= 0f) "rechts" else "links"})",
        kotlin.math.abs(s.roll), view.peakRoll, s.enterDeg, "°"
    )
    ThresholdMeter(
        "Vor/zurück kippen (${if (s.pitch >= 0f) "vorn" else "hinten"})",
        kotlin.math.abs(s.pitch), view.peakPitch, s.enterDeg, "°"
    )
    MotionNote("Kippen löst aus, wenn die Schwelle ${fmt(s.enterDeg)}° mindestens 0,3 Sekunden gehalten wird. Danach endet es erst unter ${fmt(s.exitDeg)}°.")
    ThresholdMeter("Anklopfen (Stoß)", view.knockNow, view.knockPeak, s.knockThreshold, "m/s²")
    MotionNote("Spitzenwerte bleiben 2 Sekunden stehen. Anklopfen zählt nur bei ruhig und flach liegendem Gerät.")
}

@Composable
private fun ThresholdMeter(title: String, current: Float, peak: Float, threshold: Float, unit: String) {
    val reached = peak >= threshold
    Text(
        "$title: aktuell ${fmt(current)} $unit, Spitze ${fmt(peak)} $unit, Schwelle ${fmt(threshold)} $unit",
        style = MaterialTheme.typography.bodySmall
    )
    LinearProgressIndicator(
        progress = { if (threshold > 0f) (peak / threshold).coerceIn(0f, 1f) else 0f },
        modifier = Modifier.fillMaxWidth(),
        color = if (reached) MotionGreen else MotionAmber
    )
    MotionNote(if (reached) "Schwelle erreicht. Ob die Geste erkannt wurde, steht oben." else "Spitzenwert unter der Schwelle.")
}

private fun fmt(value: Float): String = "%.1f".format(value)

@Composable
private fun MotionSwitch(title: String, subtitle: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            MotionNote(subtitle)
        }
        Switch(checked, onChanged)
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
