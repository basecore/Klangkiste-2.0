package de.basecore.klangkiste2.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import de.basecore.klangkiste2.KlangKisteViewModel

private enum class ParentPage { ADMIN, SETTINGS, STATS }
internal enum class DisplayMode(val label: String) {
    SYSTEM("Android-Timeout"), PLAYBACK("Bei Wiedergabe"), ALWAYS("Immer an")
}
private val ParentBackground = Color(0xFF2D3436)
private val ParentGreen = Color(0xFF2ECC71)
private val ParentBlue = Color(0xFF74B9FF)
private val ParentColors = darkColorScheme(primary = ParentBlue, onPrimary = ParentBackground,
    background = ParentBackground, onBackground = Color.White, surface = ParentBackground,
    onSurface = Color.White, surfaceVariant = Color(0xFF42494C), onSurfaceVariant = Color(0xFFDFE6E9))

@Composable
fun KlangKisteApp(viewModel: KlangKisteViewModel, onPinApp: () -> Unit) {
    val context = LocalContext.current
    val access = remember(context) { ParentAccess(context.applicationContext) }
    val tracks by viewModel.tracks.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val modelChild by viewModel.isChildMode.collectAsState()
    val child = modelChild || access.childLocked
    val childLibrary by viewModel.childLibraryOpen.collectAsState()
    val playing by viewModel.isPlaying.collectAsState()
    val sleep by viewModel.sleeping.collectAsState()
    val blackout by viewModel.blackout.collectAsState()
    val faceDown by viewModel.faceDown.collectAsState()
    val message by viewModel.message.collectAsState()
    val errorReport by viewModel.errorReport.collectAsState()
    val pendingCrash by viewModel.pendingCrashReport.collectAsState()
    val currentId by viewModel.currentTrackId.collectAsState()
    val active = tracks.firstOrNull { it.track.id == currentId }
    val snack = remember { SnackbarHostState() }
    var pageName by rememberSaveable { mutableStateOf(ParentPage.ADMIN.name) }
    var playlistsOpen by rememberSaveable { mutableStateOf(false) }
    var showHint by rememberSaveable { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    val page = ParentPage.entries.firstOrNull { it.name == pageName } ?: ParentPage.ADMIN
    val immersive = child || sleep
    val prefs = remember(context) { context.getSharedPreferences("display_settings", Context.MODE_PRIVATE) }
    var storedMode by remember(prefs) {
        mutableStateOf(DisplayMode.entries.firstOrNull { it.name == prefs.getString("mode", null) })
    }
    val mode = storedMode ?: if (settings.keepScreenOn) DisplayMode.PLAYBACK else DisplayMode.SYSTEM
    val window = context.findActivity()?.window
    val keepAwake = mode == DisplayMode.ALWAYS || (mode == DisplayMode.PLAYBACK && child && playing)

    fun dismissHint() {
        if (showHint) access.markHintSeen()
        showHint = false
    }
    fun openParent() {
        if (!access.leaveChild()) {
            viewModel.showMessage("Der Elternzugang konnte nicht gespeichert werden.")
            return
        }
        showPin = false
        pageName = ParentPage.ADMIN.name
        if (viewModel.sleeping.value) viewModel.dismissSleepView() else viewModel.setChildMode(false)
        if (viewModel.errorReport.value != null || viewModel.pendingCrashReport.value != null) {
            viewModel.openErrorReport()
        }
    }
    val requestParent by rememberUpdatedState<() -> Unit>({
        dismissHint()
        if (access.enabled) showPin = true else openParent()
    })

    LaunchedEffect(modelChild, access.childLocked) {
        if (modelChild) access.enterChild()
        else if (access.childLocked) viewModel.setChildMode(true)
    }
    DisposableEffect(window, keepAwake) {
        if (keepAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(message) {
        if (message.isNotBlank()) { snack.showSnackbar(message); viewModel.clearMessage() }
    }
    LaunchedEffect(window, immersive) {
        val activeWindow = window ?: return@LaunchedEffect
        val controller = WindowInsetsControllerCompat(activeWindow, activeWindow.decorView)
        WindowCompat.setDecorFitsSystemWindows(activeWindow, !immersive)
        if (immersive) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else controller.show(WindowInsetsCompat.Type.systemBars())
    }
    BackHandler(enabled = immersive || page != ParentPage.ADMIN) {
        if (!immersive) pageName = ParentPage.ADMIN.name
    }
    Box(Modifier.fillMaxSize().background(ParentBackground)) {
        when {
            sleep -> SleepOverlay(blackout, settings) { requestParent() }
            child && childLibrary -> LibraryScreen(viewModel, tracks, settings, true) { viewModel.openChildLibrary(false) }
            child -> PlayerScreen(viewModel, active, settings, true) { viewModel.openChildLibrary(true) }
            else -> MaterialTheme(colorScheme = ParentColors) {
                Scaffold(containerColor = ParentBackground, snackbarHost = { SnackbarHost(snack) }) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        if (page == ParentPage.ADMIN) {
                            Button(onClick = {
                                if (access.enterChild()) {
                                    showHint = !access.hintSeen
                                    viewModel.setChildMode(true)
                                } else viewModel.showMessage("Der Kindermodus konnte nicht gespeichert werden.")
                            }, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp).heightIn(min = 56.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ParentGreen, contentColor = ParentBackground)) {
                                Text("Zum Kindermodus", fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                                TextButton(onClick = { pageName = ParentPage.SETTINGS.name }) { Text("Einstellungen") }
                                TextButton(onClick = { pageName = ParentPage.STATS.name }) { Text("Statistik") }
                                TextButton(onClick = { viewModel.openErrorReport() }) { Text("Fehler melden") }
                            }
                        } else TextButton(onClick = { pageName = ParentPage.ADMIN.name }, modifier = Modifier.padding(start = 8.dp)) {
                            Text("Zurück zum Elternbereich")
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when (page) {
                                ParentPage.ADMIN -> Column(Modifier.fillMaxSize()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF42494C), contentColor = Color.White)
                                    ) {
                                        TextButton(onClick = { playlistsOpen = !playlistsOpen }, modifier = Modifier.fillMaxWidth()) {
                                            Text((if (playlistsOpen) "▾  " else "▸  ") + "Playlists")
                                        }
                                    }
                                    if (playlistsOpen) {
                                        Box(Modifier.weight(1f).fillMaxWidth()) { NfcPlaylistsScreen(viewModel, tracks) }
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth()) { AdminScreen(viewModel, tracks, onPinApp) }
                                }
                                ParentPage.SETTINGS -> SettingsScreen(viewModel, settings, onPinApp, mode, access) {
                                    storedMode = it
                                    prefs.edit().putString("mode", it.name).apply()
                                }
                                ParentPage.STATS -> StatsScreen(viewModel, tracks)
                            }
                        }
                    }
                }
            }
        }
        if (child && faceDown) Box(Modifier.fillMaxSize().background(Color.Black))
        if (immersive) {
            Box(Modifier.align(Alignment.TopEnd).size(64.dp).pointerInput(child, sleep) {
                var taps = 0
                var lastTap = 0L
                detectTapGestures {
                    val now = SystemClock.elapsedRealtime()
                    taps = if (now - lastTap <= 2000L) taps + 1 else 1
                    lastTap = now
                    if (taps >= 5) {
                        taps = 0
                        requestParent()
                    }
                }
            })
        }
        if (showHint && child && !sleep && !faceDown) MaterialTheme(colorScheme = ParentColors) {
            ParentExitHint(access.enabled, ::dismissHint)
        }
        if (showPin && immersive) MaterialTheme(colorScheme = ParentColors) {
            ParentPinDialog(access, onDismiss = { showPin = false }) { pin ->
                val error = access.verify(pin)
                if (error == null) {
                    openParent()
                    if (showPin) "Der Elternzugang konnte nicht gespeichert werden." else null
                } else error
            }
        }
        val activeNotice = pendingCrash ?: errorReport
        if (child) {
            activeNotice?.let { notice ->
                ChildErrorNotice(notice)
            }
        } else {
            pendingCrash?.let { crash ->
                ErrorReportDialog(crash, appVersion = "2.0.0", onDismiss = { viewModel.clearPendingCrashReport() })
            }
            errorReport?.let { report ->
                ErrorReportDialog(report, appVersion = "2.0.0", onDismiss = { viewModel.clearErrorReport() })
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.findActivity()
    else -> null
}
