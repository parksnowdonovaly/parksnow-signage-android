package sk.parksnow.signage.content

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    @Test
    fun overnightRuleUsesDayAndValidityAtStart() {
        val friday = LocalDate.parse("2026-12-04")
        val rule = Schedule( setOf(5), LocalTime.of(22, 0), LocalTime.of(4, 0), friday, friday)
        assertFalse(rule.matches(at("2026-12-04T21:59")))
        assertTrue(rule.matches(at("2026-12-04T22:00")))
        assertTrue(rule.matches(at("2026-12-05T03:59")))
        assertFalse(rule.matches(at("2026-12-05T04:00")))
        assertFalse(rule.matches(at("2026-12-11T22:00")))
    }

    @Test
    fun mediaScheduleUsesInclusiveStartAndExclusiveEnd() {
        val settings = MediaSettings(enabled = true, days = setOf(5), start = LocalTime.of(8, 0), end = LocalTime.of(16, 0))
        assertFalse(settings.permits(at("2026-12-04T07:59")))
        assertTrue(settings.permits(at("2026-12-04T08:00")))
        assertFalse(settings.permits(at("2026-12-04T16:00")))
        assertFalse(settings.permits(at("2026-12-05T10:00")))
        assertFalse(settings.copy(enabled = false).permits(at("2026-12-04T10:00")))
    }

    private fun at(value: String) = ZonedDateTime.parse("$value+01:00[Europe/Bratislava]")
}
