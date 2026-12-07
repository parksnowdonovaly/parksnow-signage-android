package sk.parksnow.signage.player

import sk.parksnow.signage.content.Notice

/** Playback decisions use monotonic time for durations and wall time for validity. */
internal class NoticeRotation {
    var current: Notice? = null
        private set
    private var deadline = 0L
    private var completedItems = 0L
    private var betweenBatch = false
    private val lastShown = mutableMapOf<String, Long>()
    private var knownExclusive = emptySet<String>()
    private val cursor = mutableMapOf<String, String>()

    fun next(
        records: List<Notice>,
        wallTime: Long,
        elapsedTime: Long,
        hasMedia: Boolean,
        itemCompleted: Boolean = false,
    ): Notice? {
        if (itemCompleted) {
            completedItems++
            betweenBatch = true
        }
        val enabled = records.filter { it.enabled }
        lastShown.keys.retainAll(enabled.map { it.id }.toSet())
        enabled.forEach { lastShown.putIfAbsent(it.id, completedItems) }
        val active = enabled.filter { it.active(wallTime) }
            .sortedBy { Notice.categories.indexOf(it.category) }
        val exclusive = active.filter { it.mode == "exclusive" }
        val newcomers = exclusive.filterNot { it.id in knownExclusive }
        knownExclusive = exclusive.map { it.id }.toSet()
        val previous = current
        val replacement = active.firstOrNull { it.id == previous?.id }
        val interrupt = when {
            previous == null -> null
            previous.mode != "exclusive" -> exclusive.firstOrNull()
            else -> newcomers.firstOrNull {
                Notice.categories.indexOf(it.category) < Notice.categories.indexOf(previous.category)
            }
        }
        if (interrupt != null) {
            finish()
            return start(interrupt, elapsedTime)
        }
        if (replacement != null && previous?.mode == replacement.mode) {
            if (replacement != previous) return start(replacement, elapsedTime)
            if (elapsedTime < deadline) return current
        }
        finish()
        val candidates = exclusive.ifEmpty {
            if (hasMedia && !betweenBatch) emptyList()
            else active.filter {
                it.mode == "interleave" && (!hasMedia || completedItems - lastShown.getValue(it.id) >= it.every)
            }
        }
        if (candidates.isEmpty()) {
            betweenBatch = false
            return null
        }
        val index = candidates.indexOfFirst { it.id == cursor[candidates.first().mode] }
        return start(candidates[(index + 1) % candidates.size], elapsedTime)
    }

    /** Do not count time spent behind another application as displayed time. */
    fun postpone(milliseconds: Long) {
        if (current != null) deadline += milliseconds.coerceAtLeast(0)
    }

    fun stop() {
        finish()
        betweenBatch = false
        knownExclusive = emptySet()
    }

    private fun start(notice: Notice, now: Long): Notice {
        current = notice
        deadline = now + notice.seconds * 1_000L
        return notice
    }

    private fun finish() {
        current?.let {
            cursor[it.mode] = it.id
            lastShown[it.id] = completedItems
        }
        current = null
    }
}
