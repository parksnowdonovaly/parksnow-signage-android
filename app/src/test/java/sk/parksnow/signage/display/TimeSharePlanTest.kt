package sk.parksnow.signage.display

import org.junit.Assert.*
import org.junit.Test

class TimeSharePlanTest {
    @Test fun seventyThirtyHasExactBoundariesAndRepeats() {
        val plan = TimeSharePlan(70, 30)
        assertEquals(21 * 60_000L, plan.parksnowMs)
        assertEquals(9 * 60_000L, plan.qexMs)
        assertEquals("parksnow", plan.slot(0))
        assertEquals("parksnow", plan.slot(plan.parksnowMs - 1))
        assertEquals("qex", plan.slot(plan.parksnowMs))
        assertEquals("parksnow", plan.slot(plan.cycleMs))
        assertEquals(plan.qexMs, plan.remainingMs(plan.parksnowMs))
    }
    @Test fun zeroAndFullShareNeverInventOtherSlots() {
        assertEquals("qex", TimeSharePlan(0, 30).slot(0))
        assertEquals("qex", TimeSharePlan(0, 30).slot(1_799_999))
        assertEquals("parksnow", TimeSharePlan(100, 30).slot(1_799_999))
        assertEquals(1L, TimeSharePlan(100, 30).remainingMs(1_799_999))
    }
    @Test fun fractionalMinutesStillPreserveTotalCycle() {
        val plan = TimeSharePlan(33, 5)
        assertEquals(99_000L, plan.parksnowMs)
        assertEquals(plan.cycleMs, plan.parksnowMs + plan.qexMs)
        assertEquals("parksnow", plan.slot(300_000L * 10_000))
    }
    @Test(expected = IllegalArgumentException::class) fun invalidPercentageRejected() { TimeSharePlan(101, 30) }
}
