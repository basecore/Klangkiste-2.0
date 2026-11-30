@file:OptIn(ExperimentalLayoutApi::class)

package de.basecore.klangkiste2.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import de.basecore.klangkiste2.KlangKisteViewModel
import de.basecore.klangkiste2.core.CustomVoicePrompt
import de.basecore.klangkiste2.core.DailyListeningLedger
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val dayLabels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
private val allDays = (1..7).toSet()
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

internal data class QuietRuleText(val start: String, val end: String, val days: Set<Int>) {
    fun encode(): String = "$start-$end@${days.sorted().joinToString(",")}"

    companion object {
        fun decode(value: String): QuietRuleText? {
            val parts = value.trim().split('@')
            if (parts.size != 2) return null
            val times = parts[0].split('-')
            if (times.size != 2 || !validTimes(times[0], times[1])) return null
            val days = parts[1].split(',').map { it.toIntOrNull() ?: return null }
            return if (days.all { it in 1..7 }) QuietRuleText(times[0], times[1], days.toSet()) else null
        }
    }
}

internal fun applyDailyLimit(values: List<Int>, previous: Set<Int>, days: Set<Int>, minutes: Int): ArrayList<Int> {
    require(values.size == 7 && minutes >= 0 && previous.all { it in allDays })
    require(days.all { it in allDays && (it in previous || values[it - 1] == 0) })
    return ArrayList(values.mapIndexed { index, value ->
        when (index + 1) {
            in days -> minutes
            in previous -> 0
            else -> value
        }
    })
}

private fun asClock(value: String): LocalTime? =
    runCatching { LocalTime.parse(value) }.getOrNull()?.takeIf { it.format(clockFormat) == value }

private fun validTimes(start: String, end: String): Boolean = asClock(start) != null && asClock(end) != null && start != end
private fun dayMask(days: Set<Int>) = days.fold(0) { mask, day -> mask or (1 shl day) }
private fun selectedDays(mask: Int) = allDays.filter { (mask and (1 shl it)) != 0 }.toSet()
private fun daysLabel(days: Set<Int>) = days.sorted().joinToString(" · ") { dayLabels[it - 1] }
private fun quietLabel(line: String): String = QuietRuleText.decode(line)?.let { rule ->
    "${daysLabel(rule.days)}  |  ${rule.start}–${rule.end}"
} ?: "Gespeicherte Ruhezeit prüfen"
private fun limitLabel(minutes: Int, days: Set<Int>) = "${daysLabel(days)}  |  $minutes Min. pro Tag"

