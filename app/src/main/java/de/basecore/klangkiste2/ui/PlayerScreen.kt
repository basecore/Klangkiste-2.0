package de.basecore.klangkiste2.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.basecore.klangkiste2.R
import de.basecore.klangkiste2.core.*
import de.basecore.klangkiste2.data.*
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PlayerNavy = Color(0xFF2C3E50)
private val PlayerBlue = Color(0xFF3498DB)
private val PlayerGray = Color(0xFFDFE4EA)
private val PlayerGreen = Color(0xFF2ECC71)
private val PlayerRed = Color(0xFFFF4757)

@Composable
private fun PlayerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp,
    background: Color,
    foreground: Color,
    shape: androidx.compose.ui.graphics.Shape,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(size).shadow(4.dp, shape),
        shape = shape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = background,
            contentColor = foreground,
            disabledContainerColor = background.copy(alpha = .5f),
            disabledContentColor = foreground.copy(alpha = .5f)
        )
    ) { Icon(icon, contentDescription = description, modifier = Modifier.size(size * .52f)) }
}

@Composable
private fun ThemedButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp,
    hex: String,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    PlayerButton(
        icon, description, size,
        themeColor(hex), themeColor(ThemeCodec.foregroundFor(hex)), shape, true, onClick
    )
}

private fun kidTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun KidTimerBadge(seconds: Long, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Row(
        Modifier.background(PlayerNavy.copy(alpha = .92f), RoundedCornerShape(18.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(kidTime(seconds * 1000L), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun KidStatusBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, tint: Color) {
    Row(
        Modifier.background(PlayerNavy.copy(alpha = .92f), RoundedCornerShape(18.dp)).padding(8.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    player: PlayerUiState,
    onPlay: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    onLibrary: () -> Unit,
    onRandom: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDesignEditor: () -> Unit,
    onApplyTheme: (KidTheme?) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = player.theme
    val style = remember(theme.playerStyleJson) { theme.playerStyle }
    val context = LocalContext.current
    val family = remember(style.font) { kidFontFamily(context, style.font) }
    val scale = style.textSizePercent / 100f
    val base = LocalTextStyle.current
    val textStyle = if (family != null) base.copy(fontFamily = family) else base
    val showGrid = false
    val volume = player.volume.coerceIn(0f, 1f)
    val volumeColor = when {
        volume >= .849f -> PlayerRed
        volume >= .549f -> Color(0xFFF1C40F)
        else -> PlayerGreen
    }
    fun position(item: KidPlayerItem): KidPlayerPosition = style.positions[item] ?: DefaultKidPositions.getValue(item)

    ProvideTextStyle(textStyle) {
        BoxWithConstraints(modifier) {
            val w = maxWidth
            val h = maxHeight
            val coverSize = minOf(w * .5f, h * .25f)
            val playSize = (w * .27f).coerceIn(56.dp, 100.dp)
            val sideSize = (w * .18f).coerceIn(44.dp, 68.dp)
            val skipSize = (w * .17f).coerceIn(44.dp, 64.dp)

            @Composable
            fun S(item: KidPlayerItem, content: @Composable () -> Unit) =
                Slot(item, position(item), showGrid, content)

            Layout(
                content = {
                    S(KidPlayerItem.NAVIGATION) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (player.libraryEnabled) {
                                PlayerButton(
                                    Icons.Default.LibraryMusic, "Bibliothek", 48.dp,
                                    Color.White.copy(alpha = .85f), PlayerNavy,
                                    style.shapeFor(KidPlayerItem.NAVIGATION).toShape(), true, onLibrary
                                )
                            }
                            if (player.showDice) {
                                PlayerButton(
                                    Icons.Default.Casino, "Zufälliges Hörspiel", 48.dp,
                                    Color.White.copy(alpha = .85f), PlayerNavy,
                                    style.shapeFor(KidPlayerItem.NAVIGATION).toShape(), player.diceEnabled, onRandom
                                )
                            }
                        }
                    }
                    S(KidPlayerItem.STATUS) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            player.sleepSeconds?.let { seconds ->
                                KidTimerBadge(seconds, Icons.Default.Bedtime, Color(0xFFF1C40F))
                            }
                            player.dailySeconds?.let { seconds ->
                                KidTimerBadge(seconds, Icons.Default.Timer, Color(0xFF74B9FF))
                            }
                            if (player.showBattery) {
                                KidStatusBadge(
                                    Icons.Default.BatteryFull,
                                    "Akku: ${player.battery ?: "unbekannt"} Prozent",
                                    if ((player.battery ?: 100) <= 20) PlayerRed else Color(0xFF55D993)
                                )
                            }
                            if (player.showWifi) {
                                val ok = player.wifi == true
                                KidStatusBadge(
                                    if (ok) Icons.Default.Wifi else Icons.Default.WifiOff,
                                    if (ok) "WLAN verbunden" else "Kein WLAN verbunden",
                                    if (ok) Color(0xFF55D993) else Color(0xFFFFAD5A)
                                )
                            }
                        }
                    }
                    S(KidPlayerItem.AUDIOBOOK_TEXT) {
                        Column(
                            Modifier.width(w * .9f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                player.title,
                                Modifier.fillMaxWidth().background(Color.White.copy(alpha = .8f), RoundedCornerShape(15.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                                color = PlayerNavy, fontWeight = FontWeight.ExtraBold, fontSize = (24 * scale).sp,
                                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                            if (player.meta.isNotBlank()) Text(
                                player.meta,
                                Modifier.background(Color.White.copy(alpha = .8f), CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
                                color = PlayerNavy, fontSize = (12 * scale).sp, textAlign = TextAlign.Center
                            )
                        }
                    }
                    S(KidPlayerItem.COVER) {
                        val shape = RoundedCornerShape(20.dp)
                        Box(
                            Modifier.size(coverSize).clip(shape).background(PlayerGray).border(3.dp, Color.White, shape),
                            contentAlignment = Alignment.Center
                        ) {
                            val bitmap = player.coverBitmap
                            if (bitmap != null) {
                                Image(bitmap.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                            } else {
                                Icon(Icons.Default.MusicNote, null, tint = PlayerNavy, modifier = Modifier.fillMaxSize(.5f))
                            }
                        }
                    }
                    S(KidPlayerItem.VOLUME_DOWN) {
                        ThemedButton(Icons.Default.Remove, "Leiser", sideSize, theme.volumeDown, style.shapeFor(KidPlayerItem.VOLUME_DOWN).toShape(), onVolumeDown)
                    }
                    S(KidPlayerItem.PLAYBACK) {
                        ThemedButton(
                            if (player.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            if (player.playing) "Pause" else "Wiedergabe", playSize,
                            if (player.playing) theme.pause else theme.play,
                            style.shapeFor(KidPlayerItem.PLAYBACK).toShape(), onPlay
                        )
                    }
                    S(KidPlayerItem.VOLUME_UP) {
                        ThemedButton(Icons.Default.Add, "Lauter", sideSize, theme.volumeUp, style.shapeFor(KidPlayerItem.VOLUME_UP).toShape(), onVolumeUp)
                    }
                    S(KidPlayerItem.VOLUME_LEVEL) {
                        LinearProgressIndicator(
                            progress = { volume },
                            modifier = Modifier.width(w * .84f).height(16.dp).clip(CircleShape).semantics { contentDescription = "Lautstärke" },
                            color = volumeColor, trackColor = Color.White.copy(alpha = .78f)
                        )
                    }
                    S(KidPlayerItem.PREVIOUS) {
                        ThemedButton(Icons.Default.SkipPrevious, "Hörspiel von vorn", skipSize, theme.previous, style.shapeFor(KidPlayerItem.PREVIOUS).toShape(), onPrevious)
                    }
                    S(KidPlayerItem.REWIND) {
                        ThemedButton(Icons.Default.FastRewind, "30 Sekunden zurück", skipSize, theme.rewind, style.shapeFor(KidPlayerItem.REWIND).toShape(), onRewind)
                    }
                    S(KidPlayerItem.FORWARD) {
                        ThemedButton(Icons.Default.FastForward, "30 Sekunden vor", skipSize, theme.forward, style.shapeFor(KidPlayerItem.FORWARD).toShape(), onForward)
                    }
                    S(KidPlayerItem.NEXT) {
                        ThemedButton(Icons.Default.SkipNext, "Nächstes Kapitel oder nächste Datei", skipSize, theme.next, style.shapeFor(KidPlayerItem.NEXT).toShape(), onNext)
                    }
                    S(KidPlayerItem.TIMELINE) {
                        Column(
                            Modifier.width(w * .9f).background(Color.White.copy(alpha = .85f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (player.durationMs > 0) "−${kidTime((player.durationMs - player.positionMs).coerceAtLeast(0L))}" else "${kidTime(player.positionMs)} / ${kidTime(player.durationMs)}",
                                color = PlayerNavy, fontSize = (17 * scale).sp, fontWeight = FontWeight.Bold
                            )
                            Slider(
                                value = player.positionMs.coerceIn(0L, player.durationMs.coerceAtLeast(0L)).toFloat(),
                                onValueChange = { onSeek(it.toLong()) },
                                enabled = player.durationMs > 0,
                                modifier = Modifier.semantics { contentDescription = "Wiedergabeposition" },
                                valueRange = 0f..player.durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(thumbColor = PlayerBlue, activeTrackColor = PlayerBlue)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxSize().then(
                    if (showGrid) Modifier.drawBehind {
                        for (i in 1 until 20) {
                            val x = size.width * i / 20f
                            val y = size.height * i / 20f
                            drawLine(Color.White.copy(alpha = .28f), Offset(x, 0f), Offset(x, size.height))
                            drawLine(Color.White.copy(alpha = .28f), Offset(0f, y), Offset(size.width, y))
                        }
                    } else Modifier
                )
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val placed = measurables.map { Pair(it.layoutId as KidPlayerItem, it.measure(loose)) }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placed.forEach { entry ->
                        val item = entry.first
                        val placeable = entry.second
                        val travelX = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                        val travelY = (constraints.maxHeight - placeable.height).coerceAtLeast(0)
                        val offset = position(item).offsetPx(travelX, travelY)
                        placeable.place(offset.first, offset.second)
                    }
                }
            }
            player.notice?.let { message ->
                Text(
                    message,
                    Modifier.align(Alignment.TopCenter).padding(top = 56.dp).fillMaxWidth(.9f)
                        .background(Color.White, RoundedCornerShape(15.dp)).padding(10.dp),
                    color = PlayerNavy, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = (18 * scale).sp
                )
            }
        }
    }
}

@Composable
private fun Slot(
    item: KidPlayerItem, position: KidPlayerPosition, showGrid: Boolean, content: @Composable () -> Unit
) {
    Box(Modifier.layoutId(item)) { content() }
}

@Composable
private fun KidThemeBackground(theme: KidTheme, modifier: Modifier = Modifier) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, theme.backgroundImageBase64, theme.backgroundMode) {
        value = null
        val data = theme.backgroundImageBase64
        if (theme.backgroundMode == "image" && data != null) {
            value = withContext(Dispatchers.IO) {
                runCatching { decodeThemeBitmap(Base64.getDecoder().decode(data)).asImageBitmap() }.getOrNull()
            }
        }
    }
    val fill = if (theme.backgroundMode == "color") runCatching { themeColor(theme.background) }.getOrDefault(Color.LightGray) else Color.LightGray
    Box(modifier.background(fill)) {
        if (theme.backgroundMode == "original") {
            Image(painterResource(R.drawable.kids_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else if (theme.backgroundMode == "image") {
            bitmap?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        }
    }
}

@Composable
fun PlayerScreenWithBackground(
    player: PlayerUiState,
    onPlay: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    onLibrary: () -> Unit,
    onRandom: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDesignEditor: () -> Unit,
    onApplyTheme: (KidTheme?) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        KidThemeBackground(player.theme, Modifier.matchParentSize())
        PlayerScreen(
            player, onPlay, onVolumeDown, onVolumeUp, onPrevious, onRewind, onForward, onNext,
            onLibrary, onRandom, onSeek, onOpenSettings, onOpenDesignEditor, onApplyTheme, onDismissNotice,
            Modifier.matchParentSize()
        )
    }
}
