package sk.parksnow.signage.auth

import java.security.SecureRandom

/** Human-readable first-use pairing codes; never used as session tokens or TV PINs. */
internal object SetupCodes {
    private val random = SecureRandom()
    fun create(): String = random.nextInt(1_000_000).toString().padStart(6, '0')

    fun normalize(input: String): String? {
        if (input.length > 32) return null
        val digits = input.filterNot { it == ' ' || it == '\u00a0' || it == '\t' || it == '\r' || it == '\n' }
        return digits.takeIf { it.length == 6 && it.all { digit -> digit in '0'..'9' } }
    }
}
