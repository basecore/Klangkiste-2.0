package de.basecore.klangkiste2.ui

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaPlayer
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import de.basecore.klangkiste2.core.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

internal fun ListeningBlock.noticeText() = when (this) {
    ListeningBlock.QUIET_HOURS -> "Jetzt ist Ruhezeit."
    ListeningBlock.DAILY_LIMIT -> "Deine Hörzeit für heute ist aufgebraucht."
    ListeningBlock.OUTSIDE_WINDOW -> "Jetzt ist keine Hörzeit."
}

private fun SharedPreferences.noticeSchedule(): ParentalSchedule {
    fun window(value: String): ListeningWindow? = runCatching {
        val parts = value.split('-')
        ListeningWindow(LocalTime.parse(parts[0]), LocalTime.parse(parts[1]))
    }.getOrNull()
    return ParentalSchedule(
        allowedWindow = getString("allowed", null)?.let(::window),
        quietHours = getString("quiet", "").orEmpty().lineSequence().mapNotNull { line ->
            val parts = line.split('@')
            val span = window(parts[0]) ?: return@mapNotNull null
            val days = parts.getOrNull(1).orEmpty().split(',').mapNotNull {
                it.toIntOrNull()?.takeIf { day -> day in 1..7 }?.let(DayOfWeek::of)
            }.toSet()
            QuietHours(span, days)
        }.toList(),
        limitsMinutes = DayOfWeek.values().associateWith { getInt("limit_${it.value}", 0).coerceAtLeast(0) }
    )
}

internal class ChildListeningNotice(private val context: Context) {
    private val rules = context.getSharedPreferences("parental_rules", Context.MODE_PRIVATE)
    private val ledger = DailyListeningLedger(context.getSharedPreferences("parental_listening", Context.MODE_PRIVATE))
    private var schedule = rules.noticeSchedule()
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> schedule = rules.noticeSchedule() }
    private var block by mutableStateOf<ListeningBlock?>(null)
    private var announced = false
    private var audio: MediaPlayer? = null
    val message get() = block?.noticeText()

    fun attach() {
        rules.registerOnSharedPreferenceChangeListener(listener)
        schedule = rules.noticeSchedule()
        refresh()
    }

    fun refresh() {
        val now = ZonedDateTime.now()
        val next = schedule.blockedAt(now, ledger.listenedMs(now))
        if (block != next) {
            block = next
            announced = false
            releaseAudio()
        }
    }

    fun onPlayAttempt(volume: Float) {
        refresh()
        if (announced || volume <= 0f) return
        val file = when (block) {
            ListeningBlock.QUIET_HOURS -> "ruhezeit.mp3"
            ListeningBlock.DAILY_LIMIT -> "hoerzeit_aufgebraucht.mp3"
            else -> return
        }
        announced = true
        runCatching {
            context.assets.openFd("listening-notices/$file").use { asset ->
                val player = MediaPlayer()
                audio = player
                player.setDataSource(asset.fileDescriptor, asset.startOffset, asset.length)
                val level = volume.coerceAtMost(.35f)
                player.setVolume(level, level)
                player.setOnPreparedListener { if (audio === it) it.start() }
                player.setOnCompletionListener { if (audio === it) releaseAudio() }
                player.setOnErrorListener { failed, _, _ -> if (audio === failed) releaseAudio(); true }
                player.prepareAsync()
            }
        }.onFailure { releaseAudio() }
    }

    private fun releaseAudio() {
        val current = audio
        audio = null
        current?.release()
    }

    fun dispose() {
        rules.unregisterOnSharedPreferenceChangeListener(listener)
        releaseAudio()
    }
}

@Composable
internal fun rememberChildListeningNotice(playing: Boolean, volume: Float): ChildListeningNotice {
    val context = LocalContext.current.applicationContext
    val notice = remember(context) { ChildListeningNotice(context) }
    val latestVolume by rememberUpdatedState(volume)
    val latestPlaying by rememberUpdatedState(playing)
    DisposableEffect(notice) {
        notice.attach()
        onDispose { notice.dispose() }
    }
    LaunchedEffect(notice) {
        var wasPlaying = latestPlaying
        while (true) {
            val isPlaying = latestPlaying
            if (wasPlaying && !isPlaying) notice.onPlayAttempt(latestVolume) else notice.refresh()
            wasPlaying = isPlaying
            delay(250)
        }
    }
    return notice
}
