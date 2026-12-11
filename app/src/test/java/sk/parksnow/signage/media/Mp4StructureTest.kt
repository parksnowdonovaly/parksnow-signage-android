package sk.parksnow.signage.media

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

class Mp4StructureTest {
    private fun box(type: String, payload: ByteArray, extended: Boolean = false): ByteArray = ByteArrayOutputStream().also { bytes ->
        DataOutputStream(bytes).use {
            it.writeInt(if (extended) 1 else payload.size + 8); it.writeBytes(type)
            if (extended) it.writeLong(payload.size.toLong() + 16)
            it.write(payload)
        }
    }.toByteArray()
    private val ftyp = box("ftyp", "isom0000".toByteArray())
    private fun inspect(bytes: ByteArray): Boolean {
        val file = File.createTempFile("mp4-structure-", ".part")
        return try { file.writeBytes(bytes); Mp4Structure.complete(file) } finally { file.delete() }
    }
    @Test fun permitsMoovBeforeOrAfterMediaAndExtendedSizes() {
        val movie = box("moov", ByteArray(8)); val media = box("mdat", ByteArray(16), true)
        assertTrue(inspect(ftyp + movie + media))
        assertTrue(inspect(box("free", ByteArray(4)) + ftyp + media + movie))
    }
    @Test fun rejectsTruncatedFastStartMissingMovieAndInvalidExtents() {
        val complete = ftyp + box("moov", ByteArray(8)) + box("mdat", ByteArray(16))
        assertFalse(inspect(complete.copyOf(complete.size - 1)))
        assertFalse(inspect(ftyp + box("mdat", ByteArray(16))))
        assertFalse(inspect(complete + byteArrayOf(1)))
        val invalid = box("mdat", ByteArray(0), true).also { for (i in 8..15) it[i] = 0xff.toByte() }
        assertFalse(inspect(ftyp + box("moov", ByteArray(8)) + invalid))
    }
}
