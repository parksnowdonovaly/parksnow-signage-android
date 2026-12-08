package sk.parksnow.signage.auth

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.json.JSONArray
import org.json.JSONObject

internal enum class Role { ADMIN, EDITOR }
internal data class Account(val username: String, val role: Role) {
    fun json() = JSONObject().put("username", username).put("role", role.name)
}

internal class AlreadyConfigured : IllegalStateException()
internal class AccountConflict : IllegalStateException()

internal class Accounts(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "accounts-v1.json"))

    fun initialized(): Boolean = synchronized(lock) { read().isNotEmpty() }

    fun setup(username: String, password: String): Account {
        val secret = newAccount(username, password, Role.ADMIN)
        return synchronized(lock) {
            if (read().isNotEmpty()) throw AlreadyConfigured()
            write(listOf(secret))
            secret.account
        }
    }

    fun authenticate(rawName: String, password: String): Account? {
        val username = rawName.trim().lowercase(Locale.ROOT)
        if (password.length > MAX_PASSWORD_LENGTH) return null
        val stored = synchronized(lock) { read().firstOrNull { it.account.username == username } }
        // Unknown users incur the same key derivation as known users.
        val salt = stored?.salt ?: dummySalt
        val expected = stored?.hash ?: dummyHash
        val actual = derive(password, salt)
        return try {
            if (MessageDigest.isEqual(expected, actual)) stored?.account else null
        } finally {
            actual.fill(0)
        }
    }

    fun list(): List<Account> = synchronized(lock) { read().map { it.account } }

    fun create(actor: Account, username: String, password: String, role: Role): Account {
        val secret = newAccount(username, password, role)
        return synchronized(lock) {
            val existing = read()
            if (existing.none { it.account == actor && it.account.role == Role.ADMIN }) throw AccountConflict()
            if (existing.size >= MAX_ACCOUNTS || existing.any { it.account.username == secret.account.username }) {
                throw AccountConflict()
            }
            write(existing + secret)
            secret.account
        }
    }

    fun remove(actor: Account, rawName: String): String = synchronized(lock) {
        val username = normalized(rawName)
        if (username == actor.username) throw AccountConflict()
        val existing = read()
        if (existing.none { it.account == actor && it.account.role == Role.ADMIN }) throw AccountConflict()
        require(existing.any { it.account.username == username })
        val remaining = existing.filterNot { it.account.username == username }
        if (remaining.none { it.account.role == Role.ADMIN }) throw AccountConflict()
        write(remaining)
        username
    }

    fun changePassword(actor: Account, password: String) = synchronized(lock) {
        val existing = read()
        require(existing.any { it.account == actor })
        val replacement = newAccount(actor.username, password, actor.role)
        write(existing.map { if (it.account.username == actor.username) replacement else it })
    }

    private fun newAccount(username: String, password: String, role: Role): Secret {
        val account = Account(normalized(username), role)
        require(password.length in 12..MAX_PASSWORD_LENGTH && password.isNotBlank())
        val salt = ByteArray(16).also(random::nextBytes)
        return Secret(account, salt, derive(password, salt))
    }

    private fun read(): List<Secret> {
        val bytes = try {
            file.readFully()
        } catch (_: FileNotFoundException) {
            return emptyList()
        }
        try {
            val entries = JSONArray(bytes.toString(Charsets.UTF_8))
            return (0 until entries.length()).map { index ->
                val row = entries.getJSONObject(index)
                val username = normalized(row.getString("username"))
                val role = Role.valueOf(row.getString("role"))
                val salt = Base64.decode(row.getString("salt"), Base64.NO_WRAP)
                val hash = Base64.decode(row.getString("hash"), Base64.NO_WRAP)
                require(salt.size == 16 && hash.size == 32)
                Secret(Account(username, role), salt, hash)
            }.also { accounts -> require(accounts.any { it.account.role == Role.ADMIN }) }
        } catch (error: Exception) {
            throw IOException("Invalid account storage", error)
        }
    }

    private fun write(secrets: List<Secret>) {
        val bytes = JSONArray(secrets.map { secret ->
            secret.account.json()
                .put("salt", Base64.encodeToString(secret.salt, Base64.NO_WRAP))
                .put("hash", Base64.encodeToString(secret.hash, Base64.NO_WRAP))
        }).toString().toByteArray(Charsets.UTF_8)
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (error: IOException) {
            file.failWrite(output)
            throw error
        }
    }

    private data class Secret(val account: Account, val salt: ByteArray, val hash: ByteArray)

    companion object {
        private const val MAX_ACCOUNTS = 32
        private const val MAX_PASSWORD_LENGTH = 128
        private const val ITERATIONS = 600_000
        private val lock = sk.parksnow.signage.maintenance.ConfigurationLock.monitor
        private val random = SecureRandom()
        private val dummySalt = ByteArray(16).also(random::nextBytes)
        private val dummyHash = ByteArray(32).also(random::nextBytes)
        private val usernamePattern = Regex("[a-z0-9][a-z0-9_.-]{2,31}")

        private fun normalized(username: String) = username.trim().lowercase(Locale.ROOT)
            .also { require(usernamePattern.matches(it)) }

        private fun derive(password: String, salt: ByteArray): ByteArray {
            val chars = password.toCharArray()
            val spec = PBEKeySpec(chars, salt, ITERATIONS, 256)
            chars.fill('\u0000')
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }
    }
}
