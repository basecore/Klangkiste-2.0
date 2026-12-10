package de.basecore.klangkiste2.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class FadeGainTest {
    @Test fun staysAtFullVolumeUntilFadeStarts() {
        assertEquals(1f, fadeGain(30_000L, 20_000L), 0f)
        assertEquals(1f, fadeGain(20_000L, 20_000L), 0f)
    }

    @Test fun fadesLinearlyAndClampsAtZero() {
        assertEquals(0.5f, fadeGain(10_000L, 20_000L), 0f)
        assertEquals(0f, fadeGain(0L, 20_000L), 0f)
        assertEquals(0f, fadeGain(-1L, 20_000L), 0f)
    }

    @Test fun shortTimerCanUseItsEntireDuration() {
        assertEquals(1f, fadeGain(6_000L, 6_000L), 0f)
        assertEquals(0.5f, fadeGain(3_000L, 6_000L), 0f)
    }
}
