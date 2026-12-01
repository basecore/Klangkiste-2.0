package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidPlayerStyleTest {

    @Test
    fun `default positions include groups`() {
        val style = KidPlayerStyle()
        assertEquals(KidPlayerPosition(50, 5), style.positions.getValue(KidPlayerItem.NAVIGATION))
        assertEquals(KidPlayerPosition(50, 15), style.positions.getValue(KidPlayerItem.STATUS))
    }

    @Test
    fun `position offset is clamped`() {
        val position = KidPlayerPosition(200, 200)
        val offset = position.offsetPx(100, 100, snap = true)
        assertEquals(100, offset.first)
        assertEquals(100, offset.second)
    }

    @Test
    fun `position from offset snaps to grid`() {
        val position = KidPlayerPosition.fromOffsetPx(53f, 47f, 100, 100, snap = true)
        assertEquals(55, position.x)
        assertEquals(45, position.y)
    }

    @Test
    fun `button shape can be overridden`() {
        val style = KidPlayerStyle()
        assertEquals(KidButtonShape.CIRCLE, style.shapeFor(KidPlayerItem.PLAYBACK))
        val overridden = style.copy(buttonShapes = mapOf(KidPlayerItem.PLAYBACK to KidButtonShape.SQUARE))
        assertEquals(KidButtonShape.SQUARE, overridden.shapeFor(KidPlayerItem.PLAYBACK))
    }
}
