package sk.parksnow.signage.auth

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Device-local settings PIN, separate from web accounts and configuration restores. */
internal class TvSettingsAccess(context: Context, private val now: () -> Long = System::currentTimeMillis) {
    private val file = AtomicFile(File(context.noBackupFilesDir, FILE_NAME))

    fun initialized(): Boolean = synchronized(lock) { read() != null }

    fun setup(pin: String) = synchronized(lock) {
        require(validPin(pin))
        if (read() != null) throw AlreadyConfigured()
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        write(Secret(salt, derive(pin, salt)))
    }

    fun unlock(pin: String): Result = synchronized(lock) {
        val secret = read() ?: return Result.REJECTED
        val time = now()
        if (time < secret.lockedUntil) return Result.LIMITED
        val failures = if (secret.lockedUntil != 0L) 0 else secret.failures
        val actual = if (validPin(pin)) derive(pin, secret.salt) else ByteArray(32)
        val matches = try { validPin(pin) && MessageDigest.isEqual(secret.hash, actual) }
            finally { actual.fill(0) }
        if (matches) {
            write(secret.copy(failures = 0, lockedUntil = 0))
            Result.ALLOWED
        } else {
            val count = failures + 1
            write(secret.copy(failures = count, lockedUntil = if (count >= MAX_ATTEMPTS) time + LOCK_MS else 0))
            if (count >= MAX_ATTEMPTS) Result.LIMITED else Result.REJECTED
        }
    }

    private fun read(): Secret? {
        val bytes = try { file.readFully() } catch (_: FileNotFoundException) { return null }
        try {
            val data = JSONObject(bytes.toString(Charsets.UTF_8))
            require(data.getInt("version") == 1)
            val salt = Base64.decode(data.getString("salt"), Base64.NO_WRAP)
            val hash = Base64.decode(data.getString("hash"), Base64.NO_WRAP)
            val failures = data.getInt("failures")
            val until = data.getLong("lockedUntil")
            require(salt.size == 16 && hash.size == 32 && failures in 0..MAX_ATTEMPTS && until >= 0)
            require((failures == MAX_ATTEMPTS) == (until != 0L))
            return Secret(salt, hash, failures, until)
        } catch (error: Exception) {
            throw IOException("Invalid TV PIN storage", error)
        } finally { bytes.fill(0) }
    }

    private fun write(secret: Secret) {
        val bytes = JSONObject().put("version", 1)
            .put("salt", Base64.encodeToString(secret.salt, Base64.NO_WRAP))
            .put("hash", Base64.encodeToString(secret.hash, Base64.NO_WRAP))
            .put("failures", secret.failures).put("lockedUntil", secret.lockedUntil)
            .toString().toByteArray(Charsets.UTF_8)
        val output = file.startWrite()
        try { output.write(bytes); file.finishWrite(output) }
        catch (error: IOException) { file.failWrite(output); throw error }
        finally { bytes.fill(0) }
    }

    private data class Secret(val salt: ByteArray, val hash: ByteArray, val failures: Int = 0, val lockedUntil: Long = 0)
    enum class Result { ALLOWED, REJECTED, LIMITED }
    companion object {
        const val FILE_NAME = "tv-settings-pin-v1.json"
        const val MAX_ATTEMPTS = 5
        const val LOCK_MS = 5 * 60 * 1000L
        private val lock = Any()
        fun validPin(pin: String) = pin.length == 4 && pin.all { it in '0'..'9' }
        private fun derive(pin: String, salt: ByteArray): ByteArray {
            val chars = pin.toCharArray()
            val spec = PBEKeySpec(chars, salt, 600_000, 256)
            chars.fill('\u0000')
            return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        }
    }
}
