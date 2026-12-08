package sk.parksnow.signage.display

import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.Duration
import sk.parksnow.signage.content.Schedule
import sk.parksnow.signage.maintenance.ConfigurationLock

internal class RotationSettings(private val context: Context) {
    private val preferences = context.getSharedPreferences("rotation", 0)
    fun configuration(): JSONObject = synchronized(ConfigurationLock.monitor) {
        JSONObject(preferences.getString("config", DEFAULT)).put("enabled", false)
    }
    fun save(data: JSONObject): JSONObject = synchronized(ConfigurationLock.monitor) {
        require(data.get("enabled") is Boolean)
        check(!data.getBoolean("enabled")) { "switching_not_verified" }
        validate(data)
        check(preferences.edit().putString("config", data.toString()).commit()) { "settings_write_failed" }
        state()
    }
    fun state(now: ZonedDateTime = ZonedDateTime.now()): JSONObject {
        val data = configuration()
        val plan = TimeSharePlan(data.getInt("parksnowPercent"), data.getInt("cycleMinutes"))
        val days = data.getJSONArray("days")
        val schedule = Schedule("", (0 until days.length()).map { days.getInt(it) }.toSet(),
            LocalTime.parse(data.getString("start")), LocalTime.parse(data.getString("end")), null, null)
        val active = schedule.matches(now)
        var date = now.toLocalDate()
        if (schedule.end < schedule.start && now.toLocalTime() < schedule.end) date = date.minusDays(1)
        val anchor = date.atTime(schedule.start).atZone(now.zone)
        val elapsed = Duration.between(anchor.toInstant(), now.toInstant()).toMillis().coerceAtLeast(0)
        return data.put("switchingVerified", false).put("blockedReason", "switching_not_verified")
            .put("mode", "manual").put("timeZone", now.zone.id)
            .put("plannedParkSnowSeconds", plan.parksnowMs / 1000).put("plannedQexSeconds", plan.qexMs / 1000)
            .put("plannedNow", if (active) plan.slot(elapsed) else "outside_schedule")
            .put("plannedRemainingSeconds", if (active) plan.remainingMs(elapsed) / 1000 else 0)
            .put("qexObservedSeconds", JSONObject.NULL)
    }
    companion object {
        const val DEFAULT = """{"enabled":false,"parksnowPercent":70,"cycleMinutes":30,"days":[1,2,3,4,5,6,7],"start":"08:00","end":"22:00"}"""
        fun validate(data: JSONObject) {
            require(data.keys().asSequence().toSet() == setOf("enabled", "parksnowPercent", "cycleMinutes", "days", "start", "end"))
            require(data.get("enabled") is Boolean && !data.getBoolean("enabled"))
            require(data.get("parksnowPercent") is Int && data.get("cycleMinutes") is Int)
            TimeSharePlan(data.getInt("parksnowPercent"), data.getInt("cycleMinutes"))
            val days = data.getJSONArray("days")
            require(days.length() in 1..7)
            repeat(days.length()) { require(days.get(it) is Int && days.getInt(it) in 1..7) }
            for (key in listOf("start", "end")) require(Regex("[0-9]{2}:[0-9]{2}").matches(data.getString(key)))
            require(LocalTime.parse(data.getString("start")) != LocalTime.parse(data.getString("end")))
        }
    }
}
