package de.basecore.klangkiste2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverMatcherTest {
    @Test
    fun exactNameMatchWinsCaseInsensitive() {
        assertEquals("Hoerspiel.JPG", CoverMatcher.pick(listOf("other.png", "Hoerspiel.JPG"), listOf("hoerspiel.taf"), listOf("hoerspiel.taf")))
    }

    @Test
    fun tafWithoutOwnCoverDoesNotTakeForeignCover() {
        assertNull(CoverMatcher.pick(listOf("a.jpg"), listOf("b.taf"), listOf("a.taf", "b.taf")))
    }

    @Test
    fun genericCoverNotUsedForOneOfSeveralTafs() {
        assertNull(CoverMatcher.pick(listOf("cover.jpg"), listOf("b.taf"), listOf("a.taf", "b.taf")))
    }

    @Test
    fun genericCoverUsedForSingleTaf() {
        assertEquals("cover.jpg", CoverMatcher.pick(listOf("cover.jpg"), listOf("x.taf"), listOf("x.taf")))
    }

    @Test
    fun foreignCoverExcludedForOtherAudio() {
        assertNull(CoverMatcher.pick(listOf("a.jpg"), listOf("b.mp3"), listOf("a.mp3", "b.mp3")))
    }

    @Test
    fun nonImageIsIgnored() {
        assertNull(CoverMatcher.pick(listOf("x.txt"), listOf("x.taf"), listOf("x.taf")))
    }
}
