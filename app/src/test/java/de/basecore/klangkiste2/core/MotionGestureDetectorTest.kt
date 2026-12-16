package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class MotionGestureDetectorTest {
    private val g = 9.81f
    private val s30 = (g * sin(Math.toRadians(30.0))).toFloat()
    private val c30 = (g * cos(Math.toRadians(30.0))).toFloat()
    private var t = 0L

    private fun feed(d: MotionGestureDetector, x: Float, y: Float, z: Float, n: Int): List<MotionSignal> {
        val out = mutableListOf<MotionSignal>()
        repeat(n) {
            out += d.onSample(x, y, z, t)
            t += 20_000_000L
        }
        return out
    }

    @Test fun tiltRightStartsAndEndsFaceUp() {
        val d = MotionGestureDetector()
        feed(d, 0f, 0f, g, 25)
        assertTrue(feed(d, -s30, 0f, c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_RIGHT)))
        assertTrue(feed(d, 0f, 0f, g, 60).contains(MotionSignal.TiltEnd(MotionGesture.TILT_RIGHT)))
    }

    @Test fun tiltLeftForwardBackFaceUp() {
        val d = MotionGestureDetector()
        feed(d, 0f, 0f, g, 25)
        assertTrue(feed(d, s30, 0f, c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_LEFT)))
        feed(d, 0f, 0f, g, 60)
        assertTrue(feed(d, 0f, -s30, c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_FORWARD)))
        feed(d, 0f, 0f, g, 60)
        assertTrue(feed(d, 0f, s30, c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_BACK)))
    }

    @Test fun tiltWorksFaceDownWithSideMirroring() {
        val d = MotionGestureDetector(faceDownMode = FaceDownMode.SIDES)
        feed(d, 0f, 0f, -g, 25)
        assertTrue(feed(d, s30, 0f, -c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_RIGHT)))
    }

    @Test fun faceDownWithoutMirroringKeepsDeviceAxes() {
        val d = MotionGestureDetector(faceDownMode = FaceDownMode.NONE)
        feed(d, 0f, 0f, -g, 25)
        assertTrue(feed(d, s30, 0f, -c30, 100).contains(MotionSignal.TiltStart(MotionGesture.TILT_LEFT)))
    }

    @Test fun smallTiltAndUprightProduceNothing() {
        val d = MotionGestureDetector()
        feed(d, 0f, 0f, g, 25)
        val small = (g * sin(Math.toRadians(10.0))).toFloat()
        assertTrue(feed(d, -small, 0f, g, 100).isEmpty())
        val upright = MotionGestureDetector()
        assertTrue(feed(upright, 0f, g, 0f, 100).isEmpty())
    }

    @Test fun knockFromLeftAndRightWithCooldown() {
        val d = MotionGestureDetector()
        feed(d, 0f, 0f, g, 50)
        assertTrue(d.onSample(8f, 0f, g, t).contains(MotionSignal.Knock(MotionGesture.KNOCK_LEFT)))
        t += 20_000_000L
        assertFalse(d.onSample(8f, 0f, g, t).any { it is MotionSignal.Knock })
        t += 20_000_000L
        feed(d, 0f, 0f, g, 50)
        assertTrue(d.onSample(-8f, 0f, g, t).contains(MotionSignal.Knock(MotionGesture.KNOCK_RIGHT)))
    }

    @Test fun knockFromTopAndBottom() {
        val d = MotionGestureDetector()
        feed(d, 0f, 0f, g, 50)
        assertTrue(d.onSample(0f, -8f, g, t).contains(MotionSignal.Knock(MotionGesture.KNOCK_TOP)))
        t += 20_000_000L
        feed(d, 0f, 0f, g, 50)
        assertTrue(d.onSample(0f, 8f, g, t).contains(MotionSignal.Knock(MotionGesture.KNOCK_BOTTOM)))
    }

    @Test fun knockWorksFaceDown() {
        val d = MotionGestureDetector(faceDownMode = FaceDownMode.SIDES)
        feed(d, 0f, 0f, -g, 50)
        assertTrue(d.onSample(8f, 0f, -g, t).contains(MotionSignal.Knock(MotionGesture.KNOCK_RIGHT)))
    }

    @Test fun debugExposesAnglesAndThresholds() {
        val d = MotionGestureDetector(sensitivity = 1)
        feed(d, 0f, 0f, g, 25)
        feed(d, -s30, 0f, c30, 100)
        val debug = d.lastDebug
        assertTrue(debug.roll > 25f)
        assertEquals(25f, debug.enterDeg, 0.001f)
        assertEquals(6f, debug.knockThreshold, 0.001f)
        assertTrue(debug.flat)
    }

    @Test fun layoutPresetsMapKnocksToTrackChanges() {
        assertEquals(MotionAction.NEXT_TRACK, MotionLayout.PORTRAIT.actions[MotionGesture.KNOCK_RIGHT])
        assertEquals(MotionAction.NEXT_TRACK, MotionLayout.LANDSCAPE_TOP_RIGHT.actions[MotionGesture.KNOCK_TOP])
        assertEquals(MotionAction.NEXT_TRACK, MotionLayout.LANDSCAPE_TOP_LEFT.actions[MotionGesture.KNOCK_BOTTOM])
        MotionLayout.entries.forEach { layout ->
            assertEquals(MotionGesture.entries.size, layout.actions.size)
        }
    }
}
