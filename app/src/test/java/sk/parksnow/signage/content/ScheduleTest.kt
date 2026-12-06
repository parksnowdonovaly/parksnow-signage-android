package sk.parksnow.signage.content

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    @Test
    fun overnightRuleUsesDayAndValidityAtStart() {
        val friday = LocalDate.parse("2026-12-04")
        val rule = Schedule("night", setOf(5), LocalTime.of(22, 0), LocalTime.of(4, 0), friday, friday)
        assertFalse(rule.matches(at("2026-12-04T21:59")))
        assertTrue(rule.matches(at("2026-12-04T22:00")))
        assertTrue(rule.matches(at("2026-12-05T03:59")))
        assertFalse(rule.matches(at("2026-12-05T04:00")))
        assertFalse(rule.matches(at("2026-12-11T22:00")))
    }

    @Test
    fun firstMatchWinsThenProgramUsesFallback() {
        val first = Playlist("first", "First", emptyList())
        val second = Playlist("second", "Second", emptyList())
        val fallback = Playlist("fallback", "Fallback", emptyList())
        val rule = Schedule(first.id, setOf(5), LocalTime.of(8, 0), LocalTime.of(16, 0), null, null)
        val program = Program(1, fallback.id, listOf(first, second, fallback),
            listOf(rule, rule.copy(playlistId = second.id)))
        assertEquals(first, program.active(at("2026-12-04T08:00")))
        assertEquals(fallback, program.active(at("2026-12-04T16:00")))
    }

    private fun at(value: String) = ZonedDateTime.parse("$value+01:00[Europe/Bratislava]")
}
