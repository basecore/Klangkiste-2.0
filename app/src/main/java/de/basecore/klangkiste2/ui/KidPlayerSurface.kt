package de.basecore.klangkiste2.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.basecore.klangkiste2.R
import de.basecore.klangkiste2.core.*
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val KidNavy = Color(0xFF2C3E50)
private val KidBlue = Color(0xFF3498DB)
private val KidGray = Color(0xFFDFE4EA)
private val KidGreen = Color(0xFF2ECC71)
private val KidRed = Color(0xFFFF4757)

internal class KidPlayerState(
    val title: String,
    val meta: String = "",
    val playing: Boolean = false,
    val volume: Float = .5f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val libraryEnabled: Boolean = true,
    val showDice: Boolean = false,
    val diceEnabled: Boolean = true,
    val sleepSeconds: Long? = null,
    val dailySeconds: Long? = null,
    val showBattery: Boolean = false,
    val battery: Int? = null,
    val showWifi: Boolean = false,
    val wifi: Boolean? = null,
    val notice: String? = null
)

internal class KidPlayerActions(
    val onPlay: () -> Unit = {},
    val onVolumeDown: () -> Unit = {},
    val onVolumeUp: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onRewind: () -> Unit = {},
    val onForward: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onLibrary: () -> Unit = {},
    val onRandom: () -> Unit = {},
    val onSeek: (Long) -> Unit = {}
)

internal class KidEditorHooks(
    val arranging: Boolean,
    val onSelect: (KidPlayerItem) -> Unit,
    val onMove: (KidPlayerItem, KidPlayerPosition) -> Unit,
    val onMoveGroup: (
        starts: Map<KidPlayerItem, Pair<Float, Float>>,
        deltaX: Float,
        deltaY: Float,
        travel: Map<KidPlayerItem, IntArray>,
        snapToGrid: Boolean
    ) -> Unit
)

internal val KidPreviewState = KidPlayerState(
    title = "Die kleine Hexe",
    meta = "Ab 4 J. · 25 min",
    volume = .6f,
    positionMs = 300_000L,
    durationMs = 1_500_000L,
    showDice = true,
    sleepSeconds = 900L,
    dailySeconds = 2700L,
    showBattery = true,
    battery = 80,
    showWifi = true,
    wifi = true
)

internal val KidActionGroup = setOf(
    KidPlayerItem.LIBRARY,
    KidPlayerItem.RANDOM
)

internal val KidStatusGroup = setOf(
    KidPlayerItem.SLEEP_TIMER,
    KidPlayerItem.LISTENING_TIMER,
    KidPlayerItem.BATTERY,
    KidPlayerItem.WIFI
)

internal fun kidGroupOf(item: KidPlayerItem): Set<KidPlayerItem>? = when {
    item in KidActionGroup -> KidActionGroup
    item in KidStatusGroup -> KidStatusGroup
    else -> null
}

internal fun KidButtonShape.toShape(): Shape = when (this) {
    KidButtonShape.CIRCLE -> CircleShape
    KidButtonShape.ROUNDED -> RoundedCornerShape(28)
    KidButtonShape.SQUARE -> RoundedCornerShape(8)
}

private fun kidTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
internal fun KidPreviewCover(modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .clip(shape)
            .background(KidGray)
            .border(3.dp, Color.White, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.MusicNote,
            null,
            tint = KidNavy,
            modifier = Modifier.fillMaxSize(.5f)
        )
    }
}

internal fun defaultThemeBackground(theme: KidTheme): Int = when (theme.name.trim().lowercase()) {
    "ozean" -> R.drawable.ocean_background
    "prinzessin" -> R.drawable.princess_background
    else -> R.drawable.kids_background
}

