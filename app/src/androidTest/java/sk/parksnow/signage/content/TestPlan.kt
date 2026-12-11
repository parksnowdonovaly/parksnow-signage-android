package sk.parksnow.signage.content

import org.json.JSONArray
import org.json.JSONObject

/** Use the same direct-media operations as the administration. */
internal fun ContentRepository.setTestPlan(items: List<Pair<String, Int>>) {
    val rows = media()
    val ids = (0 until rows.length()).map { rows.getJSONObject(it).getString("id") }
    repeat(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        val id = row.getString("id")
        val selected = items.firstOrNull { it.first == id }
        setMedia(id, MediaSettings.read(row).copy(enabled = selected != null, seconds = selected?.second))
    }
    order(JSONObject().put("revision", program().getLong("revision"))
        .put("ids", JSONArray(items.map { it.first } + ids.filter { id -> items.none { it.first == id } })))
}
