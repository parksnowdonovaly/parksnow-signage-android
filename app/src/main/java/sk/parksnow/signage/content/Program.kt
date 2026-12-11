package sk.parksnow.signage.content

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject

internal data class MediaSettings(
    val title: String = "",
    val enabled: Boolean = true,
    val from: LocalDate? = null,
    val until: LocalDate? = null,
    val seconds: Int? = null,
    val days: Set<Int> = (1..7).toSet(),
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val order: Int = 10000,
) {
    fun permits(now: ZonedDateTime): Boolean = enabled && if (start != null && end != null)
        Schedule(days, start, end, from, until).matches(now)
        else now.dayOfWeek.value in days && within(now.toLocalDate(), from, until)
    fun permits(day: LocalDate) = enabled && within(day, from, until)

    fun json() = JSONObject().put("title", title).put("enabled", enabled)
        .put("from", from?.toString().orEmpty()).put("until", until?.toString().orEmpty())
        .put("seconds", seconds ?: JSONObject.NULL).put("days", JSONArray(days.sorted()))
        .put("start", start?.toString().orEmpty()).put("end", end?.toString().orEmpty()).put("order", order)

    companion object {
        fun read(json: JSONObject): MediaSettings {
            val from = json.date("from")
            val until = json.date("until")
            require(from == null || until == null || !until.isBefore(from))
            val seconds = if (!json.has("seconds") || json.isNull("seconds")) null else json.integer("seconds").also { require(it in 1..300) }.toInt()
            val timetable = if (json.has("days")) json.getJSONArray("days") else JSONArray((1..7).toList())
            require(timetable.length() in 1..7)
            val days = (0 until timetable.length()).map { integer(timetable.get(it)).also { n -> require(n in 1..7) }.toInt() }.toSet()
            val start = json.optString("start").takeIf { it.isNotEmpty() }?.let { json.time("start") }
            val end = json.optString("end").takeIf { it.isNotEmpty() }?.let { json.time("end") }
            require((start == null) == (end == null) && (start == null || start != end))
            val order = if (json.has("order")) json.integer("order").also { require(it in 0..10000) }.toInt() else 10000
            return MediaSettings(json.title(), (json.get("enabled") as? Boolean ?: throw IllegalArgumentException("Invalid enabled field")), from, until, seconds, days, start, end, order)
        }
    }
}

internal data class Schedule(
    val days: Set<Int>,
    val start: LocalTime,
    val end: LocalTime,
    val from: LocalDate?,
    val until: LocalDate?,
) {
    fun matches(now: ZonedDateTime): Boolean {
        val time = now.toLocalTime()
        val date = now.toLocalDate()
        val startedOn = if (end > start) {
            if (time < start || time >= end) return false
            date
        } else {
            if (time >= start) date else if (time < end) date.minusDays(1) else return false
        }
        return startedOn.dayOfWeek.value in days && within(startedOn, from, until)
    }

}

internal data class Program(val revision: Long = 0) {
    fun json() = JSONObject().put("revision", revision)
    companion object {
        fun read(json: JSONObject) = Program(json.integer("revision").also { require(it >= 0 && it < Long.MAX_VALUE - 1) })
    }
}

private fun within(date: LocalDate, from: LocalDate?, until: LocalDate?) =
    (from == null || !date.isBefore(from)) && (until == null || !date.isAfter(until))

internal fun JSONObject.title(): String =
    string("title").trim().also { require(it.length in 1..160 && it.none(Char::isISOControl)) }

private fun JSONObject.date(key: String) = string(key).takeIf { it.isNotEmpty() }?.let {
    require(it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
    LocalDate.parse(it)
}

private fun JSONObject.time(key: String) = string(key).let {
    require(it.matches(Regex("[0-9]{2}:[0-9]{2}")))
    LocalTime.parse(it)
}

private fun JSONObject.string(key: String) = get(key) as? String
    ?: throw IllegalArgumentException("Expected a text value")

private fun JSONObject.integer(key: String) = integer(get(key))

private fun integer(value: Any): Long = when (value) {
    is Int -> value.toLong()
    is Long -> value
    else -> throw IllegalArgumentException("Expected an integer")
}
