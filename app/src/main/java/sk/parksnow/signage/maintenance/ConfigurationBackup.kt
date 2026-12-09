package sk.parksnow.signage.maintenance

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import sk.parksnow.signage.content.Program
import sk.parksnow.signage.content.MediaSettings
import sk.parksnow.signage.content.Notice
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object ConfigurationLock { val monitor = Any() }

/** Configuration only. Media and the device TLS identity are never replaced. */
internal class ConfigurationBackup(private val context: Context) {
    private val directory = File(context.noBackupFilesDir, "maintenance").apply { mkdirs() }
    private val journal = AtomicFile(File(directory, "restore-pending.json"))
    private val recovery = AtomicFile(File(directory, "before-change.json"))
    private val settings = mapOf(
        "local-server" to mapOf("port" to 8090),
        "startup" to mapOf("boot" to true, "initialized" to true),
        "offline-player" to mapOf("image-seconds" to 8),
        "appearance" to mapOf("language" to "sk"),
        "philips-display" to mapOf("host" to "127.0.0.1", "monitorId" to 1),
        "updates" to mapOf("repository" to "", "channel" to "stable"),
        "rotation" to mapOf("config" to sk.parksnow.signage.display.RotationSettings.DEFAULT),
        "device-settings" to mapOf("name" to "ParkSnow Signage", "mediaLimitMiB" to 16384, "reserveMiB" to 2048, "muted" to false, "clockEnabled" to false, "clockSeconds" to 10, "clockEvery" to 3),
    )

    fun automatic() = synchronized(ConfigurationLock.monitor) {
        atomic(recovery, snapshot().toString().toByteArray())
    }

    fun export(password: String): JSONObject = synchronized(ConfigurationLock.monitor) {
        seal(snapshot().toString().toByteArray(), password)
    }

    fun restore(envelope: JSONObject, password: String, onRestored: () -> Unit) {
        val plain = open(envelope, password)
        val proposed = try { JSONObject(plain.toString(Charsets.UTF_8)) } finally { plain.fill(0) }
        synchronized(ConfigurationLock.monitor) {
            validate(proposed)
            // Avoid reusing revisions held by browsers before restore.
            val nextProgram = proposed.getJSONObject("content").getJSONObject("program")
            val current = snapshot()
            nextProgram.put("revision", maxOf(nextProgram.getLong("revision"), current.getJSONObject("content")
                .getJSONObject("program").getLong("revision")) + 1)
            atomic(recovery, current.toString().toByteArray())
            atomic(journal, proposed.toString().toByteArray())
            try {
                apply(proposed)
                onRestored()
                journal.delete()
                AppLog.event("configuration_restored")
            } catch (error: Exception) {
                // Keep the journal until rollback has completed, so startup can recover after a power loss.
                atomic(journal, current.toString().toByteArray())
                apply(current)
                onRestored()
                journal.delete()
                throw error
            }
        }
    }

    fun recoverInterrupted() = synchronized(ConfigurationLock.monitor) {
        if (journal.baseFile.exists() || File(journal.baseFile.path + ".bak").exists()) {
            val pending = JSONObject(journal.readFully().toString(Charsets.UTF_8))
            validate(pending)
            apply(pending)
            journal.delete()
            AppLog.event("configuration_recovered")
        }
    }

    fun exportRecovery(password: String): JSONObject = synchronized(ConfigurationLock.monitor) {
        seal(recovery.readFully(), password)
    }

    fun hasRecovery() = recovery.baseFile.exists()

