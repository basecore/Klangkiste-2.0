package de.basecore.klangkiste2.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.JsonReader
import android.util.JsonToken
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
private const val MaxSourceImageBytes = 10 * 1024 * 1024

internal val buttonKeys = listOf(
    "play",
    "pause",
    "volumeUp",
    "volumeDown",
    "previous",
    "rewind",
    "forward",
    "next"
)

internal val buttonLabels = mapOf(
    "play" to "Wiedergabe",
    "pause" to "Pause",
    "volumeUp" to "Lauter",
    "volumeDown" to "Leiser",
    "previous" to "Zum Anfang",
    "rewind" to "30 s zurück",
    "forward" to "30 s vor",
    "next" to "Weiter"
)

private val symbols = listOf("▶", "Ⅱ", "+", "−", "|◀", "−30", "+30", "▶|")

private val rgb = Regex("#[0-9a-fA-F]{6}")

internal enum class KidThemeEditorGroup(val title: String, val keys: List<String>) {
    BACKGROUND("Hintergrund", listOf("background")),
    SLEEP_BACKGROUND("Schlaf-Hintergrund", listOf("sleepBackground")),
    PLAYBACK("Wiedergabe und Pause", listOf("play", "pause")),
    VOLUME("Lautstärke", listOf("volumeUp", "volumeDown")),
    NAVIGATION("Navigation", listOf("previous", "rewind", "forward", "next"))
}

internal fun themeButtonColor(theme: KidTheme, key: String): String = when (key) {
    "play" -> theme.play
    "pause" -> theme.pause
    "volumeUp" -> theme.volumeUp
    "volumeDown" -> theme.volumeDown
    "previous" -> theme.previous
    "rewind" -> theme.rewind
    "forward" -> theme.forward
    "next" -> theme.next
    else -> error("Unbekannte Design-Farbe: $key")
}

internal fun KidTheme.withButtonColor(key: String, hex: String): KidTheme = when (key) {
    "play" -> copy(play = hex)
    "pause" -> copy(pause = hex)
    "volumeUp" -> copy(volumeUp = hex)
    "volumeDown" -> copy(volumeDown = hex)
    "previous" -> copy(previous = hex)
    "rewind" -> copy(rewind = hex)
    "forward" -> copy(forward = hex)
    "next" -> copy(next = hex)
    else -> error("Unbekannte Design-Farbe: $key")
}

private val palette = listOf(
    "#FFFFFF", "#F8FAFC", "#E2E8F0", "#94A3B8", "#475569", "#1E293B", "#000000",
    "#FEE2E2", "#FCA5A5", "#EF4444", "#B91C1C", "#7F1D1D",
    "#FFEDD5", "#FDBA74", "#F97316", "#C2410C", "#7C2D12",
    "#FEF3C7", "#FCD34D", "#F59E0B", "#B45309", "#78350F",
    "#DCFCE7", "#86EFAC", "#22C55E", "#15803D", "#14532D",
    "#D1FAE5", "#6EE7B7", "#10B981", "#047857", "#064E3B",
    "#CFFAFE", "#67E8F9", "#06B6D4", "#0E7490", "#164E63",
    "#DBEAFE", "#93C5FD", "#3B82F6", "#1D4ED8", "#1E3A8A",
    "#EDE9FE", "#C4B5FD", "#8B5CF6", "#6D28D9", "#4C1D95",
    "#FCE7F3", "#F9A8D4", "#EC4899", "#BE185D", "#831843"
)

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
    require(bounds.outMimeType in setOf("image/png", "image/jpeg")) {
        "Nur PNG- und JPEG-Bilder werden unterstützt."
    }
    require(bounds.outWidth in 1..1600 && bounds.outHeight in 1..1600) {
        "Das Bild darf höchstens 1600 × 1600 Pixel groß sein."
    }
    return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) {
        "Das Bild kann nicht gelesen werden."
    }
}

