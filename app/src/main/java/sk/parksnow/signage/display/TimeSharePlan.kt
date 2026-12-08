package sk.parksnow.signage.display

/** Pure budget calculation. A planned slot is never proof that an advertisement was displayed. */
internal data class TimeSharePlan(val parksnowPercent: Int, val cycleMinutes: Int) {
    init { require(parksnowPercent in 0..100 && cycleMinutes in 5..1440) }
    val cycleMs = cycleMinutes * 60_000L
    val parksnowMs = cycleMs * parksnowPercent / 100
    val qexMs = cycleMs - parksnowMs
    fun slot(elapsedMs: Long): String {
        require(elapsedMs >= 0)
        return if (elapsedMs % cycleMs < parksnowMs) "parksnow" else "qex"
    }
    fun remainingMs(elapsedMs: Long): Long {
        val position = elapsedMs % cycleMs
        return if (slot(elapsedMs) == "parksnow" && qexMs > 0) parksnowMs - position else cycleMs - position
    }
}
