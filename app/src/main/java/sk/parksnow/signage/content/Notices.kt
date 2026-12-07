package sk.parksnow.signage.content

import android.content.Context
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal data class Notice(
    val id: String, val title: String, val titleEn: String, val text: String, val textEn: String,
    val category: String, val mode: String, val seconds: Int, val every: Int, val enabled: Boolean,
    val starts: Long?, val ends: Long?,
) {
    fun active(now: Long) = enabled && (starts == null || starts <= now) && (ends == null || now < ends)

    fun json() = JSONObject().put("id", id).put("title", title).put("titleEn", titleEn)
        .put("text", text).put("textEn", textEn).put("category", category).put("mode", mode)
        .put("seconds", seconds).put("every", every).put("enabled", enabled)
        .put("starts", starts?.let { Instant.ofEpochMilli(it).toString() }.orEmpty())
        .put("ends", ends?.let { Instant.ofEpochMilli(it).toString() }.orEmpty())

    companion object {
        val categories = listOf("urgent", "operation", "info")
        fun parse(input: JSONObject, id: String): Notice {
            fun string(key: String, limit: Int) = (input.get(key) as? String ?: throw IllegalArgumentException())
                .trim().also { require(it.length <= limit) }
            fun integer(key: String, range: IntRange) =
                (input.get(key) as? Int ?: throw IllegalArgumentException()).also { require(it in range) }
            fun instant(key: String) = string(key, 40).takeIf(String::isNotEmpty)?.let { Instant.parse(it).toEpochMilli() }
            val starts = instant("starts")
            val ends = instant("ends")
            require(starts == null || ends == null || starts < ends)
            val titleEn = string("titleEn", 80)
            val textEn = string("textEn", 320)
            require(titleEn.isNotEmpty() || textEn.isEmpty())
            return Notice(id, string("title", 80).also { require(it.isNotBlank()) }, titleEn,
                string("text", 320), textEn, string("category", 12).also { require(it in categories) },
                string("mode", 12).also { require(it in listOf("exclusive", "interleave")) },
                integer("seconds", 5..300), integer("every", 1..100),
                input.get("enabled") as? Boolean ?: throw IllegalArgumentException(), starts, ends)
        }
    }
}

internal class Notices(context: Context) {
    private val preferences = context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE)

    fun all(): List<Notice> = synchronized(lock) {
        val rows = JSONArray(preferences.getString("items", "[]"))
        List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            Notice.parse(row, row.getString("id"))
        }
    }

    fun save(body: JSONObject, id: String?): Notice = synchronized(lock) {
        val rows = all()
        if (id != null && rows.none { it.id == id }) throw NoSuchElementException()
        require(id != null || rows.size < 100)
        val notice = Notice.parse(body, id ?: UUID.randomUUID().toString())
        write(if (id == null) rows + notice else rows.map { if (it.id == id) notice else it })
        notice
    }

    fun delete(id: String) = synchronized(lock) {
        val rows = all()
        val left = rows.filterNot { it.id == id }
        if (left.size == rows.size) throw NoSuchElementException()
        write(left)
    }

    private fun write(rows: List<Notice>) {
        if (!preferences.edit().putString("items", JSONArray(rows.map { it.json() }).toString()).commit()) {
            throw java.io.IOException("Could not save announcements")
        }
    }

    private companion object { val lock = sk.parksnow.signage.maintenance.ConfigurationLock.monitor }
}
