package sk.parksnow.signage.auth

import android.os.SystemClock
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Issued only by the PIN-unlocked local UI, never by a web endpoint. */
internal class PasswordRecoveryGate(private val now: () -> Long = { SystemClock.elapsedRealtime() }) {
    data class Ticket(val username: String, val code: String, val expiresAt: Long)
    private val current = MutableStateFlow<Ticket?>(null)
    val state = current.asStateFlow()
    private var attempts = 0

    @Synchronized fun begin(account: Account): Ticket {
        require(account.role == Role.ADMIN)
        attempts = 0
        return Ticket(account.username, SetupCodes.create(), now() + 5 * 60_000).also { current.value = it }
    }
    @Synchronized fun cancel() { current.value = null; attempts = 0 }
    @Synchronized fun expire(ticket: Ticket) {
        if (current.value == ticket && now() >= ticket.expiresAt) cancel()
    }
    @Synchronized fun consume(username: String, supplied: String): Boolean {
        val ticket = current.value ?: return false
        if (now() >= ticket.expiresAt || attempts >= 8) { cancel(); return false }
        attempts++
        val code = SetupCodes.normalize(supplied)
        val matched = username.trim().lowercase(Locale.ROOT) == ticket.username && code != null &&
            MessageDigest.isEqual(ticket.code.toByteArray(Charsets.UTF_8), code.toByteArray(Charsets.UTF_8))
        if (matched || attempts >= 8) cancel()
        return matched
    }
}

internal object LocalPasswordRecovery { val gate = PasswordRecoveryGate() }
