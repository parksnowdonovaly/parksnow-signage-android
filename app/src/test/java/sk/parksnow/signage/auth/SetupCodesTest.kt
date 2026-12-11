package sk.parksnow.signage.auth

import org.junit.Assert.*
import org.junit.Test

class SetupCodesTest {
    @Test fun leadingZerosAndCopiedWhitespaceArePreserved() {
        assertEquals("004207", SetupCodes.normalize("004 207"))
        assertEquals("004207", SetupCodes.normalize(" \n004\u00a0207\t"))
        for (invalid in listOf("00420", "0042070", "004-207", "OO4207", "٠٠٤٢٠٧", " ".repeat(33) + "004207")) {
            assertNull(invalid, SetupCodes.normalize(invalid))
        }
    }

    @Test fun generatedCodesHaveSixAsciiDigits() {
        repeat(100) { assertTrue(Regex("[0-9]{6}").matches(SetupCodes.create())) }
    }
}
