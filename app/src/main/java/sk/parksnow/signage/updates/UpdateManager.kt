package sk.parksnow.signage.updates

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import sk.parksnow.signage.maintenance.AppLog
import sk.parksnow.signage.maintenance.ConfigurationBackup
import sk.parksnow.signage.maintenance.longVersionCodeCompat

internal class UpdateManager internal constructor(private val context: Context) {
    private val preferences = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val directory = File(context.noBackupFilesDir, "updates").apply { mkdirs() }
    val apk = File(directory, "candidate.apk")
    private val stateFile = AtomicFile(File(directory, "state.json"))
    private val worker = Executors.newSingleThreadExecutor()
    private val busy = AtomicBoolean(false)
    private var data = try { JSONObject(stateFile.readFully().toString(Charsets.UTF_8)) } catch (_: Exception) { JSONObject().put("phase", "idle") }

    init {
        File(directory, "candidate.part").delete()
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCodeCompat()
        val target = data.optJSONObject("release")?.optLong("code") ?: 0L
        if (target > 0 && installed >= target) {
            data = JSONObject().put("phase", "installed").put("installedCode", installed)
            apk.delete()
        } else if (data.optString("phase") in listOf("checking", "downloading", "verifying", "installing", "awaiting_confirmation")) {
            data.put("phase", if (apk.isFile && target > 0) "ready" else "interrupted")
        }
    }

    @Synchronized fun status(): JSONObject = JSONObject(data.toString())
        .put("repository", preferences.getString("repository", ""))
        .put("channel", preferences.getString("channel", "stable"))
        .put("busy", busy.get()).put("currentCode", context.packageManager.getPackageInfo(context.packageName, 0).longVersionCodeCompat())
        .put("currentVersion", context.packageManager.getPackageInfo(context.packageName, 0).versionName)

    fun configure(repository: String, channel: String) = exclusive {
        require(repository.isEmpty() || ConfigurationBackup.REPOSITORY.matches(repository))
        require(channel in listOf("stable", "beta"))
        check(preferences.edit().putString("repository", repository).putString("channel", channel).commit())
        synchronized(this) { data = JSONObject().put("phase", "idle"); persist() }
        apk.delete()
    }

    fun check() = submit {
        val repository = preferences.getString("repository", "").orEmpty()
        require(ConfigurationBackup.REPOSITORY.matches(repository)) { "repository_required" }
        phase("checking")
        val release = ReleaseSource.select(ReleaseSource.releases(repository), preferences.getString("channel", "stable") == "beta",
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCodeCompat())
        synchronized(this) {
            data = JSONObject().put("phase", if (release == null) "up_to_date" else "available")
                .put("checkedAt", System.currentTimeMillis())
            release?.let { data.put("release", it.json()) }
            persist()
        }
        apk.delete()
        AppLog.event("update_checked")
    }

    fun download() = submit {
        val release = release()
        check(directory.usableSpace > 2L * release.bytes + 2L * 1024 * 1024 * 1024) { "update_storage" }
        phase("downloading")
        val part = File(directory, "candidate.part")
        try {
            ReleaseSource.read(release.url) { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(65536)
                    var received = 0L
                    var lastPercent = -1
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        received += count
                        require(received <= release.bytes) { "apk_size" }
                        check(directory.usableSpace > 2L * 1024 * 1024 * 1024) { "update_storage" }
                        output.write(buffer, 0, count)
                        val percent = (received * 100 / release.bytes).toInt()
                        if (percent != lastPercent) { synchronized(this) { data.put("progress", percent) }; lastPercent = percent }
                    }
                    output.fd.sync()
                }
            }
            phase("verifying")
            ApkValidation.verify(context, part, release)
            check(part.renameTo(apk)) { "apk_rename" }
            phase("ready")
            AppLog.event("update_verified")
        } finally { part.delete() }
    }

    @Synchronized fun release(): Release = Release.read(data.getJSONObject("release"))
    @Synchronized fun phase(value: String, error: String? = null) {
        data.put("phase", value)
        data.remove("error")
        if (error != null) data.put("error", error)
        persist()
    }
    @Synchronized private fun persist() { ConfigurationBackup.atomic(stateFile, data.toString().toByteArray()) }

    fun <T> exclusive(action: () -> T): T {
        check(busy.compareAndSet(false, true)) { "update_busy" }
        return try {
            check(status().optString("phase") !in listOf("installing", "awaiting_confirmation")) { "update_busy" }
            action()
        } finally { busy.set(false) }
    }
    @Synchronized private fun submit(action: () -> Unit) {
        check(data.optString("phase") !in listOf("installing", "awaiting_confirmation")) { "update_busy" }
        check(busy.compareAndSet(false, true)) { "update_busy" }
        worker.execute {
            try {
                action()
            }
            catch (error: Exception) {
                val code = error.message?.takeIf { Regex("[a-z0-9_]{1,60}").matches(it) } ?: "update_failed"
                phase("error", code)
                AppLog.event("update_error", code)
            } finally { busy.set(false) }
        }
    }
    companion object {
        // Only the application context is retained by get().
        @android.annotation.SuppressLint("StaticFieldLeak")
        @Volatile private var instance: UpdateManager? = null
        fun get(context: Context): UpdateManager = instance ?: synchronized(this) {
            instance ?: UpdateManager(context.applicationContext).also { instance = it }
        }
    }
}
