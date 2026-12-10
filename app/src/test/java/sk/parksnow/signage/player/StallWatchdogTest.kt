package sk.parksnow.signage.player

import org.junit.Assert.*
import org.junit.Test

class StallWatchdogTest {
    @Test fun unlimitedProgressAndLoopDoNotTriggerRecovery() {
        val watchdog = StallWatchdog()
        for (now in 0L..300_000L step 1000L)
            assertFalse(watchdog.stalled(now, "video", now % 3000L, true))
    }
    @Test fun stalledTimelineTriggersOnlyAfterAFullWindow() {
        val watchdog = StallWatchdog()
        assertFalse(watchdog.stalled(1000, "video", 500, true))
        assertFalse(watchdog.stalled(30999, "video", 500, true))
        assertTrue(watchdog.stalled(31000, "video", 500, true))
        assertFalse(watchdog.stalled(31001, "video", 500, true))
        assertFalse(watchdog.stalled(32000, "video", 700, true))
    }
    @Test fun pauseSleepOrAudioSuppressionCannotConsumeTheRecoveryWindow() {
        val watchdog = StallWatchdog()
        assertFalse(watchdog.stalled(0, "video", 0, true))
        assertFalse(watchdog.stalled(29000, "video", 0, false))
        assertFalse(watchdog.stalled(1_000_000, "video", 0, false))
        assertFalse(watchdog.stalled(1_000_001, "video", 0, true))
        assertFalse(watchdog.stalled(1_030_000, "video", 0, true))
        assertTrue(watchdog.stalled(1_030_001, "video", 0, true))
    }
    @Test fun itemChangeSeekAndMonotonicResetStartANewWindow() {
        val watchdog = StallWatchdog()
        assertFalse(watchdog.stalled(0, "first", 0, true))
        assertFalse(watchdog.stalled(29999, "second", 0, true))
        assertFalse(watchdog.stalled(30000, "second", 100, true))
        assertFalse(watchdog.stalled(40000, "second", 0, true))
        assertFalse(watchdog.stalled(1, "second", 0, true))
        assertFalse(watchdog.stalled(50000, null, 0, true))
    }
}
