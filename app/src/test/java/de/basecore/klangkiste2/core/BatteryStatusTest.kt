package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryStatusTest {
    @Test
    fun normalizesValidSystemReports() {
        assertEquals(0 as Int?, batteryPercent(0, 200))
        assertEquals(47 as Int?, batteryPercent(95, 200))
        assertEquals(100 as Int?, batteryPercent(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test
    fun rejectsInvalidSystemReports() {
        assertNull(batteryPercent(-1, 100))
        assertNull(batteryPercent(1, 0))
        assertNull(batteryPercent(101, 100))
    }

    @Test
    fun showsProgressAndOnlyLooksFullAt100Percent() {
        assertEquals(0, batteryFillStep(0))
        assertEquals(2, batteryFillStep(20))
        assertEquals(3, batteryFillStep(47))
        assertEquals(6, batteryFillStep(99))
        assertEquals(7, batteryFillStep(100))
    }
}
