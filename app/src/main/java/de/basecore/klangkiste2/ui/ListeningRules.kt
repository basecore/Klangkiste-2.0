package de.basecore.klangkiste2.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.DailyListeningLedger
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val dayLabels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
private val dayNames = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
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

private fun asClock(value: String): LocalTime? =
    runCatching { LocalTime.parse(value) }.getOrNull()?.takeIf { it.format(clockFormat) == value }

private fun validTimes(start: String, end: String): Boolean = asClock(start) != null && asClock(end) != null && start != end

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListeningRules() {
    val context = LocalContext.current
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
    var limits by rememberSaveable { mutableStateOf(ArrayList((1..7).map { prefs.getInt("limit_$it", 0).toString() })) }
    var limitDay by rememberSaveable { mutableIntStateOf(now.dayOfWeek.value) }
    var editing by rememberSaveable { mutableIntStateOf(-2) }
    var status by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = ZonedDateTime.now() } }
    val used = ledger.listenedMs(now)
    val limit = remember(now.dayOfWeek, revision) { prefs.getInt("limit_${now.dayOfWeek.value}", 0) }
    val lines = quiet.lines().filter { it.isNotBlank() }
    if (editing != -2) {
        key(editing) {
            QuietEditor(lines.getOrNull(editing)?.let(QuietRuleText.Companion::decode), editing >= 0, { editing = -2 },
                onDelete = { quiet = lines.toMutableList().apply { removeAt(editing) }.joinToString("\n"); editing = -2 },
                onApply = { rule ->
                    quiet = lines.toMutableList().apply { if (editing < 0) add(rule.encode()) else set(editing, rule.encode()) }.joinToString("\n")
                    editing = -2
                    status = ""
                })
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RuleNote("Heute gehört: ${durationLabel(used)}")
        RuleNote(if (limit == 0) "Verbleibend: unbegrenzt" else "Verbleibend: ${durationLabel((limit * 60000L - used).coerceAtLeast(0L))}")
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Wiedergabezeit begrenzen", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(hasWindow, { hasWindow = it; status = "" })
        }
        if (hasWindow) TimeFields(start, end, { start = it }, { end = it })
        HorizontalDivider()
        Text("Ruhezeiten", style = MaterialTheme.typography.titleSmall)
        if (lines.isEmpty()) RuleNote("Keine Ruhezeiten eingestellt.")
        lines.forEachIndexed { index, line ->
            val rule = QuietRuleText.decode(line)
            OutlinedButton(onClick = { editing = index }, modifier = Modifier.fillMaxWidth()) {
                Text(if (rule == null) "Gespeicherte Ruhezeit prüfen" else "${rule.days.sorted().joinToString(" · ") { dayLabels[it - 1] }}  |  ${rule.start}–${rule.end}")
            }
        }
        OutlinedButton(onClick = { editing = -1 }) { Text("Ruhezeit hinzufügen") }
        HorizontalDivider()
        Text("Hörzeitlimit", style = MaterialTheme.typography.titleSmall)
        DayChips(setOf(limitDay)) { limitDay = it }
        OutlinedTextField(limits[limitDay - 1], { value ->
            limits = ArrayList(limits).apply { set(limitDay - 1, value.filter { it in '0'..'9' }) }
        }, singleLine = true, label = { Text("${dayNames[limitDay - 1]} · Minuten") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        RuleNote("0 = unbegrenzt")
        OutlinedTextField(fade, { fade = it.filter { c -> c in '0'..'9' } }, singleLine = true, label = { Text("Abblenden · Sekunden") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val minutes = limits.map { it.toIntOrNull() }
            val seconds = fade.toIntOrNull()
            status = when {
                hasWindow && !validTimes(start, end) -> "Wähle zwei unterschiedliche Uhrzeiten."
                minutes.any { it == null || it < 0 } -> "Prüfe die Hörzeitlimits für alle Tage."
                seconds == null || seconds !in 0..300 -> "Abblenden: 0 bis 300 Sekunden eingeben."
                else -> {
                    val edit = prefs.edit().putString("quiet", quiet).putInt("fade_seconds", seconds)
                    if (hasWindow) edit.putString("allowed", "$start-$end") else edit.remove("allowed")
                    minutes.forEachIndexed { i, value -> edit.putInt("limit_${i + 1}", requireNotNull(value)) }
                    edit.apply()
                    revision++
                    "Wiedergaberegeln gespeichert."
                }
            }
        }) { Text("Regeln speichern") }
        if (status.isNotEmpty()) RuleNote(status)
    }
}

@Composable
private fun QuietEditor(rule: QuietRuleText?, existing: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, onApply: (QuietRuleText) -> Unit) {
    var start by rememberSaveable { mutableStateOf(rule?.start ?: "22:00") }
    var end by rememberSaveable { mutableStateOf(rule?.end ?: "07:00") }
    var mask by rememberSaveable { mutableIntStateOf(rule?.days?.fold(0) { acc, day -> acc or (1 shl day) } ?: 0) }
    val days = (1..7).filter { mask and (1 shl it) != 0 }.toSet()
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing) "Ruhezeit bearbeiten" else "Neue Ruhezeit", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeFields(start, end, { start = it }, { end = it })
                Text("Starttage", style = MaterialTheme.typography.titleSmall)
                DayChips(days) { mask = mask xor (1 shl it) }
                if (start > end) RuleNote("Endet am nächsten Morgen.")
                if (start == end) RuleNote("Start und Ende müssen verschieden sein.")
                if (existing) TextButton(onClick = onDelete) { Text("Ruhezeit entfernen") }
            }
        }, confirmButton = { TextButton(enabled = days.isNotEmpty() && validTimes(start, end), onClick = { onApply(QuietRuleText(start, end, days)) }) { Text("Übernehmen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChips(days: Set<Int>, onClick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        dayLabels.forEachIndexed { index, label ->
            FilterChip(selected = index + 1 in days, onClick = { onClick(index + 1) }, label = { Text(label) })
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
