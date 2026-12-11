package sk.parksnow.signage.media

import java.io.File
import java.io.RandomAccessFile

/** Check complete top-level ISO BMFF boxes without loading media payloads into RAM. */
internal object Mp4Structure {
    fun complete(file: File): Boolean = RandomAccessFile(file, "r").use { input ->
        val length = input.length()
        var cursor = 0L
        var boxes = 0
        var fileType = false
        var movie = false
        var media = false
        while (cursor < length) {
            if (++boxes > 100_000 || length - cursor < 8) return false
            input.seek(cursor)
            var size = input.readInt().toLong() and 0xffffffffL
            val type = input.readInt()
            var header = 8L
            if (size == 1L) {
                if (length - cursor < 16) return false
                size = input.readLong()
                header = 16L
            } else if (size == 0L) size = length - cursor
            if (size < header || size > length - cursor) return false
            when (type) {
                0x66747970 -> { // ftyp: major brand, minor version, optional compatible brands
                    if (size - header < 8 || (size - header) % 4 != 0L) return false
                    fileType = true
                }
                0x6d6f6f76 -> movie = movie || size > header // moov
                0x6d646174 -> media = media || size > header // mdat
            }
            cursor += size
        }
        fileType && movie && media
    }
}
