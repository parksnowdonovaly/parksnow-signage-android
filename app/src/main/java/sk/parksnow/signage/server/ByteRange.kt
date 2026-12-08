package sk.parksnow.signage.server

internal data class ByteRange(val first: Long, val last: Long) {
    val length get() = last - first + 1
    companion object {
        fun parse(header: String, size: Long): ByteRange {
            require(size > 0)
            val match = Regex("bytes=([0-9]*)-([0-9]*)").matchEntire(header) ?: throw IllegalArgumentException()
            val left = match.groupValues[1]; val right = match.groupValues[2]
            if (left.isEmpty()) {
                val suffix = right.toLongOrNull() ?: throw IllegalArgumentException()
                require(suffix > 0)
                return ByteRange((size - suffix).coerceAtLeast(0), size - 1)
            }
            val first = left.toLongOrNull() ?: throw IllegalArgumentException()
            val last = if (right.isEmpty()) size - 1 else (right.toLongOrNull() ?: throw IllegalArgumentException()).coerceAtMost(size - 1)
            require(first in 0 until size && last >= first)
            return ByteRange(first, last)
        }
    }
}