@Composable
internal fun ListeningRules() {
    val context = LocalContext.current
    val vm: KlangKisteViewModel = viewModel()
    val prefs = remember(context) { context.getSharedPreferences("parental_rules", Context.MODE_PRIVATE) }
    val ledger = remember(context) { DailyListeningLedger(context.getSharedPreferences("parental_listening", Context.MODE_PRIVATE)) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var revision by remember { mutableIntStateOf(0) }
    val storedWindow = remember(prefs) { prefs.getString("allowed", "").orEmpty() }
    var hasWindow by rememberSaveable { mutableStateOf(storedWindow.isNotEmpty()) }
    var start by rememberSaveable { mutableStateOf(storedWindow.substringBefore('-', "07:00")) }
    var end by rememberSaveable { mutableStateOf(storedWindow.substringAfter('-', "19:30")) }
    var quiet by rememberSaveable { mutableStateOf(prefs.getString("quiet", "").orEmpty()) }
    var fade by rememberSaveable { mutableStateOf(prefs.getInt("fade_seconds", 20).toString()) }
    var limits by rememberSaveable { mutableStateOf(ArrayList((1..7).map { prefs.getInt("limit_$it", 0) })) }
    var editing by rememberSaveable { mutableIntStateOf(-2) }
    var deleting by rememberSaveable { mutableIntStateOf(-1) }
    var editingLimit by rememberSaveable { mutableIntStateOf(-1) }
    var deletingLimit by rememberSaveable { mutableIntStateOf(0) }
    var status by rememberSaveable { mutableStateOf("") }
    fun markChanged() { status = "Änderungen noch nicht gespeichert." }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = ZonedDateTime.now() } }
    val used = ledger.listenedMs(now)
    val limit = remember(now.dayOfWeek, revision) { prefs.getInt("limit_${now.dayOfWeek.value}", 0) }
    val lines = quiet.lines().filter { it.isNotBlank() }
    val limitGroups = allDays.filter { limits[it - 1] > 0 }.groupBy { limits[it - 1] }

    val voiceRecording by vm.voiceRecordingPrompt.collectAsState()
    val voicePending by vm.voicePendingPrompt.collectAsState()
    val voiceSaved by vm.voiceHasRecording.collectAsState()
    val voiceStatus by vm.voicePromptStatus.collectAsState()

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

    if (editing != -2) {
        key(editing) {
            QuietEditor(lines.getOrNull(editing)?.let(QuietRuleText.Companion::decode), editing >= 0, { editing = -2 }) { rule ->
                quiet = lines.toMutableList().apply { if (editing < 0) add(rule.encode()) else set(editing, rule.encode()) }.joinToString("\n")
                editing = -2
                markChanged()
            }
        }
    }
    lines.getOrNull(deleting)?.let { line ->
        DeleteRuleDialog("Ruhezeit löschen?", quietLabel(line), { deleting = -1 }) {
            quiet = lines.toMutableList().apply { removeAt(deleting) }.joinToString("\n")
            deleting = -1
            markChanged()
        }
    }
    if (editingLimit >= 0) {
        key(editingLimit) {
            val previous = limitGroups[editingLimit].orEmpty().toSet()
            val available = allDays.filter { it in previous || limits[it - 1] == 0 }.toSet()
            LimitEditor(editingLimit, previous, available, { editingLimit = -1 }) { days, minutes ->
                limits = applyDailyLimit(limits, previous, days, minutes)
                editingLimit = -1
                markChanged()
            }
        }
    }
    limitGroups[deletingLimit]?.toSet()?.let { days ->
        DeleteRuleDialog("Hörzeitlimit löschen?", limitLabel(deletingLimit, days.toSet()), { deletingLimit = 0 }) {
            limits = applyDailyLimit(limits, days.toSet(), emptySet(), 0)
            deletingLimit = 0
            markChanged()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RuleNote("Heute gehört: ${durationLabel(used)}")
        RuleNote(if (limit == 0) "Verbleibend: unbegrenzt" else "Verbleibend: ${durationLabel((limit * 60000L - used).coerceAtLeast(0L))}")
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Wiedergabezeit begrenzen", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(hasWindow, { hasWindow = it; markChanged() })
        }
        if (hasWindow) TimeFields(start, end, { start = it; markChanged() }, { end = it; markChanged() })
        HorizontalDivider()
        Text("Ruhezeiten", style = MaterialTheme.typography.titleSmall)
        if (lines.isEmpty()) RuleNote("Keine Ruhezeiten eingestellt.")
        lines.forEachIndexed { index, line -> RuleRow(quietLabel(line), { editing = index }, { deleting = index }) }
        OutlinedButton(onClick = { editing = -1 }) { Text("Ruhezeit hinzufügen") }
        HorizontalDivider()
        Text("Hörzeitlimits", style = MaterialTheme.typography.titleSmall)
        if (limitGroups.isEmpty()) RuleNote("Keine Hörzeitlimits eingestellt.")
        limitGroups.forEach { (minutes, days) ->
            RuleRow(limitLabel(minutes, days.toSet()), { editingLimit = minutes }, { deletingLimit = minutes })
        }
        OutlinedButton(onClick = { editingLimit = 0 }) { Text("Hörzeitlimit hinzufügen") }
        OutlinedTextField(fade, { fade = it.filter { c -> c in '0'..'9' }; markChanged() }, singleLine = true, label = { Text("Abblenden · Sekunden") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val seconds = fade.toIntOrNull()
            status = when {
                hasWindow && !validTimes(start, end) -> "Wähle zwei unterschiedliche Uhrzeiten."
                seconds == null || seconds !in 0..300 -> "Abblenden: 0 bis 300 Sekunden eingeben."
                else -> {
                    val edit = prefs.edit().putString("quiet", quiet).putInt("fade_seconds", seconds)
                    if (hasWindow) edit.putString("allowed", "$start-$end") else edit.remove("allowed")
                    limits.forEachIndexed { i, value -> edit.putInt("limit_${i + 1}", value) }
                    edit.apply()
                    revision++
                    "Wiedergaberegeln gespeichert."
                }
            }
        }) { Text("Regeln speichern") }
        if (status.isNotEmpty()) RuleNote(status)

        VoicePromptsSection(vm, voiceRecording, voicePending, voiceSaved, voiceStatus)
    }
}

