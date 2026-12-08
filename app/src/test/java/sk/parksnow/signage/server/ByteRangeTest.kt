package sk.parksnow.signage.server
import org.junit.Assert.*
import org.junit.Test
class ByteRangeTest {
    @Test fun supportsClosedOpenAndSuffixRanges() {
        assertEquals(ByteRange(0, 9), ByteRange.parse("bytes=0-9", 100))
        assertEquals(ByteRange(20, 99), ByteRange.parse("bytes=20-", 100))
        assertEquals(ByteRange(90, 99), ByteRange.parse("bytes=-10", 100))
        assertEquals(ByteRange(0, 99), ByteRange.parse("bytes=-200", 100))
        assertEquals(ByteRange(20, 99), ByteRange.parse("bytes=20-999", 100))
    }
    @Test fun rejectsMalformedOverflowAndUnsatisfiableRanges() {
        for (header in listOf("bytes=-", "bytes=-0", "bytes=100-", "bytes=9-2", "bytes=0-1,4-5", "bytes=999999999999999999999999-", "units=0-1"))
            assertThrows(header, IllegalArgumentException::class.java) { ByteRange.parse(header, 100) }
    }
}
