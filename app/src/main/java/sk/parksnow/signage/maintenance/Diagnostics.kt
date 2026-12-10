package sk.parksnow.signage.maintenance

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Only structured event names and codes; never request bodies, passwords, tokens or exception messages. */
internal object AppLog {
    private var directory: File? = null
    private val executor = ThreadPoolExecutor(1, 1, 15, TimeUnit.SECONDS, ArrayBlockingQueue(128),
        ThreadPoolExecutor.DiscardPolicy()).apply { allowCoreThreadTimeOut(true) }
    private val lock = Any()
    fun initialize(context: Context) { directory = File(context.noBackupFilesDir, "logs").apply { mkdirs() } }
    fun event(event: String, code: String = "") {
        val line = JSONObject().put("at", System.currentTimeMillis()).put("event", event.take(80))
            .put("code", code.take(100)).toString() + "\n"
        executor.execute {
            synchronized(lock) {
                try {
                    val dir = directory ?: return@synchronized
                    val current = File(dir, "events-0.jsonl")
                    if (current.length() + line.toByteArray().size > 256 * 1024) {
                        File(dir, "events-3.jsonl").delete()
                        for (i in 2 downTo 0) File(dir, "events-$i.jsonl").renameTo(File(dir, "events-${i + 1}.jsonl"))
                    }
                    if (current.length() + line.toByteArray().size <= 256 * 1024 && dir.usableSpace > 32L * 1024 * 1024) current.appendText(line)
                } catch (_: Exception) { /* Diagnostics must not interrupt playback. */ }
            }
        }
    }
    fun entries(): JSONArray = synchronized(lock) {
        val result = JSONArray()
        directory?.let { dir ->
            for (i in 3 downTo 0) {
                val file = File(dir, "events-$i.jsonl")
                if (file.isFile) file.bufferedReader().useLines { lines -> lines.forEach {
                    try { result.put(JSONObject(it)) } catch (_: Exception) { }
                } }
            }
        }
        result
    }
}

internal object PlaybackTelemetry {
    @Volatile var visible = false
    @Volatile var mediaId: String? = null
    @Volatile var lastError: String? = null
    @Volatile var playing = false
    @Volatile var positionMs = 0L
    @Volatile var kind = "idle"
    fun json() = JSONObject().put("visible", visible).put("playing", playing && visible)
        .put("mediaId", mediaId ?: JSONObject.NULL).put("positionMs", positionMs).put("kind", kind)
        .put("lastError", lastError ?: JSONObject.NULL)
        .put("renderingActive", playing).put("presentationMode", if (sk.parksnow.signage.player.OverlayPlayback.active.value) "overlay" else "activity")
}

internal class Diagnostics(private val context: Context) {
    fun snapshot(includeLogs: Boolean = false): JSONObject {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(0)?.mode
        val runtime = Runtime.getRuntime()
        val pss = context.getSystemService(ActivityManager::class.java).getProcessMemoryInfo(intArrayOf(android.os.Process.myPid())).firstOrNull()?.totalPss ?: 0
        val data = JSONObject().put("schema", 1).put("generatedAt", System.currentTimeMillis())
            .put("version", context.packageManager.getPackageInfo(context.packageName, 0).versionName)
            .put("model", "${Build.MANUFACTURER} ${Build.MODEL}").put("android", Build.VERSION.RELEASE)
            .put("timeZone", java.time.ZoneId.systemDefault().id)
            .put("sdk", Build.VERSION.SDK_INT).put("deviceUptimeSeconds", SystemClock.elapsedRealtime() / 1000)
            .put("storageFreeBytes", context.noBackupFilesDir.usableSpace).put("storageTotalBytes", context.noBackupFilesDir.totalSpace)
            .put("ramFreeBytes", memory.availMem).put("ramTotalBytes", memory.totalMem)
            .put("appHeapBytes", runtime.totalMemory() - runtime.freeMemory()).put("appPssBytes", pss.toLong() * 1024)
            .put("resolution", display?.let { "${it.physicalWidth} × ${it.physicalHeight}" } ?: "unknown")
            .put("addresses", JSONArray(NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>().map { it.hostAddress }))
            .put("playbackVisible", PlaybackTelemetry.visible)
            .put("currentMediaId", PlaybackTelemetry.mediaId ?: JSONObject.NULL)
            .put("lastPlaybackError", PlaybackTelemetry.lastError ?: JSONObject.NULL)
            .put("qexVisibility", "unknown")
            .put("playbackHealth", PlaybackHealth.snapshot())
        if (includeLogs) data.put("events", AppLog.entries()).put("health", DeviceHealth(context).snapshot())
        return data
    }
}
