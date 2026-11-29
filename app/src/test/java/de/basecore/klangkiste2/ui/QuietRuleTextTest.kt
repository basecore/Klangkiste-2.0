package de.basecore.klangkiste2.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuietRuleTextTest {
    @Test fun overnightRuleKeepsSelectedStartDays() {
        val stored = "22:00-07:00@5,6"
        val rule = requireNotNull(QuietRuleText.decode(stored))
        assertEquals(setOf(5, 6), rule.days)
        assertEquals(stored, rule.encode())
    }

    @Test fun invalidTimeOrDayIsNotDecoded() {
        listOf("25:00-07:00@5", "07:00-07:00@5", "07:00-19:00@0", "07:00-19:00@").forEach {
            assertNull(QuietRuleText.decode(it))
        }
    }
}
