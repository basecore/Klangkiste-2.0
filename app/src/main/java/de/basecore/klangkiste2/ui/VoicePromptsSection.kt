@file:OptIn(ExperimentalLayoutApi::class)

package de.basecore.klangkiste2.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import de.basecore.klangkiste2.KlangKisteViewModel
import de.basecore.klangkiste2.core.CustomVoicePrompt

@Composable
fun VoicePromptsSection(vm: KlangKisteViewModel) {
    val context = LocalContext.current
    val recording by vm.voiceRecordingPrompt.collectAsState()
    val pending by vm.voicePendingPrompt.collectAsState()
    val saved by vm.voiceHasRecording.collectAsState()
    val status by vm.voicePromptStatus.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                vm.stopVoiceRecording()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    RuleNote(
        "Eigene Aufnahmen ersetzen die Standardansage, sobald sie gespeichert sind. " +
            "Sie liegen ausschließlich im privaten App-Speicher und werden nicht im JSON-Backup exportiert."
    )
    CustomVoicePrompt.entries.forEach { prompt ->
        VoicePromptCard(
            vm = vm,
            prompt = prompt,
            recording = recording == prompt,
            pending = pending == prompt,
            saved = saved[prompt] == true,
            status = status[prompt].orEmpty()
        )
    }
}

@Composable
private fun VoicePromptCard(
    vm: KlangKisteViewModel,
    prompt: CustomVoicePrompt,
    recording: Boolean,
    pending: Boolean,
    saved: Boolean,
    status: String
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startVoiceRecording(prompt)
        } else {
            vm.showMessage(
                "Mikrofonberechtigung abgelehnt. Die App bleibt voll nutzbar; eigene Ansagen können nicht aufgenommen werden."
            )
        }
    }

    fun requestRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startVoiceRecording(prompt)
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(prompt.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (recording) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(Color.Red, CircleShape)
                        )
                        Text("Aufnahme läuft", color = Color.Red, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            RuleNote(prompt.defaultText)
            if (!prompt.hasBundledFallback) {
                RuleNote("Für diese Ansage ist derzeit keine Standarddatei enthalten. Ohne gespeicherte Aufnahme erfolgt keine Wiedergabe.")
            }
            if (saved) {
                RuleNote("Eigene Aufnahme gespeichert.")
            }
            if (pending) {
                RuleNote("Aufnahme beendet. Speichern, um sie zu verwenden.")
            }
            if (status.isNotBlank()) {
                RuleNote(status)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { vm.playVoicePreview(prompt) }) { Text("Anhören") }
                if (recording) {
                    TextButton(onClick = { vm.stopVoiceRecording() }) { Text("Aufnahme stoppen") }
                    Button(onClick = { vm.saveVoiceRecording(prompt) }) { Text("Speichern") }
                    TextButton(onClick = { vm.discardVoiceRecording(prompt) }) { Text("Verwerfen") }
                } else if (pending) {
                    Button(onClick = { vm.saveVoiceRecording(prompt) }) { Text("Speichern") }
                    TextButton(onClick = { vm.discardVoiceRecording(prompt) }) { Text("Verwerfen") }
                } else {
                    TextButton(onClick = ::requestRecording) {
                        Text(if (saved) "Neu aufnehmen" else "Aufnehmen")
                    }
                    TextButton(onClick = { vm.resetVoicePrompt(prompt) }) { Text("Zurücksetzen") }
                }
            }
        }
    }
}

@Composable
private fun RuleNote(value: String) = Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