    private fun snapshot(): JSONObject {
        val accounts = JSONArray(AtomicFile(File(context.noBackupFilesDir, "accounts-v1.json")).readFully().toString(Charsets.UTF_8))
        val contentFile = AtomicFile(File(context.noBackupFilesDir, "program.json"))
        val content = try { JSONObject(contentFile.readFully().toString(Charsets.UTF_8)) }
            catch (_: java.io.FileNotFoundException) { JSONObject().put("program", Program().json()).put("media", JSONObject()) }
        val preferences = JSONObject()
        settings.forEach { (name, defaults) ->
            val stored = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            preferences.put(name, JSONObject().apply { defaults.forEach { (key, default) -> put(key, stored.all[key] ?: default) } })
        }
        return JSONObject().put("schema", 1).put("package", context.packageName).put("createdAt", System.currentTimeMillis())
            .put("versionCode", context.packageManager.getPackageInfo(context.packageName, 0).longVersionCodeCompat())
            .put("accounts", accounts).put("content", content).put("preferences", preferences)
            .put("notices", JSONArray(context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE).getString("items", "[]")))
    }

    private fun validate(data: JSONObject) {
        require(data.getInt("schema") == 1 && data.getString("package") == context.packageName)
        val accounts = data.getJSONArray("accounts")
        require(accounts.length() in 1..32)
        val names = mutableSetOf<String>()
        var admin = false
        repeat(accounts.length()) {
            val row = accounts.getJSONObject(it)
            require(Regex("[a-z0-9][a-z0-9_.-]{2,31}").matches(row.getString("username")))
            require(names.add(row.getString("username")))
            require(row.getString("role") in listOf("ADMIN", "EDITOR"))
            admin = admin || row.getString("role") == "ADMIN"
            require(Base64.decode(row.getString("salt"), Base64.NO_WRAP).size == 16)
            require(Base64.decode(row.getString("hash"), Base64.NO_WRAP).size == 32)
        }
        require(admin)
        val content = data.getJSONObject("content")
        val program = Program.read(content.getJSONObject("program"))
        require(program.revision < Long.MAX_VALUE - 1)
        val media = content.getJSONObject("media")
        require(media.length() <= 10000)
        media.keys().forEach { id ->
            require(MEDIA_ID.matches(id) || sk.parksnow.signage.content.ContentRepository.CLOCK_ID.matches(id))
            MediaSettings.read(media.getJSONObject(id))
        }
        require(program.playlists.all { list -> list.items.all { item ->
            (MEDIA_ID.matches(item.mediaId) && File(context.noBackupFilesDir, "media/${item.mediaId}").isFile) ||
                (sk.parksnow.signage.content.ContentRepository.CLOCK_ID.matches(item.mediaId) && media.has(item.mediaId))
        } }) { "missing_media" }
        val notices = data.getJSONArray("notices")
        require(notices.length() <= 100)
        val ids = mutableSetOf<String>()
        repeat(notices.length()) {
            val row = notices.getJSONObject(it)
            val id = row.getString("id")
            require(Regex("[0-9a-f-]{36}").matches(id) && ids.add(id))
            Notice.parse(row, id)
        }
        val preferences = data.getJSONObject("preferences")
        // Schema 1 backups from before device settings were added remain restorable.
        if (!preferences.has("rotation")) preferences.put("rotation", JSONObject(settings.getValue("rotation")))
        sk.parksnow.signage.display.RotationSettings.validate(JSONObject(preferences.getJSONObject("rotation").getString("config")))
        if (!preferences.has("device-settings")) preferences.put("device-settings", JSONObject(settings.getValue("device-settings")))
        val device = preferences.getJSONObject("device-settings")
        for (key in listOf("clockEnabled", "clockSeconds", "clockEvery"))
            if (!device.has(key)) device.put(key, settings.getValue("device-settings").getValue(key))
        require(preferences.keys().asSequence().toSet() == settings.keys)
        settings.forEach { (name, defaults) ->
            val values = preferences.getJSONObject(name)
            require(values.keys().asSequence().toSet() == defaults.keys)
            defaults.forEach { (key, default) -> require(values.get(key).javaClass == default.javaClass) }
        }
        require(preferences.getJSONObject("local-server").getInt("port") in 1024..65535)
        require(preferences.getJSONObject("offline-player").getInt("image-seconds") in 1..300)
        require(preferences.getJSONObject("appearance").getString("language") in listOf("sk", "en"))
        require(preferences.getJSONObject("philips-display").getInt("monitorId") in 1..255)
        require(Regex("[0-9.]{7,15}").matches(preferences.getJSONObject("philips-display").getString("host")))
        sk.parksnow.signage.settings.DeviceSettings.validate(JSONObject(preferences.getJSONObject("device-settings").toString())
            .put("port", preferences.getJSONObject("local-server").getInt("port"))
            .put("imageSeconds", preferences.getJSONObject("offline-player").getInt("image-seconds"))
            .put("boot", preferences.getJSONObject("startup").getBoolean("boot")))
        val update = preferences.getJSONObject("updates")
        require(update.getString("channel") in listOf("stable", "beta"))
        require(update.getString("repository").isEmpty() || REPOSITORY.matches(update.getString("repository")))
    }

    private fun apply(data: JSONObject) {
        atomic(AtomicFile(File(context.noBackupFilesDir, "accounts-v1.json")), data.getJSONArray("accounts").toString().toByteArray())
        atomic(AtomicFile(File(context.noBackupFilesDir, "program.json")), data.getJSONObject("content").toString().toByteArray())
        settings.keys.forEach { name ->
            val values = data.getJSONObject("preferences").getJSONObject(name)
            val edit = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            values.keys().forEach { key -> when (val value = values.get(key)) {
                is String -> edit.putString(key, value)
                is Int -> edit.putInt(key, value)
                is Boolean -> edit.putBoolean(key, value)
            } }
            if (!edit.commit()) throw IOException("settings_write_failed")
        }
        if (!context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE).edit()
                .putString("items", data.getJSONArray("notices").toString()).commit()) throw IOException("notices_write_failed")
        sk.parksnow.signage.display.DisplayGate.disarm()
        sk.parksnow.signage.display.PowerGate.disarm()
    }

    companion object {
        const val MAX_BYTES = 2 * 1024 * 1024
        val REPOSITORY = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,99}/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")
        private val MEDIA_ID = Regex("[0-9]{13}-[0-9a-f-]{36}\\.(mp4|jpg|png|webp)")
        private const val ITERATIONS = 600_000
        fun atomic(file: AtomicFile, bytes: ByteArray) {
            val output = file.startWrite()
            try { output.write(bytes); file.finishWrite(output) }
            catch (error: Exception) { file.failWrite(output); throw error }
        }
        private fun key(password: String, salt: ByteArray): SecretKeySpec {
            require(password.length in 12..128)
            val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
            return try { SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") }
            finally { spec.clearPassword() }
        }
        fun seal(plain: ByteArray, password: String): JSONObject {
            require(plain.size <= MAX_BYTES)
            val random = SecureRandom()
            val salt = ByteArray(16).also(random::nextBytes)
            val iv = ByteArray(12).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
            cipher.updateAAD("ParkSnowBackup-v1".toByteArray())
            return JSONObject().put("format", "ParkSnowBackup-v1")
                .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                .put("data", Base64.encodeToString(cipher.doFinal(plain), Base64.NO_WRAP))
        }
        fun open(envelope: JSONObject, password: String): ByteArray {
            require(envelope.getString("format") == "ParkSnowBackup-v1")
            require(envelope.toString().length <= MAX_BYTES * 2)
            val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
            val encrypted = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
            require(salt.size == 16 && iv.size == 12 && encrypted.size in 16..MAX_BYTES + 16)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
            cipher.updateAAD("ParkSnowBackup-v1".toByteArray())
            return cipher.doFinal(encrypted)
        }
    }
}

@Suppress("DEPRECATION")
internal fun android.content.pm.PackageInfo.longVersionCodeCompat(): Long =
    if (android.os.Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
