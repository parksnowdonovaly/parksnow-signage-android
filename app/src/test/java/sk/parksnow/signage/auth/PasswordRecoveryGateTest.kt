package sk.parksnow.signage.auth
import org.junit.Assert.*
import org.junit.Test

class PasswordRecoveryGateTest {
    private val admin = Account("owner", Role.ADMIN)
    @Test fun requiresLocalIssueMatchingAccountAndSingleUse() {
        val gate = PasswordRecoveryGate { 0L }
        assertFalse(gate.consume("owner", "123456"))
        val ticket = gate.begin(admin)
        assertFalse(gate.consume("other", ticket.code))
        assertTrue(gate.consume(" OWNER ", ticket.code.chunked(3).joinToString(" ")))
        assertFalse(gate.consume("owner", ticket.code))
        assertNull(gate.state.value)
    }
    @Test fun expiresAndCancelsAndLimitsAttempts() {
        var now = 0L
        val gate = PasswordRecoveryGate { now }
        var ticket = gate.begin(admin)
        now = 300_000
        assertFalse(gate.consume("owner", ticket.code))
        ticket = gate.begin(admin); gate.cancel()
        assertFalse(gate.consume("owner", ticket.code))
        ticket = gate.begin(admin)
        repeat(8) { assertFalse(gate.consume("wrong-account", ticket.code)) }
        assertFalse(gate.consume("owner", ticket.code))
        assertNull(gate.state.value)
    }
    @Test fun editorCannotReceiveRecoveryGrant() {
        try { PasswordRecoveryGate { 0L }.begin(Account("editor", Role.EDITOR)); fail() }
        catch (_: IllegalArgumentException) { }
    }
}
