package de.basecore.klangkiste2.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.BatteryManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.basecore.klangkiste2.KlangKisteViewModel
import de.basecore.klangkiste2.R
import de.basecore.klangkiste2.core.DailyListeningLedger
import de.basecore.klangkiste2.core.ThemeCodec
import de.basecore.klangkiste2.core.batteryPercent
import de.basecore.klangkiste2.data.AppSettingsEntity
import de.basecore.klangkiste2.data.TrackWithAudio
import java.time.ZonedDateTime
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF2C3E50)
private val Green = Color(0xFF2ECC71)
private val Blue = Color(0xFF3498DB)
private val Gray = Color(0xFFDFE4EA)
private val Red = Color(0xFFFF4757)

internal fun themeColor(hex: String): Color = Color(AndroidColor.parseColor(hex))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(vm: KlangKisteViewModel, active: TrackWithAudio?, settings: AppSettingsEntity, childMode: Boolean, onOpenLibrary: () -> Unit) {
    val playing by vm.isPlaying.collectAsState()
    val pos by vm.positionMs.collectAsState()
    val duration by vm.durationMs.collectAsState()
    val volume by vm.volume.collectAsState()
    val sleepSeconds by vm.sleepSeconds.collectAsState()
    val tracks by vm.tracks.collectAsState()
    val dailySeconds = if (childMode) remainingListeningSeconds() else null
    val notice = if (childMode) rememberChildListeningNotice(playing, volume) else null
    val preferences = rememberKidsLibraryPreferences()
    val showDice = childMode && preferences.randomEnabled
    val showBattery = childMode && settings.showBatteryStatus
    val showWifi = childMode && settings.showWifiStatus
    val batteryLevel by produceBatteryLevel(showBattery)
    val wifiConnected by produceWifiConnected(showWifi)
    val title = active?.track?.title ?: "Bereit zum Spielen!"
    val bg = remember(settings.backgroundColor) { runCatching { Color(AndroidColor.parseColor(settings.backgroundColor)) }.getOrDefault(Navy) }
    val theme = remember(settings.themeJson) {
        settings.themeJson.takeIf { it.isNotBlank() }?.let { json ->
            runCatching { ThemeCodec.parse(json).getOrNull() }.getOrNull()
        }
    }
    val themeImage = theme?.backgroundImageBase64
    val coverShape = RoundedCornerShape(20.dp)
    val volumeLevel = volume.coerceIn(0f, 1f)
    val volumeColor = when {
        volumeLevel >= .849f -> Red
        volumeLevel >= .549f -> Color(0xFFF1C40F)
        else -> Green
    }
    val colorful = childMode && settings.colorfulControls
    val playRandom: () -> Unit = {
        val currentId = vm.currentTrackId.value
        val allowedAge = vm.settings.value.maxAge
        val candidates = vm.tracks.value.filter { it.isKidsRandomCandidate(allowedAge) }
        val alternatives = candidates.filterNot { it.track.id == currentId }
        alternatives.ifEmpty { candidates }.randomOrNull()?.let(vm::playTrack)
    }
    Box(Modifier.fillMaxSize().background(
        when {
            childMode && theme?.backgroundMode == "color" -> themeColor(theme.background)
            childMode && theme == null && settings.backgroundMode == "color" -> bg
            else -> Navy
        }
    )) {
        if (childMode && theme?.backgroundMode == "image") {
            if (themeImage != null) {
                ThemeBackgroundImage(themeImage)
            } else {
                Image(painterResource(R.drawable.kids_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        } else if (childMode && theme?.backgroundMode == "original") {
            Image(painterResource(defaultThemeBackground(theme)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (childMode && theme == null && settings.backgroundMode != "color") {
            val uri = settings.backgroundUri
            if (settings.backgroundMode == "image" && !uri.isNullOrBlank()) FullBackground(uri)
            else Image(painterResource(R.drawable.kids_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (childMode && theme != null) {
            val meta = active?.track?.let { track ->
                listOfNotNull(track.genre, track.ageRecommendation?.let { "Ab $it J." }, track.runtimeMinutes?.let { "$it min" })
                    .filter { it.isNotBlank() }.joinToString(" · ")
            }.orEmpty()
            val hasRandom = remember(tracks, settings.maxAge) { tracks.any { it.isKidsRandomCandidate(settings.maxAge) } }
            KidPlayerSurface(
                theme = theme,
                state = KidPlayerState(
                    title = title, meta = meta, playing = playing, volume = volumeLevel,
                    positionMs = pos, durationMs = duration,
                    libraryEnabled = settings.libraryEnabled, showDice = showDice, diceEnabled = hasRandom,
                    sleepSeconds = sleepSeconds.toLong().takeIf { it > 0 }, dailySeconds = dailySeconds,
                    showBattery = showBattery, battery = batteryLevel, batteryDetailsEnabled = true,
                    showWifi = showWifi, wifi = wifiConnected, notice = notice?.message
                ),
                actions = KidPlayerActions(
                    onPlay = {
                        if (!playing) notice?.onPlayAttempt(volume)
                        vm.togglePlay()
                    },
                    onVolumeDown = { vm.adjustVolume(-.1f) },
                    onVolumeUp = { vm.adjustVolume(.1f) },
                    onPrevious = { vm.restartPlaylist() },
                    onRewind = { vm.skipBack() },
                    onForward = { vm.skipForward() },
                    onNext = { vm.nextFileOrCue() },
                    onLibrary = onOpenLibrary,
                    onRandom = playRandom,
                    onSeek = { vm.seekTo(it) }
                ),
                cover = { coverModifier ->
                    Box(coverModifier.shadow(8.dp, coverShape).clip(coverShape).background(Gray).border(3.dp, Color.White, coverShape)) {
                        CoverArt(active?.track?.coverUri, Modifier.fillMaxSize(), title)
                    }
                },
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else BoxWithConstraints(Modifier.fillMaxSize().then(if (childMode) Modifier.windowInsetsPadding(WindowInsets.displayCutout) else Modifier)) {
            val minContentHeight = if (childMode) maxHeight else 0.dp
            val availableWidth = (maxWidth - 24.dp).coerceAtLeast(0.dp)
            val coverSize = if (childMode) minOf(290.dp, availableWidth * .53f, maxHeight * .29f)
                else minOf(280.dp, availableWidth * .52f, maxHeight * .42f)
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = minContentHeight)
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = if (childMode) 22.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if ((childMode && settings.libraryEnabled) || showDice || sleepSeconds > 0 || dailySeconds != null || showBattery || showWifi) {
                        if (childMode) {
                            if (settings.libraryEnabled || showDice) {
                                FlowRow(Modifier.fillMaxWidth().padding(end = 60.dp).heightIn(min = 48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (settings.libraryEnabled) RoundControl(Icons.Default.LibraryMusic, "Bibliothek", 48.dp, Color.White.copy(alpha = .85f), Navy, onOpenLibrary)
                                    if (showDice) DicePlayerControl(vm, settings.maxAge)
                                }
                            }
                            if (showBattery || showWifi || sleepSeconds > 0 || dailySeconds != null) {
                                FlowRow(Modifier.fillMaxWidth().padding(end = 60.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (showBattery) BatteryStatusBadge(batteryLevel, interactive = true)
                                    if (showWifi) StatusBadge(if (wifiConnected == true) Icons.Default.Wifi else Icons.Default.WifiOff, if (wifiConnected == true) "WLAN verbunden" else "Kein WLAN verbunden", if (wifiConnected == true) Color(0xFF55D993) else Color(0xFFFFAD5A))
                                    if (sleepSeconds > 0) TimerBadge(sleepSeconds.toLong(), Icons.Default.Bedtime, Color(0xFFF1C40F))
                                    dailySeconds?.let { TimerBadge(it, Icons.Default.Timer, Color(0xFF74B9FF)) }
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth().padding(end = 60.dp).heightIn(min = 48.dp)) {
                                if (sleepSeconds > 0) TimerBadge(sleepSeconds.toLong(), Icons.Default.Bedtime, Color(0xFFF1C40F))
                            }
                        }
                    } else if (childMode) Spacer(Modifier.height(52.dp))
                    Text(title, Modifier.fillMaxWidth().background(Color.White.copy(alpha = .8f), RoundedCornerShape(15.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                        color = Navy, fontWeight = FontWeight.ExtraBold, fontSize = if (childMode) 27.sp else 22.sp,
                        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    active?.track?.let { track ->
                        val meta = listOfNotNull(track.genre, track.ageRecommendation?.let { "Ab $it J." }, track.runtimeMinutes?.let { "$it min" }).filter { it.isNotBlank() }.joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, Modifier.background(Color.White.copy(alpha = .8f), CircleShape).padding(horizontal = 9.dp, vertical = 2.dp), color = Navy, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                    Box(Modifier.size(coverSize).shadow(8.dp, coverShape).clip(coverShape).background(Gray).border(3.dp, Color.White, coverShape)) {
                        CoverArt(active?.track?.coverUri, Modifier.fillMaxSize(), title)
                    }
                    notice?.message?.let { message ->
                        Text(message, Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(15.dp)).padding(10.dp),
                            color = Navy, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = 18.sp)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 5.dp), contentAlignment = Alignment.Center) {
                        val playSize = (maxWidth * .29f).coerceIn(60.dp, 100.dp)
                        val sideSize = (maxWidth * .19f).coerceIn(48.dp, 70.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundControl(Icons.Default.Remove, "Leiser", sideSize,
                                if (colorful) Color(0xFFF1C40F) else Gray,
                                Navy) { vm.adjustVolume(-.1f) }
                            RoundControl(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pause" else "Wiedergabe", playSize,
                                if (childMode) Red else Green,
                                Color.White) {
                                if (!playing) notice?.onPlayAttempt(volume)
                                vm.togglePlay()
                            }
                            RoundControl(Icons.Default.Add, "Lauter", sideSize,
                                if (colorful) Red else Gray,
                                Navy) { vm.adjustVolume(.1f) }
                        }
                    }
                    LinearProgressIndicator(progress = { volumeLevel }, modifier = Modifier.fillMaxWidth(.84f).height(16.dp).clip(CircleShape)
                        .semantics { contentDescription = "Lautstärke" }, color = volumeColor, trackColor = Color.White.copy(alpha = .78f))
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                        val size = minOf((maxWidth * .19f).coerceIn(48.dp, 68.dp), (maxWidth - 24.dp).coerceAtLeast(0.dp) / 4)
                        val iconColor = if (colorful) Color.White else Navy
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundControl(Icons.Default.SkipPrevious, "Hörspiel von vorn", size,
                                if (colorful) Color(0xFF1D719F) else Gray, iconColor, vm::restartPlaylist)
                            RoundControl(Icons.Default.FastRewind, "30 Sekunden zurück", size,
                                if (colorful) Color(0xFFB74E3A) else Gray, iconColor, vm::skipBack)
                            RoundControl(Icons.Default.FastForward, "30 Sekunden vor", size,
                                if (colorful) Color(0xFF834BA4) else Gray, iconColor, vm::skipForward)
                            RoundControl(Icons.Default.SkipNext, "Nächstes Kapitel oder nächste Datei", size,
                                if (colorful) Color(0xFF007E83) else Gray, iconColor, vm::nextFileOrCue)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth(.9f).padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .85f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (childMode && duration > 0) "−${formatTime((duration - pos).coerceAtLeast(0L))}" else "${formatTime(pos)} / ${formatTime(duration)}", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Slider(value = pos.coerceIn(0L, duration.coerceAtLeast(0L)).toFloat(), onValueChange = { vm.seekTo(it.toLong()) }, enabled = duration > 0,
                            modifier = Modifier.semantics { contentDescription = "Wiedergabeposition" }, valueRange = 0f..duration.coerceAtLeast(1L).toFloat(), colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue))
                    }
                    if (!childMode) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenLibrary) { Text("Bibliothek") }
                        Button(onClick = { vm.speakTitle(active?.track?.title ?: "KlangKiste") }) { Text("Titel ansagen") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeBackgroundImage(base64: String) {
    val image by produceState(initialValue = null as androidx.compose.ui.graphics.ImageBitmap?, key1 = base64) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = Base64.getDecoder().decode(base64)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val bitmap = image
    if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@Composable
private fun DicePlayerControl(vm: KlangKisteViewModel, maxAge: Int) {
    val tracks by vm.tracks.collectAsState()
    val hasCandidate = remember(tracks, maxAge) { tracks.any { it.isKidsRandomCandidate(maxAge) } }
    RandomStoryButton(enabled = hasCandidate) {
        val currentId = vm.currentTrackId.value
        val allowedAge = vm.settings.value.maxAge
        val candidates = vm.tracks.value.filter { it.isKidsRandomCandidate(allowedAge) }
        val alternatives = candidates.filterNot { it.track.id == currentId }
        alternatives.ifEmpty { candidates }.randomOrNull()?.let(vm::playTrack)
    }
}

@Composable
private fun remainingListeningSeconds(): Long? {
    val context = LocalContext.current
    val rules = remember(context) { context.getSharedPreferences("parental_rules", Context.MODE_PRIVATE) }
    val ledger = remember(context) { DailyListeningLedger(context.getSharedPreferences("parental_listening", Context.MODE_PRIVATE)) }
    val remaining by produceState<Long?>(null, rules, ledger) {
        while (true) {
            val now = ZonedDateTime.now()
            val limit = rules.getInt("limit_${now.dayOfWeek.value}", 0)
            value = if (limit <= 0) null else {
                val left = (limit * 60_000L - ledger.listenedMs(now)).coerceAtLeast(0)
                (left + 999L) / 1000L
            }
            delay(250)
        }
    }
    return remaining
}

@Composable
private fun TimerBadge(seconds: Long, icon: ImageVector, tint: Color) {
    Row(Modifier.background(Navy.copy(alpha = .92f), RoundedCornerShape(18.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(formatTime(seconds * 1000L), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusBadge(icon: ImageVector, description: String, tint: Color) {
    Row(Modifier.background(Navy.copy(alpha = .92f), RoundedCornerShape(18.dp)).padding(8.dp).semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun RoundControl(image: ImageVector, description: String, size: androidx.compose.ui.unit.Dp, background: Color, foreground: Color, onClick: () -> Unit) {
    FilledIconButton(onClick = onClick, modifier = Modifier.size(size).shadow(4.dp, CircleShape), shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = background, contentColor = foreground)) {
        Icon(image, contentDescription = description, modifier = Modifier.size(size * .52f))
    }
}

@Composable
private fun FullBackground(uri: String) {
    val context = LocalContext.current
    val image by produceState(initialValue = null as androidx.compose.ui.graphics.ImageBitmap?, key1 = uri) {
        value = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
    }
    val bitmap = image
    if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Image(painterResource(R.drawable.kids_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

@Composable
private fun produceBatteryLevel(enabled: Boolean): State<Int?> {
    val context = LocalContext.current
    return produceState<Int?>(null, context, enabled) {
        value = null
        if (!enabled) return@produceState

        fun Intent.percent(): Int? = batteryPercent(
            getIntExtra(BatteryManager.EXTRA_LEVEL, -1), getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        )
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) value = intent.percent()
            }
        }
        // ACTION_BATTERY_CHANGED is a protected, sticky system broadcast.
        val current = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        value = current?.percent() ?: context.getSystemService(BatteryManager::class.java)
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
        awaitDispose { context.unregisterReceiver(receiver) }
    }
}

@Composable
private fun produceWifiConnected(enabled: Boolean): State<Boolean?> {
    val context = LocalContext.current
    return produceState(initialValue = null, enabled) {
        if (!enabled) {
            value = null
            return@produceState
        }
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun isConnected(): Boolean {
            val network = manager.activeNetwork
            val capabilities = network?.let { manager.getNetworkCapabilities(it) }
            return capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
                capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }
        value = isConnected()
        while (true) {
            delay(5000)
            value = isConnected()
        }
    }
}

@Composable
fun SleepOverlay(blackout: Boolean, settings: AppSettingsEntity, onExit: () -> Unit) {
    val theme = remember(settings.themeJson) {
        settings.themeJson.takeIf { it.isNotBlank() }?.let { json ->
            runCatching { ThemeCodec.parse(json).getOrNull() }.getOrNull()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (!blackout) {
            val transition = rememberInfiniteTransition(label = "sleep")
            val scale by transition.animateFloat(1f, 1.04f, infiniteRepeatable(tween(3000), RepeatMode.Reverse), label = "pulse")
            val textColor = if (theme?.sleepBackgroundMode == "color") {
                themeColor(ThemeCodec.foregroundFor(theme.sleepBackground))
            } else {
                Color.White
            }
            if (theme != null && theme.sleepBackgroundMode == "color") {
                Box(Modifier.fillMaxSize().background(themeColor(theme.sleepBackground)))
            } else if (theme != null && theme.sleepBackgroundMode == "image") {
                if (theme.sleepBackgroundImageBase64 != null) {
                    ThemeBackgroundImage(theme.sleepBackgroundImageBase64)
                } else {
                    Image(painterResource(R.drawable.background_sleep), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            } else {
                Image(painterResource(R.drawable.background_sleep), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.note_sleeping_small), "Schlafende Note", Modifier.size(150.dp).graphicsLayer(scaleX = scale, scaleY = scale), contentScale = ContentScale.Fit)
                Spacer(Modifier.height(16.dp))
                Text("Schlafenszeit …", color = textColor.copy(alpha = .75f), fontSize = 20.sp)
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
