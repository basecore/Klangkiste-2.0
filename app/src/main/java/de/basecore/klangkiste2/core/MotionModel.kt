package de.basecore.klangkiste2.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max

enum class MotionGesture(val id: String, val label: String) {
    TILT_LEFT("tilt_left", "Nach links kippen"),
    TILT_RIGHT("tilt_right", "Nach rechts kippen"),
    TILT_FORWARD("tilt_forward", "Nach vorn kippen"),
    TILT_BACK("tilt_back", "Nach hinten kippen"),
    KNOCK_LEFT("knock_left", "Von links anklopfen"),
    KNOCK_RIGHT("knock_right", "Von rechts anklopfen");

    val isTilt: Boolean
        get() = this == TILT_LEFT || this == TILT_RIGHT || this == TILT_FORWARD || this == TILT_BACK
}

enum class MotionAction(val id: String, val label: String) {
    NONE("none", "Keine Aktion"),
    SEEK_FORWARD("seek_forward", "Vorwärts spulen"),
    SEEK_BACK("seek_back", "Rückwärts spulen"),
    NEXT_TRACK("next_track", "Nächster Titel"),
    PREVIOUS_TRACK("previous_track", "Vorheriger Titel"),
    VOLUME_UP("volume_up", "Lauter"),
    VOLUME_DOWN("volume_down", "Leiser");

    companion object {
        fun byId(value: String?): MotionAction? = entries.firstOrNull { it.id == value }
    }
}

enum class FaceDownMode(val id: String, val label: String) {
    SIDES("sides", "Links/rechts tauschen"),
    FRONT_BACK("front_back", "Vorn/hinten tauschen"),
    NONE("none", "Nicht tauschen");

    companion object {
        fun byId(value: String?): FaceDownMode? = entries.firstOrNull { it.id == value }
    }
}

data class MotionConfig(
    val enabled: Boolean = false,
    val seekStepSeconds: Int = 30,
    val listenMs: Int = 2000,
    val sensitivity: Int = 1,
    val faceDownMode: FaceDownMode = FaceDownMode.SIDES,
    val actions: Map<MotionGesture, MotionAction> = DEFAULT_ACTIONS
) {
    companion object {
        val DEFAULT_ACTIONS: Map<MotionGesture, MotionAction> = mapOf(
            MotionGesture.TILT_RIGHT to MotionAction.SEEK_FORWARD,
            MotionGesture.TILT_LEFT to MotionAction.SEEK_BACK,
            MotionGesture.TILT_FORWARD to MotionAction.VOLUME_DOWN,
            MotionGesture.TILT_BACK to MotionAction.VOLUME_UP,
            MotionGesture.KNOCK_RIGHT to MotionAction.NEXT_TRACK,
            MotionGesture.KNOCK_LEFT to MotionAction.PREVIOUS_TRACK
        )
    }
}

sealed interface MotionSignal {
    val gesture: MotionGesture
    data class TiltStart(override val gesture: MotionGesture) : MotionSignal
    data class TiltEnd(override val gesture: MotionGesture) : MotionSignal
    data class Knock(override val gesture: MotionGesture) : MotionSignal
}

/**
 * Erkennt Kippen und Anklopfen aus Beschleunigungswerten (m/s², Geräteachsen).
 * Funktioniert bei Display oben und unten. Das Gerät sollte ungefähr flach liegen.
 * Kippen: rechte Kante nach unten = rechts, obere Kante nach unten = vorn.
 * Anklopfen: Schlag gegen die linke Seite = links, gegen die rechte Seite = rechts.
 */
