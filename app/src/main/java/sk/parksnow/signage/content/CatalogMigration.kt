package sk.parksnow.signage.content

import org.json.JSONObject

/** One-way import of old catalogs. Legacy rules are archived, never executed. */
internal object CatalogMigration {
    fun migrate(content: JSONObject, storedIds: List<String>): JSONObject {
        val program = content.getJSONObject("program")
        if (!program.has("playlists")) return content
        val revision = Program.read(program).revision
        val lists = program.getJSONArray("playlists")
        require(lists.length() <= 100)
        val media = content.getJSONObject("media")
        if (lists.length() > 0) {
            content.put("legacyProgram", JSONObject(program.toString()))
            val scheduled = program.getJSONArray("schedules").length() > 0
            val fallback = program.getString("defaultPlaylistId")
            val order = linkedMapOf<String, Int>()
            repeat(lists.length()) { index ->
                val list = lists.getJSONObject(index)
                val items = list.getJSONArray("items")
                require(items.length() <= 500)
                repeat(items.length()) { position ->
                    val item = items.getJSONObject(position)
                    val id = item.getString("mediaId")
                    val seconds = item.getInt("seconds")
                    require(seconds in 1..300)
                    if (list.getString("id") == fallback) order[id] = seconds
                }
            }
            val ids = (order.keys + media.keys().asSequence().toList() + storedIds).distinct()
            require(ids.size <= 10000)
            ids.forEachIndexed { index, id ->
                val old = media.optJSONObject(id)?.let(MediaSettings::read) ?: MediaSettings(title = id)
                // Multiple legacy schedules cannot be flattened without changing their meaning.
                // Keep the content, but require explicit reactivation/review in that case.
                media.put(id, old.copy(enabled = old.enabled && id in order && !scheduled,
                    seconds = order[id] ?: old.seconds, order = index).json())
            }
        }
        content.put("program", Program(revision + 1).json())
        return content
    }
}
