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
    fun batteryAndWifiStartTheDefaultStatusRow() {
        val battery = DefaultKidPositions.getValue(KidPlayerItem.BATTERY)
        val wifi = DefaultKidPositions.getValue(KidPlayerItem.WIFI)
        val sleep = DefaultKidPositions.getValue(KidPlayerItem.SLEEP_TIMER)
        assertEquals(0, battery.x)
        assertEquals(battery.y, wifi.y)
        assertTrue(wifi.x in 1 until sleep.x)
    }

    @Test
    fun defaultsStayInsideTheAreaAndLeaveTheParentCornerFree() {
        DefaultKidPositions.values.forEach { assertTrue(it.x in 0..1000 && it.y in 0..1000) }
        assertTrue(DefaultKidPositions.getValue(KidPlayerItem.WIFI).x <= 800)
        assertTrue(DefaultKidPositions.getValue(KidPlayerItem.BATTERY).x <= 800)
    }
}
