package de.basecore.klangkiste2.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyLimitEditTest {
    private val stored = listOf(30, 0, 30, 0, 45, 0, 0)

    @Test fun addEditAndDeleteKeepUnrelatedDays() {
        assertEquals(listOf(30, 20, 30, 20, 45, 0, 0), applyDailyLimit(stored, emptySet(), setOf(2, 4), 20))
        assertEquals(listOf(0, 20, 20, 0, 45, 0, 0), applyDailyLimit(stored, setOf(1, 3), setOf(2, 3), 20))
        assertEquals(listOf(0, 0, 0, 0, 45, 0, 0), applyDailyLimit(stored, setOf(1, 3), emptySet(), 0))
    }

    @Test(expected = IllegalArgumentException::class) fun cannotReplaceAnotherGroupsDay() {
        applyDailyLimit(stored, setOf(1, 3), setOf(3, 5), 20)
    }
}