private fun prepareImage(bytes: ByteArray): String {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outMimeType in setOf("image/png", "image/jpeg")) {
        "Nur PNG- und JPEG-Bilder werden unterstützt."
    }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Das Bild kann nicht gelesen werden." }

    var sample = 1
    while (
        bounds.outWidth / (sample * 2) >= 1 &&
        bounds.outHeight / (sample * 2) >= 1 &&
        (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600)
    ) {
        sample *= 2
    }

    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: error("Das Bild kann nicht gelesen werden.")

    val scaled = if (decoded.width > 1600 || decoded.height > 1600) {
        val scale = minOf(1600f / decoded.width, 1600f / decoded.height)
        Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
                                  (decoded.height * scale).toInt().coerceAtLeast(1),
                                  true
        )
    } else {
        decoded
    }

    var quality = 90
    var encoded: ByteArray
    do {
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        encoded = stream.toByteArray()
        quality -= 10
    } while (encoded.size > MaxImageBytes && quality >= 40)

    if (encoded.size > MaxImageBytes) {
        error("Das Bild konnte nicht auf 288 KiB verkleinert werden.")
    }

    return Base64.getEncoder().encodeToString(encoded)
}

private fun JsonReader.readString(): String {
    require(peek() == JsonToken.STRING) { "Ein Textwert fehlt." }
    return nextString()
}

internal fun readThemeDocument(input: InputStream): KidTheme {
    val json = Charsets.UTF_8.newDecoder()
    .decode(ByteBuffer.wrap(input.readLimited(MaxThemeBytes)))
    .toString()

    JsonReader(json.reader()).use { reader ->
        val seen = mutableSetOf<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            require(seen.add(key)) { "Doppeltes Feld: $key" }
            when (key) {
                "format",
                "name",
                "background",
                "sleepBackground",
                "backgroundImageBase64",
                "sleepBackgroundImageBase64" -> reader.readString()

                "version" -> {
                    require(
                        reader.peek() == JsonToken.NUMBER &&
                        reader.nextString() == "1"
                    ) { "Nicht unterstützte Theme-Version." }
                }

                "buttons" -> {
                    val buttons = mutableSetOf<String>()
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val button = reader.nextName()
                        require(button in buttonKeys && buttons.add(button)) {
                            "Unbekannte oder doppelte Taste."
                        }
                        reader.readString()
                    }
                    reader.endObject()
                    require(buttons.size == buttonKeys.size) { "Tastenfarben fehlen." }
                }

                else -> error("Unbekanntes Theme-Feld: $key")
            }
        }
        reader.endObject()
        require(reader.peek() == JsonToken.END_DOCUMENT) {
            "Unerwartete Daten nach dem Theme."
        }
    }

    val theme = ThemeCodec.parse(json).getOrThrow()
    theme.backgroundImageBase64?.let {
        decodeThemeBitmap(Base64.getDecoder().decode(it)).recycle()
    }
    theme.sleepBackgroundImageBase64?.let {
        decodeThemeBitmap(Base64.getDecoder().decode(it)).recycle()
    }
    return theme
}