@Composable
private fun VoicePromptsSection(
    vm: KlangKisteViewModel,
    recording: CustomVoicePrompt?,
    pending: CustomVoicePrompt?,
    saved: Map<CustomVoicePrompt, Boolean>,
    status: Map<CustomVoicePrompt, String>
) {
    HorizontalDivider()
    Text("Sprachansagen", style = MaterialTheme.typography.titleSmall)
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
                TextButton(onClick = { vm.playVoicePrompt(prompt) }) { Text("Anhören") }
                if (recording) {
                    TextButton(onClick = { vm.stopVoiceRecording() }) { Text("Aufnahme stoppen") }
                    TextButton(onClick = { vm.playVoicePreview(prompt) }) { Text("Aufnahme anhören") }
                    Button(onClick = { vm.saveVoiceRecording(prompt) }) { Text("Speichern") }
                    TextButton(onClick = { vm.discardVoiceRecording(prompt) }) { Text("Verwerfen") }
                } else if (pending) {
                    TextButton(onClick = { vm.playVoicePreview(prompt) }) { Text("Aufnahme anhören") }
                    Button(onClick = { vm.saveVoiceRecording(prompt) }) { Text("Speichern") }
                    TextButton(onClick = { vm.discardVoiceRecording(prompt) }) { Text("Verwerfen") }
                } else {
                    TextButton(onClick = ::requestRecording) {
                        Text(if (saved) "Neu aufnehmen" else "Aufnehmen")
                    }
                    if (saved) {
                        TextButton(onClick = { vm.playVoicePreview(prompt) }) { Text("Aufnahme anhören") }
                    }
                    TextButton(onClick = { vm.resetVoicePrompt(prompt) }) { Text("Zurücksetzen") }
                }
            }
        }
    }
}

@Composable
private fun RuleRow(label: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onEdit) { Text("Bearbeiten") }
                TextButton(onClick = onDelete) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun DeleteRuleDialog(title: String, label: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(label) },
        confirmButton = { TextButton(onClick = onDelete) { Text("Löschen", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } })
}

@Composable
private fun RuleEditorDialog(title: String, enabled: Boolean, onDismiss: () -> Unit, onApply: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) },
        confirmButton = { TextButton(enabled = enabled, onClick = onApply) { Text("Übernehmen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } })
}

@Composable
private fun QuietEditor(rule: QuietRuleText?, existing: Boolean, onDismiss: () -> Unit, onApply: (QuietRuleText) -> Unit) {
    var start by rememberSaveable { mutableStateOf(rule?.start ?: "22:00") }
    var end by rememberSaveable { mutableStateOf(rule?.end ?: "07:00") }
    var mask by rememberSaveable { mutableIntStateOf(dayMask(rule?.days.orEmpty())) }
    val days = selectedDays(mask)
    RuleEditorDialog(if (existing) "Ruhezeit bearbeiten" else "Neue Ruhezeit", days.isNotEmpty() && validTimes(start, end),
        onDismiss, { onApply(QuietRuleText(start, end, days)) }) {
        TimeFields(start, end, { start = it }, { end = it })
        Text("Starttage auswählen", style = MaterialTheme.typography.titleSmall)
        DayChips(days, allDays) { mask = dayMask(it) }
        if (start > end) RuleNote("Endet am nächsten Morgen.")
        if (start == end) RuleNote("Start und Ende müssen verschieden sein.")
    }
}

@Composable
private fun LimitEditor(current: Int, previous: Set<Int>, available: Set<Int>, onDismiss: () -> Unit, onApply: (Set<Int>, Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(if (current > 0) current.toString() else "") }
    var mask by rememberSaveable { mutableIntStateOf(dayMask(previous)) }
    val days = selectedDays(mask)
    val minutes = input.toIntOrNull()?.takeIf { it > 0 }
    RuleEditorDialog(if (current > 0) "Hörzeitlimit bearbeiten" else "Neues Hörzeitlimit", days.isNotEmpty() && minutes != null,
        onDismiss, { minutes?.let { onApply(days, it) } }) {
        Text("Wochentage auswählen", style = MaterialTheme.typography.titleSmall)
        DayChips(days, available) { mask = dayMask(it) }
        if (available != allDays) RuleNote("Ausgegraute Tage haben bereits ein anderes Limit.")
        OutlinedTextField(input, { value -> input = value.filter { it in '0'..'9' } }, singleLine = true,
            label = { Text("Minuten pro Tag") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DayChips(days: Set<Int>, available: Set<Int>, onChange: (Set<Int>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = available.isNotEmpty() && days == available, enabled = available.isNotEmpty(),
            onClick = { onChange(if (days == available) emptySet() else available) }, label = { Text("Alle") })
        dayLabels.forEachIndexed { index, label ->
            val day = index + 1
            FilterChip(selected = day in days, enabled = day in available,
                onClick = { onChange(if (day in days) days - day else days + day) }, label = { Text(label) })
        }
    }
}

@Composable
private fun TimeFields(start: String, end: String, onStart: (String) -> Unit, onEnd: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeField("Startzeit", start, Modifier.weight(1f), onStart)
        TimeField("Endzeit", end, Modifier.weight(1f), onEnd)
    }
}

@Composable
private fun TimeField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    val context = LocalContext.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        OutlinedButton(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp), onClick = {
            val time = asClock(value) ?: LocalTime.of(7, 0)
            TimePickerDialog(context, { _, hour, minute -> onChange(LocalTime.of(hour, minute).format(clockFormat)) }, time.hour, time.minute, true).apply {
                setTitle(label)
                show()
            }
        }) { Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun RuleNote(value: String) = Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

private fun durationLabel(ms: Long): String = "%d:%02d".format(ms / 60000, ms / 1000 % 60)
