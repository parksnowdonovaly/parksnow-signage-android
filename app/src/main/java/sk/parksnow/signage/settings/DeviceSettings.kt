package sk.parksnow.signage.settings

import android.content.Context
import org.json.JSONObject
import sk.parksnow.signage.maintenance.ConfigurationLock
import sk.parksnow.signage.media.LocalMediaStore
import java.io.IOException

internal class DeviceSettings(private val context: Context) {
    private val preferences = context.getSharedPreferences("device-settings", Context.MODE_PRIVATE)
    val name get() = preferences.getString("name", "ParkSnow Signage") ?: "ParkSnow Signage"
    val mediaLimitBytes get() = preferences.getInt("mediaLimitMiB", 16384).toLong() * MIB
    val reserveBytes get() = preferences.getInt("reserveMiB", 2048).toLong() * MIB
    val muted get() = preferences.getBoolean("muted", false)
    val clockEnabled get() = preferences.getBoolean("clockEnabled", false)
    val clockSeconds get() = preferences.getInt("clockSeconds", 10)
    val clockEvery get() = preferences.getInt("clockEvery", 3)
    fun json(): JSONObject = synchronized(ConfigurationLock.monitor) {
        JSONObject().put("name", name).put("mediaLimitMiB", (mediaLimitBytes / MIB).toInt())
            .put("reserveMiB", (reserveBytes / MIB).toInt()).put("muted", muted)
            .put("clockEnabled", clockEnabled).put("clockSeconds", clockSeconds).put("clockEvery", clockEvery)
            .put("port", context.getSharedPreferences("local-server", 0).getInt("port", 8090))
            .put("boot", context.getSharedPreferences("startup", 0).getBoolean("boot", true))
            .put("imageSeconds", context.getSharedPreferences("offline-player", 0).getInt("image-seconds", 8))
    }
    fun save(data: JSONObject): JSONObject = synchronized(ConfigurationLock.monitor) {
        validate(data)
        val used = LocalMediaStore(context).listNow().sumOf { it.file.length() }
        check(data.getInt("mediaLimitMiB").toLong() * MIB >= used) { "limit_below_usage" }
        if (!preferences.edit().putString("name", data.getString("name").trim())
                .putInt("mediaLimitMiB", data.getInt("mediaLimitMiB"))
                .putInt("reserveMiB", data.getInt("reserveMiB"))
                .putBoolean("clockEnabled", data.optBoolean("clockEnabled", false))
                .putInt("clockSeconds", data.optInt("clockSeconds", 10)).putInt("clockEvery", data.optInt("clockEvery", 3))
                .putBoolean("muted", data.getBoolean("muted")).commit()) throw IOException()
        if (!context.getSharedPreferences("local-server", 0).edit().putInt("port", data.getInt("port")).commit() ||
            !context.getSharedPreferences("startup", 0).edit().putBoolean("boot", data.getBoolean("boot")).commit() ||
            !context.getSharedPreferences("offline-player", 0).edit().putInt("image-seconds", data.getInt("imageSeconds")).commit()) throw IOException()
        json()
    }
    companion object {
        const val MIB = 1024L * 1024
        fun validate(data: JSONObject) {
            require(data.get("name") is String)
            require(data.getString("name").trim().let { it.length in 1..80 && it.none(Char::isISOControl) })
            for (key in listOf("mediaLimitMiB", "reserveMiB", "port", "imageSeconds")) require(data.get(key) is Int)
            require(data.get("boot") is Boolean && data.get("muted") is Boolean)
            require(data.getInt("mediaLimitMiB") in 256..262144)
            require(data.getInt("reserveMiB") in 512..65536)
            require(data.getInt("port") in 1024..65535)
            require(data.getInt("imageSeconds") in 1..300)
            if (data.has("clockEnabled")) require(data.get("clockEnabled") is Boolean)
            if (data.has("clockSeconds")) require(data.get("clockSeconds") is Int && data.getInt("clockSeconds") in 5..300)
            if (data.has("clockEvery")) require(data.get("clockEvery") is Int && data.getInt("clockEvery") in 1..100)
        }
    }
}