@Composable
internal fun KidThemeBackground(theme: KidTheme, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = theme.backgroundImageBase64,
        key2 = theme.backgroundMode
    ) {
        value = null
        val data = theme.backgroundImageBase64
        if (theme.backgroundMode == "image" && data != null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    decodeThemeBitmap(Base64.getDecoder().decode(data)).asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val fill = if (theme.backgroundMode == "color") {
        runCatching { themeColor(theme.background) }.getOrDefault(Color.LightGray)
    } else {
        Color.LightGray
    }

    Box(modifier.background(fill)) {
        if (theme.backgroundMode == "original") {
            Image(
                painterResource(defaultThemeBackground(theme)),
                null,
                Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else if (theme.backgroundMode == "image") {
            bitmap?.let {
                Image(
                    it,
                    null,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

@Composable
internal fun KidThemePreview(theme: KidTheme, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(16.dp))) {
        KidThemeBackground(theme, Modifier.matchParentSize())
        KidPlayerSurface(
            theme = theme,
            state = KidPreviewState,
            actions = KidPlayerActions(),
            cover = { KidPreviewCover(it) },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun KidButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    background: Color,
    foreground: Color,
    shape: Shape,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(size)
            .shadow(4.dp, shape),
        shape = shape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = background,
            contentColor = foreground,
            disabledContainerColor = background.copy(alpha = .5f),
            disabledContentColor = foreground.copy(alpha = .5f)
        )
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(size * .52f)
        )
    }
}

@Composable
private fun ThemedButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    hex: String,
    shape: Shape,
    onClick: () -> Unit
) {
    KidButton(
        icon = icon,
        description = description,
        size = size,
        background = themeColor(hex),
        foreground = themeColor(ThemeCodec.foregroundFor(hex)),
        shape = shape,
        enabled = true,
        onClick = onClick
    )
}

@Composable
private fun KidTimerBadge(seconds: Long, icon: ImageVector, tint: Color) {
    Row(
        Modifier
            .background(KidNavy.copy(alpha = .92f), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            kidTime(seconds * 1000L),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun KidStatusBadge(icon: ImageVector, description: String, tint: Color) {
    Row(
        Modifier
            .background(KidNavy.copy(alpha = .92f), RoundedCornerShape(18.dp))
            .padding(8.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun Slot(
    item: KidPlayerItem,
    hooks: KidEditorHooks?,
    position: KidPlayerPosition,
    positionOf: (KidPlayerItem) -> KidPlayerPosition,
    travel: Map<KidPlayerItem, IntArray>,
    snap: Boolean,
    content: @Composable () -> Unit
) {
    val currentHooks by rememberUpdatedState(hooks)
    val currentPosition by rememberUpdatedState(position)
    var dragged by remember { mutableStateOf(Offset.Zero) }
    var groupStarts by remember {
        mutableStateOf<Map<KidPlayerItem, Pair<Float, Float>>>(emptyMap())
    }
    val group = remember(item) { kidGroupOf(item) }

    Box(Modifier.layoutId(item)) {
        content()

        if (hooks != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .border(
                        1.5.dp,
                        Color.White.copy(alpha = .9f),
                        RoundedCornerShape(10.dp)
                    )
                    .pointerInput(item, hooks.arranging, snap) {
                        if (hooks.arranging) {
                            detectDragGestures(
                                onDragStart = {
                                    val itemTravel = travel[item]
                                    if (itemTravel != null) {
                                        val start = currentPosition.offsetPx(
                                            itemTravel[0],
                                            itemTravel[1]
                                        )
                                        dragged = Offset(
                                            start.first.toFloat(),
                                            start.second.toFloat()
                                        )
                                    }

                                    if (group != null) {
                                        groupStarts = group.associateWith { member ->
                                            val memberTravel = travel[member]
                                            if (memberTravel == null) {
                                                0f to 0f
                                            } else {
                                                val memberPosition = positionOf(member)
                                                val start = memberPosition.offsetPx(
                                                    memberTravel[0],
                                                    memberTravel[1]
                                                )
                                                start.first.toFloat() to
                                                    start.second.toFloat()
                                            }
                                        }
                                    }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragged += amount

                                    val itemTravel = travel[item]
                                    if (itemTravel != null) {
                                        if (group != null) {
                                            currentHooks?.onMoveGroup?.invoke(
                                                groupStarts,
                                                dragged.x,
                                                dragged.y,
                                                travel,
                                                snap
                                            )
                                        } else {
                                            currentHooks?.onMove?.invoke(
                                                item,
                                                KidPlayerPosition.fromOffsetPx(
                                                    dragged.x,
                                                    dragged.y,
                                                    itemTravel[0],
                                                    itemTravel[1],
                                                    snap
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                        } else {
                            detectTapGestures {
                                currentHooks?.onSelect?.invoke(item)
                            }
                        }
                    }
            )
        }
    }
}

@Composable
internal fun KidPlayerSurface(
    theme: KidTheme,
    state: KidPlayerState,
    actions: KidPlayerActions,
    cover: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    hooks: KidEditorHooks? = null
) {
    val style = remember(theme.playerStyleJson) { theme.playerStyle }
    val context = LocalContext.current
    val family = remember(style.font) { kidFontFamily(context, style.font) }
    val scale = style.textSizePercent / 100f
    val travel = remember { HashMap<KidPlayerItem, IntArray>() }
    val base = LocalTextStyle.current
    val textStyle = if (family != null) base.copy(fontFamily = family) else base
    val showGrid = hooks?.arranging == true && style.snapToGrid
    val volume = state.volume.coerceIn(0f, 1f)

    val volumeColor = when {
        volume >= .849f -> KidRed
        volume >= .549f -> Color(0xFFF1C40F)
        else -> KidGreen
    }

    fun position(item: KidPlayerItem): KidPlayerPosition =
        style.positions[item] ?: DefaultKidPositions.getValue(item)

    ProvideTextStyle(textStyle) {
        BoxWithConstraints(modifier) {
            val width = maxWidth
            val height = maxHeight
            val coverSize = minOf(width * .5f, height * .25f)
            val playSize = (width * .27f).coerceIn(56.dp, 100.dp)
            val sideSize = (width * .18f).coerceIn(44.dp, 68.dp)
            val skipSize = (width * .17f).coerceIn(44.dp, 64.dp)

            @Composable
            fun S(
                item: KidPlayerItem,
                content: @Composable () -> Unit
            ) = Slot(
                item = item,
                hooks = hooks,
                position = position(item),
                positionOf = { position(it) },
                travel = travel,
                snap = style.snapToGrid,
                content = content
            )

            Layout(
                content = {
                    if (state.libraryEnabled) {
                        S(KidPlayerItem.LIBRARY) {
                            KidButton(
                                Icons.Default.LibraryMusic,
                                "Bibliothek",
                                48.dp,
                                Color.White.copy(alpha = .85f),
                                KidNavy,
                                style.shapeFor(KidPlayerItem.LIBRARY).toShape(),
                                true,
                                actions.onLibrary
                            )
                        }
                    }

                    if (state.showDice) {
                        S(KidPlayerItem.RANDOM) {
                            KidButton(
                                Icons.Default.Casino,
                                "Zufälliges Hörspiel",
                                48.dp,
                                Color.White.copy(alpha = .85f),
                                KidNavy,
                                style.shapeFor(KidPlayerItem.RANDOM).toShape(),
                                state.diceEnabled,
                                actions.onRandom
                            )
                        }
                    }

                    if (state.showBattery) {
                        S(KidPlayerItem.BATTERY) {
                            KidStatusBadge(
                                Icons.Default.BatteryFull,
                                "Akku: ${state.battery ?: "unbekannt"} Prozent",
                                if ((state.battery ?: 100) <= 20) {
                                    KidRed
                                } else {
                                    Color(0xFF55D993)
                                }
                            )
                        }
                    }

                    if (state.showWifi) {
                        S(KidPlayerItem.WIFI) {
                            val connected = state.wifi == true
                            KidStatusBadge(
                                if (connected) Icons.Default.Wifi else Icons.Default.WifiOff,
                                if (connected) {
                                    "WLAN verbunden"
                                } else {
                                    "Kein WLAN verbunden"
                                },
                                if (connected) {
                                    Color(0xFF55D993)
                                } else {
                                    Color(0xFFFFAD5A)
                                }
                            )
                        }
                    }

                    state.sleepSeconds?.let { seconds ->
                        S(KidPlayerItem.SLEEP_TIMER) {
                            KidTimerBadge(
                                seconds,
                                Icons.Default.Bedtime,
                                Color(0xFFF1C40F)
                            )
                        }
                    }

                    state.dailySeconds?.let { seconds ->
                        S(KidPlayerItem.LISTENING_TIMER) {
                            KidTimerBadge(
                                seconds,
                                Icons.Default.Timer,
                                Color(0xFF74B9FF)
                            )
                        }
                    }

                    S(KidPlayerItem.AUDIOBOOK_TEXT) {
                        Column(
                            Modifier.width(width * .9f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                state.title,
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Color.White.copy(alpha = .8f),
                                        RoundedCornerShape(15.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                color = KidNavy,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (24 * scale).sp,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (state.meta.isNotBlank()) {
                                Text(
                                    state.meta,
                                    Modifier
                                        .background(
                                            Color.White.copy(alpha = .8f),
                                            CircleShape
                                        )
                                        .padding(horizontal = 9.dp, vertical = 2.dp),
                                    color = KidNavy,
                                    fontSize = (12 * scale).sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    S(KidPlayerItem.COVER) {
                        cover(Modifier.size(coverSize))
                    }

                    S(KidPlayerItem.VOLUME_DOWN) {
                        ThemedButton(
                            Icons.Default.Remove,
                            "Leiser",
                            sideSize,
                            theme.volumeDown,
                            style.shapeFor(KidPlayerItem.VOLUME_DOWN).toShape(),
                            actions.onVolumeDown
                        )
                    }

                    S(KidPlayerItem.PLAYBACK) {
                        ThemedButton(
                            if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            if (state.playing) "Pause" else "Wiedergabe",
                            playSize,
                            if (state.playing) theme.pause else theme.play,
                            style.shapeFor(KidPlayerItem.PLAYBACK).toShape(),
                            actions.onPlay
                        )
                    }

                    S(KidPlayerItem.VOLUME_UP) {
                        ThemedButton(
                            Icons.Default.Add,
                            "Lauter",
                            sideSize,
                            theme.volumeUp,
                            style.shapeFor(KidPlayerItem.VOLUME_UP).toShape(),
                            actions.onVolumeUp
                        )
                    }

                    S(KidPlayerItem.VOLUME_LEVEL) {
                        LinearProgressIndicator(
                            progress = { volume },
                            modifier = Modifier
                                .width(width * .84f)
                                .height(16.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = "Lautstärke" },
                            color = volumeColor,
                            trackColor = Color.White.copy(alpha = .78f)
                        )
                    }

                    S(KidPlayerItem.PREVIOUS) {
                        ThemedButton(
                            Icons.Default.SkipPrevious,
                            "Hörspiel von vorn",
                            skipSize,
                            theme.previous,
                            style.shapeFor(KidPlayerItem.PREVIOUS).toShape(),
                            actions.onPrevious
                        )
                    }

                    S(KidPlayerItem.REWIND) {
                        ThemedButton(
                            Icons.Default.FastRewind,
                            "30 Sekunden zurück",
                            skipSize,
                            theme.rewind,
                            style.shapeFor(KidPlayerItem.REWIND).toShape(),
                            actions.onRewind
                        )
                    }

                    S(KidPlayerItem.FORWARD) {
                        ThemedButton(
                            Icons.Default.FastForward,
                            "30 Sekunden vor",
                            skipSize,
                            theme.forward,
                            style.shapeFor(KidPlayerItem.FORWARD).toShape(),
                            actions.onForward
                        )
                    }

                    S(KidPlayerItem.NEXT) {
                        ThemedButton(
                            Icons.Default.SkipNext,
                            "Nächstes Kapitel oder nächste Datei",
                            skipSize,
                            theme.next,
                            style.shapeFor(KidPlayerItem.NEXT).toShape(),
                            actions.onNext
                        )
                    }

                    S(KidPlayerItem.TIMELINE) {
                        Column(
                            Modifier
                                .width(width * .9f)
                                .background(
                                    Color.White.copy(alpha = .85f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (state.durationMs > 0) {
                                    "−${kidTime(
                                        (state.durationMs - state.positionMs)
                                            .coerceAtLeast(0L)
                                    )}"
                                } else {
                                    "${kidTime(state.positionMs)} / " +
                                        kidTime(state.durationMs)
                                },
                                color = KidNavy,
                                fontSize = (17 * scale).sp,
                                fontWeight = FontWeight.Bold
                            )

                            Slider(
                                value = state.positionMs
                                    .coerceIn(0L, state.durationMs.coerceAtLeast(0L))
                                    .toFloat(),
                                onValueChange = { actions.onSeek(it.toLong()) },
                                enabled = state.durationMs > 0,
                                modifier = Modifier.semantics {
                                    contentDescription = "Wiedergabeposition"
                                },
                                valueRange = 0f..state.durationMs
                                    .coerceAtLeast(1L)
                                    .toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = KidBlue,
                                    activeTrackColor = KidBlue
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (showGrid) {
                            Modifier.drawBehind {
                                for (index in 1 until 20) {
                                    val x = size.width * index / 20f
                                    val y = size.height * index / 20f
                                    drawLine(
                                        Color.White.copy(alpha = .28f),
                                        Offset(x, 0f),
                                        Offset(x, size.height)
                                    )
                                    drawLine(
                                        Color.White.copy(alpha = .28f),
                                        Offset(0f, y),
                                        Offset(size.width, y)
                                    )
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val placed = measurables.map {
                    Pair(it.layoutId as KidPlayerItem, it.measure(loose))
                }

                layout(constraints.maxWidth, constraints.maxHeight) {
                    placed.forEach { entry ->
                        val item = entry.first
                        val placeable = entry.second
                        val travelX =
                            (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                        val travelY =
                            (constraints.maxHeight - placeable.height).coerceAtLeast(0)

                        travel[item] = intArrayOf(travelX, travelY)

                        val offset = position(item).offsetPx(travelX, travelY)
                        placeable.place(offset.first, offset.second)
                    }
                }
            }

            state.notice?.let { message ->
                Text(
                    message,
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                        .fillMaxWidth(.9f)
                        .background(Color.White, RoundedCornerShape(15.dp))
                        .padding(10.dp),
                    color = KidNavy,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    fontSize = (18 * scale).sp
                )
            }
        }
    }
}