internal fun themeIconColor(background: Color): Color =
if (background.luminance() >= .179f) Color.Black else Color.White

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    internal fun KidThemeEditor(
        active: KidTheme?,
        onApply: (KidTheme?) -> Unit,
                                onDismiss: () -> Unit
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        var draft by remember {
            mutableStateOf(active ?: ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow())
        }
        var message by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        val colors = listOf(
            draft.play,
            draft.pause,
            draft.volumeUp,
            draft.volumeDown,
            draft.previous,
            draft.rewind,
            draft.forward,
            draft.next
        )

        val valid = draft.name.isNotBlank() &&
        colors.all(rgb::matches) &&
        (draft.backgroundMode != "color" || rgb.matches(draft.background)) &&
        (draft.sleepBackgroundMode != "color" || rgb.matches(draft.sleepBackground)) &&
        (draft.backgroundMode != "image" || draft.backgroundImageBase64 != null) &&
        (draft.sleepBackgroundMode != "image" || draft.sleepBackgroundImageBase64 != null)

        val backgroundBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
            initialValue = null,
            key1 = draft.backgroundImageBase64
        ) {
            value = null
            val image = draft.backgroundImageBase64 ?: return@produceState
            value = withContext(Dispatchers.IO) {
                runCatching {
                    decodeThemeBitmap(Base64.getDecoder().decode(image)).asImageBitmap()
                }.getOrNull()
            }
        }

        val sleepBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
            initialValue = null,
            key1 = draft.sleepBackgroundImageBase64
        ) {
            value = null
            val image = draft.sleepBackgroundImageBase64 ?: return@produceState
            value = withContext(Dispatchers.IO) {
                runCatching {
                    decodeThemeBitmap(Base64.getDecoder().decode(image)).asImageBitmap()
                }.getOrNull()
            }
        }

        fun work(block: suspend () -> Unit) {
            busy = true
            message = null
            scope.launch {
                try {
                    block()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    message =
                    "Datei konnte nicht verarbeitet werden: ${error.message ?: error::class.simpleName}. Das aktive Design bleibt unverändert."
                } finally {
                    busy = false
                }
            }
        }

        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                work {
                    draft = withContext(Dispatchers.IO) {
                        checkNotNull(context.contentResolver.openInputStream(uri))
                        .use(::readThemeDocument)
                    }
                    message = "Import geprüft. Mit „Anwenden“ wird das Design aktiviert."
                }
            }
        }

        val backgroundImagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                work {
                    val image = withContext(Dispatchers.IO) {
                        val bytes = checkNotNull(context.contentResolver.openInputStream(uri))
                        .use { it.readLimited(MaxSourceImageBytes) }
                        prepareImage(bytes)
                    }
                    draft = draft.copy(
                        backgroundImageBase64 = image,
                        backgroundMode = "image"
                    )
                }
            }
        }

        val sleepImagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                work {
                    val image = withContext(Dispatchers.IO) {
                        val bytes = checkNotNull(context.contentResolver.openInputStream(uri))
                        .use { it.readLimited(MaxSourceImageBytes) }
                        prepareImage(bytes)
                    }
                    draft = draft.copy(
                        sleepBackgroundImageBase64 = image,
                        sleepBackgroundMode = "image"
                    )
                }
            }
        }

        val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null && valid) {
                work {
                    val json = ThemeCodec.serialize(draft.copy(name = draft.name.trim()))
                    withContext(Dispatchers.IO) {
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                        .use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }
                    message = "Design exportiert."
                }
            }
        }

        Dialog(
            onDismissRequest = { if (!busy) onDismiss() },
               properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                Modifier
                .fillMaxWidth(.94f)
                .widthIn(max = 560.dp)
                .fillMaxHeight(.92f),
                    shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                       verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Kinderplayer-Design",
                         style = MaterialTheme.typography.titleLarge
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                draft = ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow()
                                message = null
                            }
                        ) {
                            Text("Prinzessin")
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                draft = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow()
                                message = null
                            }
                        ) {
                            Text("Ozean")
                        }
                    }

                    Text(
                        "Vorschau Kinderplayer",
                         style = MaterialTheme.typography.titleMedium
                    )

                    Box(
                        Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            previewBackground(
                                draft.backgroundMode,
                                draft.background
                            )
                        )
                    ) {
                        backgroundBitmap?.let {
                            Image(
                                it,
                                null,
                                Modifier.matchParentSize(),
                                  contentScale = ContentScale.Crop
                            )
                        }

                        FlowRow(
                            Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            colors.forEachIndexed { index, value ->
                                val color = previewColor(value)
                                Text(
                                    symbols[index],
                                     Modifier
                                     .background(color, RoundedCornerShape(24.dp))
                                     .padding(10.dp),
                                     color = themeIconColor(color)
                                )
                            }
                        }
                    }

                    Text(
                        "Vorschau Schlaf",
                         style = MaterialTheme.typography.titleMedium
                    )

                    Box(
                        Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            previewBackground(
                                draft.sleepBackgroundMode,
                                draft.sleepBackground
                            )
                        )
                    ) {
                        sleepBitmap?.let {
                            Image(
                                it,
                                null,
                                Modifier.matchParentSize(),
                                  contentScale = ContentScale.Crop
                            )
                        }

                        Text(
                            "Schlafenszeit …",
                             Modifier.align(Alignment.Center),
                             color = themeIconColor(
                                 previewColor(draft.sleepBackground)
                             )
                        )
                    }

                    OutlinedTextField(
                        draft.name,
                        { draft = draft.copy(name = it.take(40)) },
                                      Modifier.fillMaxWidth(),
                                      enabled = !busy,
                                      singleLine = true,
                                      label = { Text("Designname") }
                    )

                    ThemeColorField(
                        label = "Hintergrund",
                        value = draft.background,
                        busy = busy
                    ) { hex ->
                        draft = draft.copy(background = hex)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                backgroundImagePicker.launch(
                                    arrayOf("image/png", "image/jpeg")
                                )
                            }
                        ) {
                            Text("Kinderplayer-Bild wählen")
                        }

                        if (draft.backgroundImageBase64 != null) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    draft = draft.copy(
                                        backgroundImageBase64 = null,
                                        backgroundMode = "color"
                                    )
                                }
                            ) {
                                Text("Bild entfernen")
                            }
                        }
                    }

                    ThemeColorField(
                        label = "Schlaf-Hintergrund",
                        value = draft.sleepBackground,
                        busy = busy
                    ) { hex ->
                        draft = draft.copy(sleepBackground = hex)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                sleepImagePicker.launch(
                                    arrayOf("image/png", "image/jpeg")
                                )
                            }
                        ) {
                            Text("Schlaf-Bild wählen")
                        }

                        if (draft.sleepBackgroundImageBase64 != null) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    draft = draft.copy(
                                        sleepBackgroundImageBase64 = null,
                                        sleepBackgroundMode = "color"
                                    )
                                }
                            ) {
                                Text("Bild entfernen")
                            }
                        }
                    }

                    KidThemeEditorGroup.entries.forEach { group ->
                        if (group == KidThemeEditorGroup.BACKGROUND ||
                            group == KidThemeEditorGroup.SLEEP_BACKGROUND
                        ) {
                            return@forEach
                        }

                        Text(
                            group.title,
                             style = MaterialTheme.typography.titleMedium
                        )

                        group.keys.forEach { key ->
                            ThemeColorField(
                                label = buttonLabels.getValue(key),
                                            value = themeButtonColor(draft, key),
                                            busy = busy
                            ) { hex ->
                                draft = draft.withButtonColor(key, hex)
                            }
                        }
                    }

                    Text(
                        "Bilder: PNG oder JPEG, bis 288 KiB und 1600 × 1600 Pixel."
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = {
                                open.launch(
                                    arrayOf(
                                        "application/json",
                                        "application/octet-stream",
                                        "text/plain"
                                    )
                                )
                            }
                        ) {
                            Text("Importieren")
                        }

                        OutlinedButton(
                            enabled = valid && !busy,
                            onClick = { save.launch("klangkiste-theme.json") }
                        ) {
                            Text("Entwurf exportieren")
                        }
                    }

                    if (busy) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }

                    message?.let {
                        Text(it)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = valid && !busy,
                            onClick = {
                                onApply(draft.copy(name = draft.name.trim()))
                                onDismiss()
                            }
                        ) {
                            Text("Anwenden")
                        }

                        TextButton(
                            enabled = !busy,
                            onClick = {
                                onApply(null)
                                onDismiss()
                            }
                        ) {
                            Text("Standard wiederherstellen")
                        }

                        TextButton(
                            enabled = !busy,
                            onClick = onDismiss
                        ) {
                            Text("Abbrechen")
                        }
                    }
                }
            }
        }
    }

    private fun previewBackground(mode: String, hex: String): Color =
        if (mode == "color") previewColor(hex) else Color.LightGray

            private fun previewColor(value: String): Color =
                if (rgb.matches(value)) themeColor(value) else Color.LightGray

                    @OptIn(ExperimentalLayoutApi::class)
                    @Composable
                    private fun ThemeColorField(
                        label: String,
                        value: String,
                        busy: Boolean,
                        onChange: (String) -> Unit
                    ) {
                        var open by remember { mutableStateOf(false) }

                        Column {
                            OutlinedButton(
                                onClick = { open = true },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    Modifier
                                    .size(20.dp)
                                    .background(previewColor(value), RoundedCornerShape(4.dp))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }

                            if (open) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    palette.forEach { color ->
                                        Box(
                                            Modifier
                                            .size(32.dp)
                                            .background(themeColor(color), RoundedCornerShape(6.dp))
                                            .clickable {
                                                onChange(color)
                                                open = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
