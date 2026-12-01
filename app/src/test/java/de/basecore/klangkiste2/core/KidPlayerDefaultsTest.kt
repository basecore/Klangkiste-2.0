package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidPlayerDefaultsTest {
    @Test
    fun everyPlayerItemHasADefaultPosition() {
        assertEquals(KidPlayerItem.entries.toSet(), DefaultKidPositions.keys)
    }

    @Test
    fun defaultsStayInsideTheAreaAndLeaveTheParentCornerFree() {
        DefaultKidPositions.values.forEach { assertTrue(it.x in 0..1000 && it.y in 0..1000) }
        assertTrue(DefaultKidPositions.getValue(KidPlayerItem.NAVIGATION).x <= 800)
        assertTrue(DefaultKidPositions.getValue(KidPlayerItem.STATUS).x <= 800)
    }
}
