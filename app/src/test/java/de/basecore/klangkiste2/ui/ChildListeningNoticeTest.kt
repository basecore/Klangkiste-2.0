package de.basecore.klangkiste2.ui

import de.basecore.klangkiste2.core.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChildListeningNoticeTest {
    @Test fun quietHoursTakePrecedenceOverExhaustedLimitAfterMidnight() {
        val now = ZonedDateTime.parse("2026-11-29T06:59:00+01:00[Europe/Berlin]")
        val schedule = ParentalSchedule(quietHours = listOf(QuietHours(
            ListeningWindow(LocalTime.of(22, 0), LocalTime.of(7, 0)), setOf(DayOfWeek.SATURDAY)
        )), limitsMinutes = mapOf(DayOfWeek.SUNDAY to 1))
        assertEquals("Jetzt ist Ruhezeit.", schedule.blockedAt(now, 60_000)?.noticeText())
        assertEquals("Deine Hörzeit für heute ist aufgebraucht.", schedule.blockedAt(now.plusMinutes(1), 60_000)?.noticeText())
        assertNull(schedule.blockedAt(now.plusMinutes(1), 59_999))
    }
}
