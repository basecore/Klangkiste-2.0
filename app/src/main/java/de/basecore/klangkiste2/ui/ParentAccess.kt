package de.basecore.klangkiste2.ui

import android.content.Context
import android.util.Base64
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val GESTURE = "Im Kinderbereich fünfmal zügig oben rechts in die Ecke tippen."
private const val MAX_LOCK_MS = 300_000L
private const val ATTEMPTS_PER_LOCK = 5

internal class ParentAccess(context: Context) {
    private val prefs = context.getSharedPreferences("parent_access", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(prefs.getBoolean("enabled", false))
        private set
    var childLocked by mutableStateOf(enabled && prefs.getBoolean("child_locked", false))
        private set
    val hintSeen get() = prefs.getBoolean("hint_seen", false)

    fun markHintSeen() { prefs.edit().putBoolean("hint_seen", true).apply() }

    fun enterChild(): Boolean {
        if (!enabled || childLocked) return true
        if (!prefs.edit().putBoolean("child_locked", true).commit()) return false
        childLocked = true
        return true
    }

    fun leaveChild(): Boolean {
        if (!childLocked) return true
        if (!prefs.edit().remove("child_locked").commit()) return false
        childLocked = false
        return true
    }

    fun disable(): Boolean {
        val saved = prefs.edit().remove("enabled").remove("salt").remove("hash")
            .remove("child_locked").remove("failures").remove("locked_until").commit()
        if (saved) { enabled = false; childLocked = false }
        return saved
    }

    suspend fun savePin(pin: String): String? {
        val encoded = withContext(Dispatchers.Default) {
            runCatching {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                Base64.encodeToString(salt, Base64.NO_WRAP) to Base64.encodeToString(derive(pin, salt), Base64.NO_WRAP)
            }.getOrNull()
        } ?: return "Die PIN konnte nicht eingerichtet werden."
        if (!prefs.edit().putString("salt", encoded.first).putString("hash", encoded.second)
                .putBoolean("enabled", true).remove("failures").remove("locked_until").commit()) {
            return "Die PIN konnte nicht gespeichert werden."
        }
        enabled = true
        return null
    }

    fun remainingSeconds(): Long = ((prefs.getLong("locked_until", 0L) - System.currentTimeMillis())
        .coerceIn(0L, MAX_LOCK_MS) + 999L) / 1_000L

    suspend fun verify(pin: String): String? {
        if (remainingSeconds() > 0L) return "Bitte warte, bis die Sperrzeit abgelaufen ist."
        val salt = prefs.getString("salt", null) ?: return "Die gespeicherte PIN ist nicht verfügbar."
        val hash = prefs.getString("hash", null) ?: return "Die gespeicherte PIN ist nicht verfügbar."
        val matches = withContext(Dispatchers.Default) {
            runCatching {
                val actual = derive(pin, Base64.decode(salt, Base64.NO_WRAP))
                MessageDigest.isEqual(actual, Base64.decode(hash, Base64.NO_WRAP))
            }.getOrDefault(false)
        }
        val edit = prefs.edit()
        if (matches) {
            return if (edit.remove("failures").remove("locked_until").commit()) null
            else "Der Elternzugang konnte nicht gespeichert werden."
        }
        val failures = prefs.getInt("failures", 0) + 1
        val lockMs = if (failures % ATTEMPTS_PER_LOCK != 0) 0L else when (failures) {
            5 -> 30_000L
            10 -> 120_000L
            else -> MAX_LOCK_MS
        }
        if (!edit.putInt("failures", failures).putLong("locked_until", if (lockMs > 0L) System.currentTimeMillis() + lockMs else 0L).commit()) {
            return "Der Fehlversuch konnte nicht gespeichert werden."
        }
        val left = ATTEMPTS_PER_LOCK - failures % ATTEMPTS_PER_LOCK
        return when {
            lockMs > 0L -> "Zu viele falsche Versuche."
            left == 1 -> "Falsche PIN. Noch ein Versuch bis zur Sperre."
            else -> "Falsche PIN. Noch $left Versuche bis zur Sperre."
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, 210_000, 256)
        chars.fill('\u0000')
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
}

@Composable
internal fun ParentExitHint(enabled: Boolean, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(54.dp)
            .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape))
        Card(Modifier.align(Alignment.TopEnd).padding(start = 16.dp, top = 68.dp, end = 12.dp).widthIn(max = 340.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("↗  Fünfmal tippen", style = MaterialTheme.typography.titleMedium)
                Text("$GESTURE ${if (enabled) "Danach die Eltern-PIN eingeben." else "So kommst du zurück in den Elternbereich."}")
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Verstanden") }
            }
        }
    }
}

@Composable
internal fun ParentAccessSettings(access: ParentAccess) {
    var configure by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Zugang zum Elternbereich", style = MaterialTheme.typography.headlineSmall)
        Text(GESTURE)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Eltern-PIN verwenden", Modifier.weight(1f))
            Switch(checked = access.enabled, onCheckedChange = { checked ->
                error = null
                if (checked) configure = true
                else if (!access.disable()) error = "Die PIN konnte nicht deaktiviert werden."
            })
        }
        Text(if (access.enabled) "Nach der Geste wird deine vierstellige PIN abgefragt." else "Ohne PIN führt die Geste direkt in den Elternbereich.")
        if (access.enabled) OutlinedButton(onClick = { configure = true }) { Text("PIN ändern") }
        Text("Nach fünf falschen Eingaben wird die PIN-Eingabe für 30 Sekunden gesperrt. Bei weiteren Fehlversuchen steigt die Wartezeit auf zwei, dann auf fünf Minuten.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (configure) ParentPinDialog(access, setup = true, onDismiss = { configure = false }) { pin ->
        access.savePin(pin).also { if (it == null) configure = false }
    }
}

@Composable
internal fun ParentPinDialog(access: ParentAccess, setup: Boolean = false, onDismiss: () -> Unit, submit: suspend (String) -> String?) {
    var pin by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var remaining by remember { mutableLongStateOf(if (setup) 0L else access.remainingSeconds()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(access, setup) {
        if (!setup) while (true) {
            remaining = access.remainingSeconds()
            delay(250L)
        }
    }
    val canType = remaining == 0L && !busy
    val canSubmit = canType && pin.length == 4 && (!setup || repeat.length == 4)
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (setup) "Eltern-PIN festlegen" else "Elternbereich öffnen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canType || remaining == 0L) {
                    ParentPinField(pin, "Vierstellige PIN", canType) { pin = it; error = null }
                    if (setup) ParentPinField(repeat, "PIN wiederholen", canType) { repeat = it; error = null }
                }
                if (remaining > 0L) Text("Nächster Versuch in ${remaining / 60}:${(remaining % 60).toString().padStart(2, '0')} Minuten.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = canSubmit, onClick = {
                if (setup && pin != repeat) error = "Die beiden PIN-Eingaben stimmen nicht überein."
                else {
                    busy = true
                    val entered = pin
                    pin = ""
                    repeat = ""
                    scope.launch {
                        try {
                            error = submit(entered)
                            if (!setup) remaining = access.remainingSeconds()
                        } finally { busy = false }
                    }
                }
            }) { Text(if (setup) "Speichern" else "Öffnen") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Abbrechen") } })
}

@Composable
private fun ParentPinField(value: String, label: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = { input ->
        if (input.length <= 4 && input.all { it in '0'..'9' }) onChange(input)
    }, enabled = enabled, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
}
