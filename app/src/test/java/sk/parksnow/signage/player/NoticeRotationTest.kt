package sk.parksnow.signage.player

import org.junit.Assert.*
import org.junit.Test
import sk.parksnow.signage.content.Notice

class NoticeRotationTest {
    private fun notice(id: String, mode: String = "interleave", category: String = "info", every: Int = 1) =
        Notice(id, id, "", "", "", category, mode, 5, every, true, null, null)

    @Test fun interleavedNoticeWaitsForBoundaryAndCountsEachItem() {
        val rotation = NoticeRotation()
        val rows = listOf(notice("a", every = 2))
        assertNull(rotation.next(rows, 0, 0, true))
        assertNull(rotation.next(rows, 0, 1, true, true))
        assertNull(rotation.next(rows, 0, 2, true))
        assertEquals("a", rotation.next(rows, 0, 3, true, true)?.id)
        assertNull(rotation.next(rows, 0, 5003, true))
        assertNull(rotation.next(rows, 0, 5004, true, true))
        assertEquals("a", rotation.next(rows, 0, 5005, true, true)?.id)
    }

    @Test fun reducingFrequencyMidVideoWaitsUntilVideoEnds() {
        val rotation = NoticeRotation()
        val row = notice("a", every = 3)
        rotation.next(listOf(row), 0, 0, true)
        rotation.next(listOf(row), 0, 1, true, true)
        assertNull(rotation.next(listOf(row.copy(every = 1)), 0, 2, true))
        assertEquals("a", rotation.next(listOf(row.copy(every = 1)), 0, 3, true, true)?.id)
    }

    @Test fun multipleDueNoticesPlayOnceThenReturnToMedia() {
        val rotation = NoticeRotation()
        val rows = listOf(notice("a"), notice("b", category = "urgent"))
        rotation.next(rows, 0, 0, true)
        assertEquals("b", rotation.next(rows, 0, 1, true, true)?.id)
        assertEquals("a", rotation.next(rows, 0, 5001, true)?.id)
        assertNull(rotation.next(rows, 0, 10001, true))
    }

    @Test fun newUrgentExclusiveInterruptsAndOtherNoticesStillGetTime() {
        val rotation = NoticeRotation()
        val ordinary = notice("ordinary", "exclusive")
        val urgent = notice("urgent", "exclusive", "urgent")
        assertEquals(ordinary, rotation.next(listOf(ordinary), 0, 0, true))
        val rows = listOf(ordinary, urgent)
        assertEquals(urgent, rotation.next(rows, 0, 1000, true))
        assertEquals(ordinary, rotation.next(rows, 0, 6000, true))
        assertEquals(ordinary, rotation.next(rows, 0, 6001, true))
        assertEquals(urgent, rotation.next(rows, 0, 11000, true))
    }

    @Test fun disabledDeletedAndExpiredNoticesStopImmediately() {
        for (replacement in listOf(emptyList(), listOf(notice("a", "exclusive").copy(enabled = false)),
            listOf(notice("a", "exclusive").copy(ends = 100L)))) {
            val rotation = NoticeRotation()
            rotation.next(listOf(notice("a", "exclusive")), 0, 0, true)
            assertNull(rotation.next(replacement, 100, 100, true))
        }
    }

    @Test fun startsInclusiveAndEndsExclusive() {
        val rotation = NoticeRotation()
        val row = notice("a", "exclusive").copy(starts = 100, ends = 200)
        assertNull(rotation.next(listOf(row), 99, 0, true))
        assertEquals(row, rotation.next(listOf(row), 100, 1, true))
        assertNull(rotation.next(listOf(row), 200, 2, true))
    }

    @Test fun noMediaRotatesContinuouslyAndFinishesWhenRemoved() {
        val rotation = NoticeRotation()
        val rows = listOf(notice("a"), notice("b"))
        assertEquals("a", rotation.next(rows, 0, 0, false)?.id)
        assertEquals("b", rotation.next(rows, 0, 5000, false)?.id)
        assertEquals("a", rotation.next(rows, 0, 10000, false)?.id)
        assertNull(rotation.next(emptyList(), 0, 10001, false))
    }

    @Test fun editedNoticeUpdatesImmediatelyAndGetsNewDuration() {
        val rotation = NoticeRotation()
        val row = notice("a", "exclusive")
        val other = notice("b", "exclusive")
        rotation.next(listOf(row, other), 0, 0, true)
        val edited = row.copy(title = "Updated", seconds = 10)
        assertEquals(edited, rotation.next(listOf(edited, other), 0, 1000, true))
        assertEquals(edited, rotation.next(listOf(edited, other), 0, 6000, true))
        assertEquals(other, rotation.next(listOf(edited, other), 0, 11000, true))
    }

    @Test fun backgroundTimeDoesNotConsumeNoticeDurationButValidityStillExpires() {
        val rotation = NoticeRotation()
        val rows = listOf(notice("a", "exclusive").copy(ends = 50000), notice("b", "exclusive"))
        rotation.next(rows, 0, 0, true)
        rotation.postpone(10000)
        assertEquals("a", rotation.next(rows, 11000, 11000, true)?.id)
        assertEquals("b", rotation.next(rows, 50000, 11001, true)?.id)
    }

    @Test fun newInterleavedNoticeDoesNotInheritOldItemCount() {
        val rotation = NoticeRotation()
        repeat(5) { rotation.next(emptyList(), 0, it.toLong(), true, true) }
        val rows = listOf(notice("a", every = 2))
        assertNull(rotation.next(rows, 0, 6, true))
        assertNull(rotation.next(rows, 0, 7, true, true))
        assertEquals("a", rotation.next(rows, 0, 8, true, true)?.id)
    }
}
