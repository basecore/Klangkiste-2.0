package de.basecore.klangkiste2.ui

import android.graphics.BitmapFactory
import android.util.JsonReader
import android.util.JsonToken
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.basecore.klangkiste2.core.KidTheme
import de.basecore.klangkiste2.core.ThemeCodec
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MaxThemeBytes = 512 * 1024
private const val MaxImageBytes = 288 * 1024
private val buttonKeys = listOf("play", "pause", "volumeUp", "volumeDown", "previous", "rewind", "forward", "next")
private val labels = listOf("Wiedergabe", "Pause", "Lauter", "Leiser", "Zum Anfang", "30 s zurück", "30 s vor", "Weiter")
private val symbols = listOf("▶", "Ⅱ", "+", "−", "|◀", "−30", "+30", "▶|")
private val rgb = Regex("#[0-9a-fA-F]{6}")

private fun InputStream.readLimited(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit - out.size() + 1))
        if (count < 0) return out.toByteArray()
        require(out.size() + count <= limit) { "Die Datei ist zu groß." }
        out.write(buffer, 0, count)
    }
}

internal fun decodeThemeBitmap(bytes: ByteArray): android.graphics.Bitmap {
    require(bytes.size in 1..MaxImageBytes) { "Das Bild ist leer oder größer als 288 KiB." }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outMimeType in setOf("image/png", "image/jpeg")) { "Nur PNG- und JPEG-Bilder werden unterstützt." }
    require(bounds.outWidth in 1..1600 && bounds.outHeight in 1..1600) { "Das Bild darf höchstens 1600 × 1600 Pixel groß sein." }
    return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "Das Bild kann nicht gelesen werden." }
}

private fun JsonReader.readString(): String {
    require(peek() == JsonToken.STRING) { "Ein Textwert fehlt." }
    return nextString()
}

internal fun readThemeDocument(input: InputStream): KidTheme {
    val json = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(input.readLimited(MaxThemeBytes))).toString()
    JsonReader(json.reader()).use { reader ->
        val seen = mutableSetOf<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            require(seen.add(key)) { "Doppeltes Feld: $key" }
            when (key) {
                "format", "name", "background", "backgroundImageBase64" -> reader.readString()
                "version" -> {
                    require(reader.peek() == JsonToken.NUMBER && reader.nextString() == "1") { "Nicht unterstützte Theme-Version." }
                }
                "buttons" -> {
                    val buttons = mutableSetOf<String>()
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val button = reader.nextName()
                        require(button in buttonKeys && buttons.add(button)) { "Unbekannte oder doppelte Taste." }
                        reader.readString()
                    }
                    reader.endObject()
                    require(buttons.size == buttonKeys.size) { "Tastenfarben fehlen." }
                }
                else -> error("Unbekanntes Theme-Feld: $key")
            }
        }
        reader.endObject()
        require(reader.peek() == JsonToken.END_DOCUMENT) { "Unerwartete Daten nach dem Theme." }
    }
    val theme = ThemeCodec.parse(json).getOrThrow()
    theme.backgroundImageBase64?.let { decodeThemeBitmap(Base64.getDecoder().decode(it)).recycle() }
    return theme
}

internal fun themeIconColor(background: Color): Color = if (background.luminance() >= .179f) Color.Black else Color.White

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KidThemeEditor(active: KidTheme?, onApply: (KidTheme?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(active ?: ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val colors = listOf(draft.play, draft.pause, draft.volumeUp, draft.volumeDown, draft.previous, draft.rewind, draft.forward, draft.next)
    val valid = draft.name.isNotBlank() && rgb.matches(draft.background) && colors.all(rgb::matches)
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, draft.backgroundImageBase64) {
        value = null
        val image = draft.backgroundImageBase64 ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { decodeThemeBitmap(Base64.getDecoder().decode(image)).asImageBitmap() }.getOrNull()
        }
    }
    fun work(block: suspend () -> Unit) {
        busy = true
        message = null
        scope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { message = "Datei konnte nicht verarbeitet werden. Das aktive Design bleibt unverändert." }
            finally { busy = false }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work {
            draft = withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openInputStream(uri)).use(::readThemeDocument) }
            message = "Import geprüft. Mit „Anwenden“ wird das Design aktiviert."
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work {
            val image = withContext(Dispatchers.IO) {
                val bytes = checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readLimited(MaxImageBytes) }
                decodeThemeBitmap(bytes).recycle()
                Base64.getEncoder().encodeToString(bytes)
            }
            draft = draft.copy(backgroundImageBase64 = image)
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && valid) work {
            val json = ThemeCodec.serialize(draft.copy(name = draft.name.trim()))
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }
            message = "Design exportiert."
        }
    }
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.94f).widthIn(max = 560.dp).fillMaxHeight(.92f), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Kinderplayer-Design", style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { draft = ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow(); message = null }) { Text("Prinzessin") }
                    OutlinedButton(enabled = !busy, onClick = { draft = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow(); message = null }) { Text("Ozean") }
                }
                Text("Vorschau", style = MaterialTheme.typography.titleMedium)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(previewColor(draft.background))) {
                    bitmap?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                    FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEachIndexed { index, value ->
                            val color = previewColor(value)
                            Text(symbols[index], Modifier.background(color, RoundedCornerShape(24.dp)).padding(10.dp), color = themeIconColor(color))
                        }
                    }
                }
                OutlinedTextField(draft.name, { draft = draft.copy(name = it.take(40)) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, label = { Text("Designname") })
                ThemeHexField("Hintergrund", draft.background, busy) { draft = draft.copy(background = it) }
                colors.forEachIndexed { index, value ->
                    ThemeHexField(labels[index], value, busy) { hex ->
                        draft = when (index) {
                            0 -> draft.copy(play = hex)
                            1 -> draft.copy(pause = hex)
                            2 -> draft.copy(volumeUp = hex)
                            3 -> draft.copy(volumeDown = hex)
                            4 -> draft.copy(previous = hex)
                            5 -> draft.copy(rewind = hex)
                            6 -> draft.copy(forward = hex)
                            else -> draft.copy(next = hex)
                        }
                    }
                }
                Text("Farben als #RRGGBB. Optional: PNG oder JPEG, bis 288 KiB und 1600 × 1600 Pixel.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { imagePicker.launch(arrayOf("image/png", "image/jpeg")) }) { Text("Bild wählen") }
                    if (draft.backgroundImageBase64 != null) TextButton(enabled = !busy, onClick = { draft = draft.copy(backgroundImageBase64 = null) }) { Text("Bild entfernen") }
                    OutlinedButton(enabled = !busy, onClick = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Importieren") }
                    OutlinedButton(enabled = valid && !busy, onClick = { save.launch("klangkiste-theme.json") }) { Text("Entwurf exportieren") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                message?.let { Text(it) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = valid && !busy, onClick = { onApply(draft.copy(name = draft.name.trim())); onDismiss() }) { Text("Anwenden") }
                    TextButton(enabled = !busy, onClick = { onApply(null); onDismiss() }) { Text("Standard wiederherstellen") }
                    TextButton(enabled = !busy, onClick = onDismiss) { Text("Abbrechen") }
                }
            }
        }
    }
}

private fun previewColor(value: String): Color = if (rgb.matches(value)) themeColor(value) else Color.LightGray

@Composable
private fun ThemeHexField(label: String, value: String, busy: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.take(7)) }, Modifier.fillMaxWidth(), enabled = !busy,
        singleLine = true, isError = !rgb.matches(value), label = { Text(label) })
}
