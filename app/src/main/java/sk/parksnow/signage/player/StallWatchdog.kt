package sk.parksnow.signage.player

/** Monotonic timeline watchdog. Inactive, paused or audio-suppressed playback is never repaired. */
internal class StallWatchdog(private val timeoutMs: Long = 30_000L) {
    private var item: String? = null
    private var position = -1L
    private var progressAt: Long? = null

    fun reset() { item = null; position = -1; progressAt = null }
    fun stalled(now: Long, mediaId: String?, positionMs: Long, expectedToAdvance: Boolean): Boolean {
        if (!expectedToAdvance || mediaId == null) { reset(); return false }
        val previous = progressAt
        if (previous == null || mediaId != item || position != positionMs || now < previous) {
            item = mediaId; position = positionMs; progressAt = now
            return false
        }
        if (now - previous < timeoutMs) return false
        progressAt = now
        return true
    }
}