class MotionGestureDetector(
    var sensitivity: Int = 1,
    var faceDownMode: FaceDownMode = FaceDownMode.SIDES
) {
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var ready = false
    private var activeTilt: MotionGesture? = null
    private var candidate: MotionGesture? = null
    private var candidateSinceNs = 0L
    private var lastKnockNs: Long? = null

    fun reset() {
        ready = false
        activeTilt = null
        candidate = null
        lastKnockNs = null
    }

    fun onSample(x: Float, y: Float, z: Float, timeNs: Long): List<MotionSignal> {
        if (!ready) {
            gx = x; gy = y; gz = z
            ready = true
            return emptyList()
        }
        val hx = x - gx
        val hy = y - gy
        val hz = z - gz
        gx += (1f - ALPHA) * (x - gx)
        gy += (1f - ALPHA) * (y - gy)
        gz += (1f - ALPHA) * (z - gz)

        val faceDown = gz < 0f
        val sideSign = if (faceDown && faceDownMode == FaceDownMode.SIDES) -1f else 1f
        val frontSign = if (faceDown && faceDownMode == FaceDownMode.FRONT_BACK) -1f else 1f
        val flat = abs(gz) >= MIN_FLAT_Z
        val zRef = max(abs(gz), 0.1f).toDouble()
        val roll = Math.toDegrees(atan2((-gx * sideSign).toDouble(), zRef)).toFloat()
        val pitch = Math.toDegrees(atan2((-gy * frontSign).toDouble(), zRef)).toFloat()

        val level = sensitivity.coerceIn(0, 2)
        val enter = ENTER_DEG[level]
        val exit = enter - 8f
        val dominant: MotionGesture
        val magnitude: Float
        if (abs(roll) >= abs(pitch)) {
            dominant = if (roll >= 0f) MotionGesture.TILT_RIGHT else MotionGesture.TILT_LEFT
            magnitude = abs(roll)
        } else {
            dominant = if (pitch >= 0f) MotionGesture.TILT_FORWARD else MotionGesture.TILT_BACK
            magnitude = abs(pitch)
        }

        val out = ArrayList<MotionSignal>(2)
        val current = activeTilt
        if (current != null) {
            if (!flat || angleOf(current, roll, pitch) < exit || (dominant != current && magnitude >= enter)) {
                out += MotionSignal.TiltEnd(current)
                activeTilt = null
                candidate = null
            }
        }
        if (activeTilt == null) {
            if (flat && magnitude >= enter) {
                if (candidate == dominant) {
                    if (timeNs - candidateSinceNs >= DWELL_NS) {
                        activeTilt = dominant
                        candidate = null
                        out += MotionSignal.TiltStart(dominant)
                    }
                } else {
                    candidate = dominant
                    candidateSinceNs = timeNs
                }
            } else {
                candidate = null
            }
        }

        val calm = activeTilt == null && candidate == null && flat && abs(roll) < 10f && abs(pitch) < 10f
        val kx = hx * sideSign
        val others = max(abs(hy), abs(hz))
        val last = lastKnockNs
        val cooledDown = last == null || timeNs - last >= KNOCK_COOLDOWN_NS
        if (calm && cooledDown && abs(kx) >= KNOCK_MS2[level] && abs(kx) >= 1.3f * others) {
            lastKnockNs = timeNs
            out += MotionSignal.Knock(if (kx > 0f) MotionGesture.KNOCK_LEFT else MotionGesture.KNOCK_RIGHT)
        }
        return out
    }

    private fun angleOf(gesture: MotionGesture, roll: Float, pitch: Float): Float = when (gesture) {
        MotionGesture.TILT_RIGHT -> roll
        MotionGesture.TILT_LEFT -> -roll
        MotionGesture.TILT_FORWARD -> pitch
        MotionGesture.TILT_BACK -> -pitch
        else -> 0f
    }

    private companion object {
        const val ALPHA = 0.9f
        const val MIN_FLAT_Z = 4.9f
        const val DWELL_NS = 300_000_000L
        const val KNOCK_COOLDOWN_NS = 700_000_000L
        val ENTER_DEG = floatArrayOf(18f, 25f, 33f)
        val KNOCK_MS2 = floatArrayOf(4f, 6f, 9f)
    }
}
