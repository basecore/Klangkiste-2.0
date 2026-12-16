package de.basecore.klangkiste2.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.JsonReader
import android.util.JsonToken
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.basecore.klangkiste2.core.KidButtonShape
import de.basecore.klangkiste2.core.KidPlayerFont
import de.basecore.klangkiste2.core.KidPlayerItem
import de.basecore.klangkiste2.core.KidPlayerPosition
import de.basecore.klangkiste2.core.KidPlayerStyle
import de.basecore.klangkiste2.core.KidTheme
import de.basecore.klangkiste2.core.MAX_KID_TEXT_PERCENT
import de.basecore.klangkiste2.core.MIN_KID_TEXT_PERCENT
import de.basecore.klangkiste2.core.ThemeCodec
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Base64
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MaxThemeBytes = 512 * 1024
private const val MaxImageBytes = 288 * 1024
private const val MaxSourceImageBytes = 10 * 1024 * 1024

private val buttonKeys = listOf(
    "play",
    "pause",
    "volumeUp",
    "volumeDown",
    "previous",
    "rewind",
    "forward",
    "next"
)

private val rgb = Regex("#[0-9a-fA-F]{6}")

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
    require(bytes.size in 1..MaxImageBytes) {
        "Das Bild ist leer oder größer als 288 KiB."
    }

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
    require(bounds.outWidth > 0 && bounds.outHeight > 0) {
        "Das Bild kann nicht gelesen werden."
    }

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
                "sleepBackgroundImageBase64",
                "backgroundMode",
                "sleepBackgroundMode" -> reader.readString()

                "version" -> {
                    require(
                        reader.peek() == JsonToken.NUMBER &&
                            reader.nextString() == "1"
                    ) { "Nicht unterstützte Theme-Version." }
                }

                "playerStyle" -> {
                    require(reader.peek() == JsonToken.BEGIN_OBJECT) {
                        "Ungültige Kinderplayer-Einstellungen."
                    }
                    reader.skipValue()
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
                    require(buttons.size == buttonKeys.size) {
                        "Tastenfarben fehlen."
                    }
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

private fun slotsOf(item: KidPlayerItem): List<Pair<String, String>> = when (item) {
    KidPlayerItem.PLAYBACK -> listOf(
        "play" to "Wiedergabe",
        "pause" to "Pause"
    )
    KidPlayerItem.VOLUME_DOWN -> listOf("volumeDown" to "Leiser")
    KidPlayerItem.VOLUME_UP -> listOf("volumeUp" to "Lauter")
    KidPlayerItem.PREVIOUS -> listOf("previous" to "Zum Anfang")
    KidPlayerItem.REWIND -> listOf("rewind" to "30 s zurück")
    KidPlayerItem.FORWARD -> listOf("forward" to "30 s vor")
    KidPlayerItem.NEXT -> listOf("next" to "Weiter")
    else -> emptyList()
}

private fun itemLabel(item: KidPlayerItem): String = when (item) {
    KidPlayerItem.PLAYBACK -> "Wiedergabe / Pause"
    KidPlayerItem.VOLUME_DOWN -> "Leiser"
    KidPlayerItem.VOLUME_UP -> "Lauter"
    KidPlayerItem.PREVIOUS -> "Zum Anfang"
    KidPlayerItem.REWIND -> "30 Sekunden zurück"
    KidPlayerItem.FORWARD -> "30 Sekunden vor"
    KidPlayerItem.NEXT -> "Weiter"
    KidPlayerItem.COVER -> "Cover"
    KidPlayerItem.VOLUME_LEVEL -> "Lautstärkeanzeige"
    KidPlayerItem.TIMELINE -> "Zeitleiste"
    KidPlayerItem.AUDIOBOOK_TEXT -> "Hörbuch-Text"
    KidPlayerItem.LIBRARY -> "Bibliothek"
    KidPlayerItem.RANDOM -> "Zufall (Würfel)"
    KidPlayerItem.SLEEP_TIMER -> "Sleep-Timer"
    KidPlayerItem.LISTENING_TIMER -> "Hörzeit-Timer"
    KidPlayerItem.BATTERY -> "Akku"
    KidPlayerItem.WIFI -> "WLAN"
}

private fun KidTheme.colorOf(slot: String): String = when (slot) {
    "play" -> play
    "pause" -> pause
    "volumeUp" -> volumeUp
    "volumeDown" -> volumeDown
    "previous" -> previous
    "rewind" -> rewind
    "forward" -> forward
    else -> next
}

private fun KidTheme.withColor(slot: String, hex: String): KidTheme = when (slot) {
    "play" -> copy(play = hex)
    "pause" -> copy(pause = hex)
    "volumeUp" -> copy(volumeUp = hex)
    "volumeDown" -> copy(volumeDown = hex)
    "previous" -> copy(previous = hex)
    "rewind" -> copy(rewind = hex)
    "forward" -> copy(forward = hex)
    else -> copy(next = hex)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KidThemeEditor(
    active: KidTheme?,
    onApply: (KidTheme?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current

    var draft by remember {
        mutableStateOf(
            active ?: ThemeCodec.parse(ThemeCodec.STANDARD_JSON).getOrThrow()
        )
    }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var arranging by remember { mutableStateOf(false) }
    var editItem by remember { mutableStateOf<KidPlayerItem?>(null) }
    var editBackground by remember { mutableStateOf(false) }
    var editSleepBackground by remember { mutableStateOf(false) }

    val style = remember(draft.playerStyleJson) { draft.playerStyle }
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

    val sleepTextColor = if (draft.sleepBackgroundMode == "color") {
        themeIconColor(previewColor(draft.sleepBackground))
    } else {
        Color.White
    }

    val sleepFontFamily = remember(style.font) {
        kidFontFamily(context, style.font)
    }

    fun updateStyle(change: (KidPlayerStyle) -> KidPlayerStyle) {
        draft = draft.withPlayerStyle(change(draft.playerStyle))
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
                    "Datei konnte nicht verarbeitet werden: " +
                        "${error.message ?: error::class.simpleName}. " +
                        "Das aktive Design bleibt unverändert."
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

                val presetNames = setOf("standard", "prinzessin", "ozean")
                val presetKey = draft.name.trim().lowercase().let { if (it in presetNames) it else "eigenes" }
                val customTheme = remember {
                    active?.takeIf { it.name.trim().lowercase() !in presetNames }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = presetKey == "standard",
                        enabled = !busy,
                        onClick = {
                            draft = ThemeCodec.parse(ThemeCodec.STANDARD_JSON).getOrThrow()
                            message = null
                        },
                        label = { Text("Standard") }
                    )
                    FilterChip(
                        selected = presetKey == "prinzessin",
                        enabled = !busy,
                        onClick = {
                            draft = ThemeCodec.parse(ThemeCodec.PRINCESS_JSON).getOrThrow()
                            message = null
                        },
                        label = { Text("Prinzessin") }
                    )
                    FilterChip(
                        selected = presetKey == "ozean",
                        enabled = !busy,
                        onClick = {
                            draft = ThemeCodec.parse(ThemeCodec.OCEAN_JSON).getOrThrow()
                            message = null
                        },
                        label = { Text("Ozean") }
                    )
                    FilterChip(
                        selected = presetKey == "eigenes",
                        enabled = !busy,
                        onClick = {
                            if (presetKey != "eigenes") {
                                draft = customTheme ?: draft.copy(name = "Eigenes")
                            }
                            message = null
                        },
                        label = { Text("Eigenes") }
                    )
                }

                Text(
                    "Vorschau Kinderplayer",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    if (arranging) {
                        "Anordnen: Bibliothek und Würfel sowie Sleep-Timer, Hörzeit-Timer, Akku und WLAN werden gemeinsam verschoben. Alle anderen Elemente werden einzeln verschoben."
                    } else {
                        "Tippe auf eine Taste oder ein Element, um Farbe und Form zu bearbeiten. Tippe auf den Hintergrund oder den Stift, um den Hintergrund zu ändern."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .widthIn(max = 300.dp)
                            .fillMaxWidth()
                            .aspectRatio(configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat())
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val previewScale = (maxWidth.value / configuration.screenWidthDp.toFloat()).coerceIn(0.1f, 1f)
                            val previewDensity = LocalDensity.current
                            CompositionLocalProvider(
                                LocalDensity provides Density(
                                    density = previewDensity.density * previewScale,
                                    fontScale = previewDensity.fontScale
                                )
                            ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                            ) {
                        KidThemeBackground(
                            draft,
                            Modifier
                                .matchParentSize()
                                .pointerInput(Unit) {
                                    detectTapGestures { editBackground = true }
                                }
                        )

                        KidPlayerSurface(
                            draft,
                            KidPreviewState,
                            KidPlayerActions(),
                            { KidPreviewCover(it) },
                            Modifier.fillMaxSize(),
                            hooks = KidEditorHooks(
                                arranging = arranging,
                                onSelect = { item -> editItem = item },
                                onMove = { item, position ->
                                    updateStyle { current ->
                                        current.copy(
                                            positions = current.positions +
                                                (item to position)
                                        )
                                    }
                                },
                                onMoveGroup = { starts, deltaX, deltaY, travel, snap ->
                                    updateStyle { current ->
                                        val updated = starts.entries.fold(
                                            current.positions
                                        ) { positions, entry ->
                                            val member = entry.key
                                            val memberTravel = travel[member]

                                            if (memberTravel == null) {
                                                positions
                                            } else {
                                                val moved =
                                                    KidPlayerPosition.fromOffsetPx(
                                                        entry.value.first + deltaX,
                                                        entry.value.second + deltaY,
                                                        memberTravel[0],
                                                        memberTravel[1],
                                                        snap
                                                    )
                                                positions + (member to moved)
                                            }
                                        }

                                        current.copy(positions = updated)
                                    }
                                }
                            )
                        )

                        FilledTonalIconButton(
                            onClick = { editBackground = true },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(48.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Hintergrund bearbeiten"
                            )
                        }
                            }
                            }
                        }
                    }
                }

                Text(
                    "Anordnen",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Switch(arranging, { arranging = it })
                    Text("Elemente ziehen statt antippen")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Switch(
                        style.snapToGrid,
                        { value ->
                            updateStyle { current ->
                                current.copy(snapToGrid = value)
                            }
                        }
                    )
                    Text("Am Raster einrasten (5 %)")
                }

                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        updateStyle { current -> current.resetPositions() }
                    }
                ) {
                    Text("Anordnung zurücksetzen")
                }

                Text(
                    "Schrift",
                    style = MaterialTheme.typography.titleMedium
                )
                TextControls(style) { change -> updateStyle(change) }

                Text(
                    "Tastenform",
                    style = MaterialTheme.typography.titleMedium
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KidButtonShape.entries.forEach { shape ->
                        FilterChip(
                            selected = style.defaultButtonShape == shape,
                            onClick = {
                                updateStyle { current ->
                                    current.copy(defaultButtonShape = shape)
                                }
                            },
                            label = { Text(shape.label) }
                        )
                    }
                }

                Text(
                    "Einzelne Tasten lassen sich in der Vorschau antippen und dort abweichend formen.",
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedTextField(
                    draft.name,
                    { draft = draft.copy(name = it.take(40)) },
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                    label = { Text("Designname") }
                )

                Text(
                    "Vorschau Schlaf",
                    style = MaterialTheme.typography.titleMedium
                )

                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .widthIn(max = 300.dp)
                            .fillMaxWidth()
                            .aspectRatio(configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.toFloat())
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { editSleepBackground = true }
                            }
                    ) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val previewScale = (maxWidth.value / configuration.screenWidthDp.toFloat()).coerceIn(0.1f, 1f)
                            val previewDensity = LocalDensity.current
                            CompositionLocalProvider(
                                LocalDensity provides Density(
                                    density = previewDensity.density * previewScale,
                                    fontScale = previewDensity.fontScale
                                )
                            ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                            ) {
                                if (
                                    draft.sleepBackgroundMode == "image" &&
                                    draft.sleepBackgroundImageBase64 != null
                                ) {
                                    val bitmap = sleepBitmap
                                    if (bitmap != null) {
                                        Image(
                                            bitmap,
                                            null,
                                            Modifier.matchParentSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                } else {
                                    Box(
                                        Modifier
                                            .matchParentSize()
                                            .background(
                                                previewColor(draft.sleepBackground)
                                            )
                                    )
                                }

                                Text(
                                    "Schlafenszeit …",
                                    Modifier.align(Alignment.Center),
                                    color = sleepTextColor,
                                    style = LocalTextStyle.current.copy(
                                        fontFamily = sleepFontFamily,
                                        fontSize = (48 * (style.textSizePercent / 100f)).sp
                                    )
                                )

                                FilledTonalIconButton(
                                    onClick = { editSleepBackground = true },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                        .size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Schlaf-Hintergrund bearbeiten"
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                Text(
                    "Tippe auf die Schlaf-Vorschau, um Farbe oder Bild zu ändern.",
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    "Bilder: PNG oder JPEG, bis 288 KiB und 1600 × 1600 Pixel.",
                    style = MaterialTheme.typography.bodySmall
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

    if (editBackground) {
        AlertDialog(
            onDismissRequest = { editBackground = false },
            title = { Text("Hintergrund") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draft.backgroundMode == "original",
                            onClick = {
                                draft = draft.copy(backgroundMode = "original")
                            },
                            label = { Text("Original") }
                        )

                        FilterChip(
                            selected = draft.backgroundMode == "color",
                            onClick = {
                                draft = draft.copy(backgroundMode = "color")
                            },
                            label = { Text("Farbe") }
                        )

                        FilterChip(
                            selected = draft.backgroundMode == "image",
                            onClick = {
                                if (draft.backgroundImageBase64 != null) {
                                    draft = draft.copy(backgroundMode = "image")
                                } else {
                                    backgroundImagePicker.launch(
                                        arrayOf("image/png", "image/jpeg")
                                    )
                                }
                            },
                            label = { Text("Bild") }
                        )
                    }

                    if (draft.backgroundMode == "color") {
                        ColorPalette(draft.background) { hex ->
                            draft = draft.copy(background = hex)
                        }
                    }

                    if (
                        draft.backgroundMode == "image" ||
                        draft.backgroundImageBase64 != null
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    backgroundImagePicker.launch(
                                        arrayOf("image/png", "image/jpeg")
                                    )
                                }
                            ) {
                                Text("Bild wählen")
                            }

                            if (draft.backgroundImageBase64 != null) {
                                TextButton(
                                    enabled = !busy,
                                    onClick = {
                                        draft = draft.copy(
                                            backgroundImageBase64 = null,
                                            backgroundMode =
                                                if (draft.backgroundMode == "image") {
                                                    "color"
                                                } else {
                                                    draft.backgroundMode
                                                }
                                        )
                                    }
                                ) {
                                    Text("Bild entfernen")
                                }
                            }
                        }
                    }

                    Text(
                        "Bilder: PNG oder JPEG, werden bei Bedarf automatisch verkleinert.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { editBackground = false }) {
                    Text("Fertig")
                }
            }
        )
    }

    if (editSleepBackground) {
        AlertDialog(
            onDismissRequest = { editSleepBackground = false },
            title = { Text("Schlaf-Hintergrund") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draft.sleepBackgroundMode == "color",
                            onClick = {
                                draft = draft.copy(sleepBackgroundMode = "color")
                            },
                            label = { Text("Farbe") }
                        )

                        FilterChip(
                            selected = draft.sleepBackgroundMode == "image",
                            onClick = {
                                if (draft.sleepBackgroundImageBase64 != null) {
                                    draft = draft.copy(sleepBackgroundMode = "image")
                                } else {
                                    sleepImagePicker.launch(
                                        arrayOf("image/png", "image/jpeg")
                                    )
                                }
                            },
                            label = { Text("Bild") }
                        )
                    }

                    if (draft.sleepBackgroundMode == "color") {
                        ColorPalette(draft.sleepBackground) { hex ->
                            draft = draft.copy(sleepBackground = hex)
                        }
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
                            Text("Bild wählen")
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

                    Text(
                        "Bilder: PNG oder JPEG, werden bei Bedarf automatisch verkleinert.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { editSleepBackground = false }) {
                    Text("Fertig")
                }
            }
        )
    }

    editItem?.let { item ->
        val slots = slotsOf(item)

        AlertDialog(
            onDismissRequest = { editItem = null },
            title = { Text(itemLabel(item)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slots.forEach { slot ->
                        Text(
                            slot.second,
                            style = MaterialTheme.typography.titleSmall
                        )
                        ColorPalette(draft.colorOf(slot.first)) { hex ->
                            draft = draft.withColor(slot.first, hex)
                        }
                    }

                    if (item.isButton && slots.isEmpty()) {
                        Text(
                            "Diese Taste hat eine feste Farbe.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (item.isButton) {
                        Text(
                            "Tastenform",
                            style = MaterialTheme.typography.titleSmall
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = style.buttonShapes[item] == null,
                                onClick = {
                                    updateStyle { current ->
                                        current.copy(
                                            buttonShapes =
                                                current.buttonShapes - item
                                        )
                                    }
                                },
                                label = { Text("Standard") }
                            )

                            KidButtonShape.entries.forEach { shape ->
                                FilterChip(
                                    selected = style.buttonShapes[item] == shape,
                                    onClick = {
                                        updateStyle { current ->
                                            current.copy(
                                                buttonShapes = current.buttonShapes +
                                                    (item to shape)
                                            )
                                        }
                                    },
                                    label = { Text(shape.label) }
                                )
                            }
                        }
                    }

                    if (
                        item == KidPlayerItem.AUDIOBOOK_TEXT ||
                        item == KidPlayerItem.TIMELINE
                    ) {
                        Text(
                            "Schrift (gilt für den ganzen Kinderplayer)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextControls(style) { change -> updateStyle(change) }
                    }

                    Text(
                        "Verschieben: Schalter „Elemente ziehen statt antippen“ aktivieren und das Element ziehen.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    TextButton(
                        onClick = {
                            updateStyle { current ->
                                current.copy(positions = current.positions - item)
                            }
                        }
                    ) {
                        Text("Position zurücksetzen")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editItem = null }) {
                    Text("Fertig")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextControls(
    style: KidPlayerStyle,
    onChange: ((KidPlayerStyle) -> KidPlayerStyle) -> Unit
) {
    val context = LocalContext.current

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KidPlayerFont.entries.forEach { font ->
            FilterChip(
                selected = style.font == font,
                onClick = {
                    onChange { current -> current.copy(font = font) }
                },
                label = { Text(font.label) }
            )
        }
    }

    val missing = style.font != KidPlayerFont.SYSTEM &&
        remember(style.font) { kidFontFamily(context, style.font) } == null

    if (missing) {
        Text(
            "Diese Schrift ist in dieser APK nicht enthalten. Die Systemschrift wird verwendet.",
            style = MaterialTheme.typography.bodySmall
        )
    }

    Text("Schriftgröße: ${style.textSizePercent} %")

    Slider(
        value = style.textSizePercent.toFloat(),
        onValueChange = { value ->
            onChange { current ->
                current.copy(
                    textSizePercent = ((value / 5f).roundToInt() * 5)
                        .coerceIn(MIN_KID_TEXT_PERCENT, MAX_KID_TEXT_PERCENT)
                )
            }
        },
        valueRange = MIN_KID_TEXT_PERCENT.toFloat()..MAX_KID_TEXT_PERCENT.toFloat(),
        steps = 14
    )
}

private fun previewBackground(mode: String, hex: String): Color =
    if (mode == "color") previewColor(hex) else Color.LightGray

private fun previewColor(value: String): Color =
    if (rgb.matches(value)) themeColor(value) else Color.LightGray

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPalette(
    selected: String,
    onPick: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        palette.forEach { color ->
            val isSelected = color.equals(selected, ignoreCase = true)

            Box(
                Modifier
                    .size(32.dp)
                    .background(themeColor(color), RoundedCornerShape(6.dp))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Black.copy(alpha = .2f)
                        },
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable {
                        onPick(color)
                    }
            )
        }
    }
}
