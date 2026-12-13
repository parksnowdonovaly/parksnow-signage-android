package sk.parksnow.signage.auth

import android.os.SystemClock
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

internal fun randomCredential(): String = Base64.encodeToString(
    ByteArray(32).also(SecureRandom()::nextBytes),
    Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE,
)

internal class Sessions(private val now: () -> Long = { SystemClock.elapsedRealtime() }) {
    private val entries = LinkedHashMap<String, Session>()

    @Synchronized
    fun open(account: Account): String {
        val now = now()
        prune(now)
        if (entries.size >= 128) entries.remove(entries.keys.first())
        val token = randomCredential()
        entries[key(token)] = Session(account, now, now)
        return token
    }

    @Synchronized
    fun find(token: String): Account? {
        val now = now()
        prune(now)
        val session = entries[key(token)] ?: return null
        session.touchedAt = now
        return session.account
    }

    @Synchronized
    fun close(token: String) {
        entries.remove(key(token))
    }

    @Synchronized
    fun revoke(username: String) {
        entries.entries.removeAll { it.value.account.username == username }
    }

    @Synchronized
    fun clear() { entries.clear() }

    private fun prune(now: Long) {
        entries.entries.removeAll {
            now - it.value.touchedAt >= IDLE_MS || now - it.value.openedAt >= MAX_MS
        }
    }

    private fun key(token: String) = Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP,
    )

    private data class Session(val account: Account, val openedAt: Long, var touchedAt: Long)

    companion object {
        private val IDLE_MS = TimeUnit.MINUTES.toMillis(30)
        private val MAX_MS = TimeUnit.HOURS.toMillis(8)
    }
}

internal class AttemptLimit {
    private val recent = ArrayDeque<Pair<String, Long>>()

    @Synchronized
    fun permit(address: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        while (recent.firstOrNull()?.let { now - it.second >= WINDOW_MS } == true) {
            recent.removeFirst()
        }
        if (recent.size >= 48 || recent.count { it.first == address } >= 8) return false
        recent.addLast(address to now)
        return true
    }

    companion object {
        private val WINDOW_MS = TimeUnit.MINUTES.toMillis(5)
    }
}
