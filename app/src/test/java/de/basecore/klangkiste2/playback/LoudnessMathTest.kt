package de.basecore.klangkiste2.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin

class LoudnessMathTest {
    @Test fun quietBookIsBoosted() = assertEquals(6f, LoudnessMath.gainDb(-24f, 0.3f), 0.01f)
    @Test fun loudBookIsReduced() = assertEquals(-6f, LoudnessMath.gainDb(-12f, 0.9f), 0.01f)
    @Test fun boostIsLimitedToNineDb() = assertEquals(9f, LoudnessMath.gainDb(-40f, 0.05f), 0.01f)
    @Test fun cutIsLimitedToTwelveDb() = assertEquals(-12f, LoudnessMath.gainDb(-3f, 1f), 0.01f)
    @Test fun boostRespectsPeakHeadroom() = assertEquals(-20f * log10(0.8f) - 0.3f, LoudnessMath.gainDb(-26f, 0.8f), 0.01f)
    @Test fun clippedFileIsNeverBoosted() = assertEquals(0f, LoudnessMath.gainDb(-26f, 1f), 0.01f)

    @Test fun meterMeasuresSineRms() {
        val meter = LoudnessMath.BlockMeter(4000)
        repeat(40000) { meter.add((0.5 * sin(2 * PI * it / 100.0)).toFloat()) }
        assertEquals(-9.03f, meter.rmsDb()!!, 0.1f)
        assertEquals(0.5f, meter.peak, 0.01f)
    }

    @Test fun meterIgnoresSilence() {
        val meter = LoudnessMath.BlockMeter(1000)
        repeat(5000) { meter.add(0f) }
        assertNull(meter.rmsDb())
        repeat(1000) { meter.add(if (it % 2 == 0) 0.1f else -0.1f) }
        assertNotNull(meter.rmsDb())
        assertEquals(-20f, meter.rmsDb()!!, 0.1f)
    }
}
