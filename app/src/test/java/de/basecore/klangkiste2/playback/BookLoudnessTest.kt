package de.basecore.klangkiste2.playback

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class BookLoudnessTest {
    @Test fun combinesChaptersIntoOneDurationWeightedGain() {
        val book = BookEnergy()
        book.add(10.0, 1000, 1000)
        book.add(900.0, 3000, 1000)
        book.observePeak(0.8)
        assertEquals((0.055 / sqrt(0.91 / 4.0)).toFloat(), book.gain(), 0.00001f)
    }

    @Test fun quietAndLoudBooksApproachTheSameLevel() {
        val quiet = BookEnergy()
        quiet.add(0.1, 1000, 1000)
        quiet.observePeak(0.03)
        val loud = BookEnergy()
        loud.add(40.0, 1000, 1000)
        loud.observePeak(0.6)
        assertEquals(5.5f, quiet.gain(), 0.00001f)
        assertEquals(0.275f, loud.gain(), 0.00001f)
        assertEquals(0.01f * quiet.gain(), 0.20f * loud.gain(), 0.00001f)
    }

    @Test fun loudPeakLimitsTheGainForTheEntireBook() {
        val book = BookEnergy()
        book.add(0.1, 1000, 1000)
        book.observePeak(0.5)
        assertEquals(1.78f, book.gain(), 0.00001f)
    }

    @Test fun amplificationIsBoundedAndSilenceIsUnchanged() {
        val veryQuiet = BookEnergy()
        veryQuiet.add(0.001, 1000, 1000)
        veryQuiet.observePeak(0.003)
        assertEquals(8f, veryQuiet.gain(), 0f)
        assertEquals(1f, BookEnergy().gain(), 0f)
    }
}
