package de.basecore.klangkiste2

import android.content.ComponentName
import android.content.Context
import android.media.MediaPlayer
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import de.basecore.klangkiste2.core.*
import de.basecore.klangkiste2.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.max

/**
 * Setzt erkannte Bewegungen um. Im Testmodus wird nur die passende Ansage (MP3) abgespielt;
 * die Wiedergabe des Hörbuchs bleibt unverändert.
 */
class MotionRunner(
    private val context: Context,
    private val scope: CoroutineScope,
    private val vm: KlangKisteViewModel
) {
    private val detector = MotionGestureDetector()
    private var controller: MediaController? = null
    private var connecting = false
    private var closed = false
    private var holdJob: Job? = null
    private var prompt: MediaPlayer? = null
    private var peakRoll = 0f
    private var peakRollAt = 0L
    private var peakPitch = 0f
    private var peakPitchAt = 0L
    private var peakKnock = 0f
    private var peakKnockAt = 0L
    private var lastPublishNs = 0L
    private val trace = ArrayDeque<MotionTracePoint>()

    fun start() {
        closed = false
        ensureController()
    }

    fun onSample(x: Float, y: Float, z: Float, timeNs: Long) {
        if (closed) return
        val config = MotionControls.config.value
        detector.sensitivity = config.sensitivity
        detector.faceDownMode = config.faceDownMode
        val signals = detector.onSample(x, y, z, timeNs)
        if (MotionControls.testActive.value) updateDebug(timeNs)
        signals.forEach(::handle)
    }

    fun stopAll() {
        holdJob?.cancel()
        holdJob = null
        releasePrompt()
        detector.reset()
        peakRoll = 0f
        peakPitch = 0f
        peakKnock = 0f
        trace.clear()
        lastPublishNs = 0L
    }

    fun close() {
        closed = true
        stopAll()
        controller?.release()
        controller = null
    }

    private fun updateDebug(timeNs: Long) {
        val d = detector.lastDebug
        trace.addLast(MotionTracePoint(timeNs, d.roll, d.pitch, d.knockX, -d.knockY))
        while (trace.firstOrNull()?.let { timeNs - it.timeNs > MOTION_TRACE_NS } == true) {
            trace.removeFirst()
        }
        val roll = abs(d.roll)
        val pitch = abs(d.pitch)
        val knock = max(abs(d.knockX), abs(d.knockY))
        if (roll >= peakRoll || timeNs - peakRollAt > HOLD_NS) { peakRoll = roll; peakRollAt = timeNs }
        if (pitch >= peakPitch || timeNs - peakPitchAt > HOLD_NS) { peakPitch = pitch; peakPitchAt = timeNs }
        if (knock >= peakKnock || timeNs - peakKnockAt > HOLD_NS) { peakKnock = knock; peakKnockAt = timeNs }
        if (timeNs - lastPublishNs >= PUBLISH_NS) {
            lastPublishNs = timeNs
            MotionControls.publishDebug(
                MotionDebugView(d, peakRoll, peakPitch, knock, peakKnock, trace.toList())
            )
        }
    }

    private fun ensureController() {
        if (controller != null || connecting) return
        connecting = true
        val future = MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, PlaybackService::class.java))
        ).buildAsync()
        future.addListener(Runnable {
            connecting = false
            controller = runCatching { future.get() }.getOrNull()
            if (closed) {
                controller?.release()
                controller = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun handle(signal: MotionSignal) {
        val testing = MotionControls.testActive.value
        if (vm.sleeping.value && !testing) return
        val action = MotionControls.config.value.actions[signal.gesture] ?: MotionAction.NONE
        when (signal) {
            is MotionSignal.TiltEnd -> stopHold()
            is MotionSignal.TiltStart -> {
                if (testing) announce(signal.gesture, action)
                else startHold(action)
            }
            is MotionSignal.Knock -> {
                if (testing) announce(signal.gesture, action)
                else runOnce(action)
            }
        }
    }

    private fun announce(gesture: MotionGesture, action: MotionAction) {
        val time = LocalTime.now().withNano(0)
        MotionControls.report("$time  ${gesture.label} → ${action.label}")
        spokenRes(action)?.let(::playPrompt)
    }

    private fun spokenRes(action: MotionAction): Int? = when (action) {
        MotionAction.SEEK_FORWARD -> R.raw.vorwaerts_spulen
        MotionAction.SEEK_BACK -> R.raw.rueckwaerts_spulen
        MotionAction.NEXT_TRACK -> R.raw.vorwaerts_springen
        MotionAction.PREVIOUS_TRACK -> R.raw.rueckwaerts_springen
        MotionAction.VOLUME_UP -> R.raw.lauter_stellen
        MotionAction.VOLUME_DOWN -> R.raw.leiser_stellen
        MotionAction.NONE -> null
    }

    private fun beep(action: MotionAction) {
        if (!MotionControls.config.value.confirmBeep || vm.settings.value.maxVolume <= 0f) return
        val resource = when (action) {
            MotionAction.SEEK_FORWARD -> R.raw.motion_seek_forward
            MotionAction.SEEK_BACK -> R.raw.motion_seek_back
            MotionAction.VOLUME_UP -> R.raw.motion_volume_up
            MotionAction.VOLUME_DOWN -> R.raw.motion_volume_down
            MotionAction.NEXT_TRACK -> R.raw.motion_next_track
            MotionAction.PREVIOUS_TRACK -> R.raw.motion_previous_track
            MotionAction.NONE -> return
        }
        playPrompt(resource)
    }

    private fun startHold(action: MotionAction) {
        stopHold()
        when (action) {
            MotionAction.SEEK_FORWARD, MotionAction.SEEK_BACK -> {
                val sign = if (action == MotionAction.SEEK_FORWARD) 1L else -1L
                holdJob = scope.launch {
                    while (isActive) {
                        val config = MotionControls.config.value
                        seekStep(sign * config.seekStepSeconds * 1000L, action)
                        delay(config.listenMs.toLong())
                    }
                }
            }
            MotionAction.VOLUME_UP, MotionAction.VOLUME_DOWN -> {
                val sign = if (action == MotionAction.VOLUME_UP) 1f else -1f
                holdJob = scope.launch {
                    while (isActive) {
                        volumeStep(sign * 0.05f, action)
                        delay(350L)
                    }
                }
            }
            MotionAction.NEXT_TRACK, MotionAction.PREVIOUS_TRACK -> trackStep(action)
            MotionAction.NONE -> Unit
        }
    }

    private fun runOnce(action: MotionAction) {
        val step = MotionControls.config.value.seekStepSeconds * 1000L
        when (action) {
            MotionAction.SEEK_FORWARD -> seekStep(step, action)
            MotionAction.SEEK_BACK -> seekStep(-step, action)
            MotionAction.VOLUME_UP -> volumeStep(0.1f, action)
            MotionAction.VOLUME_DOWN -> volumeStep(-0.1f, action)
            MotionAction.NEXT_TRACK, MotionAction.PREVIOUS_TRACK -> trackStep(action)
            MotionAction.NONE -> Unit
        }
    }

    private fun seekStep(deltaMs: Long, action: MotionAction) {
        if (seekBy(deltaMs)) beep(action)
    }

    private fun volumeStep(delta: Float, action: MotionAction) {
        val before = vm.volume.value
        vm.adjustVolume(delta)
        if (vm.volume.value != before) beep(action)
    }

    private fun trackStep(action: MotionAction) {
        beep(action)
        if (action == MotionAction.NEXT_TRACK) vm.nextFileOrCue() else previousTrack()
    }

    private fun stopHold() {
        holdJob?.cancel()
        holdJob = null
    }

    private fun seekBy(deltaMs: Long): Boolean {
        val c = controller ?: run { ensureController(); return false }
        if (c.mediaItemCount == 0 || !c.playWhenReady) return false
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 }
        val target = c.currentPosition + deltaMs
        when {
            target < 0L -> c.seekTo(0L)
            duration != null && target >= duration ->
                if (c.hasNextMediaItem()) c.seekToNextMediaItem() else c.seekTo((duration - 1000L).coerceAtLeast(0L))
            else -> c.seekTo(target)
        }
        return true
    }

    private fun previousTrack() {
        val c = controller ?: run { ensureController(); return }
        if (c.mediaItemCount == 0) return
        val id = c.currentMediaItem?.mediaId
        val cues = vm.tracks.value.firstOrNull { it.track.id == id }?.track?.cueJson
            ?.let { CueParserJson.parse(it) }.orEmpty()
        val position = c.currentPosition
        val chapter = cues.lastOrNull { it.timeSeconds * 1000 < position - 3000 }
        when {
            chapter != null -> c.seekTo(c.currentMediaItemIndex, (chapter.timeSeconds * 1000).toLong())
            c.currentMediaItemIndex > 0 -> c.seekToPreviousMediaItem()
            else -> c.seekTo(0L)
        }
    }

    private fun playPrompt(resourceId: Int) {
        releasePrompt()
        val level = vm.settings.value.maxVolume.coerceIn(0f, 1f)
        val gain = level * level
        runCatching {
            MediaPlayer.create(context, resourceId)?.also { player ->
                prompt = player
                player.setVolume(gain, gain)
                player.setOnCompletionListener { if (prompt === it) releasePrompt() }
                player.setOnErrorListener { p, _, _ -> if (prompt === p) releasePrompt(); true }
                player.start()
            }
        }.onFailure { releasePrompt() }
    }

    private fun releasePrompt() {
        val current = prompt
        prompt = null
        current?.release()
    }

    private companion object {
        const val HOLD_NS = 2_000_000_000L
        const val PUBLISH_NS = 100_000_000L
    }
}
