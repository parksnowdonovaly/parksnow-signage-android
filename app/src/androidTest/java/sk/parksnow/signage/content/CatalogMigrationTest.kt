package sk.parksnow.signage.content

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class CatalogMigrationTest {
    private val first = "clock-00000000-0000-0000-0000-000000000001"
    private val second = "clock-00000000-0000-0000-0000-000000000002"
    private val unused = "clock-00000000-0000-0000-0000-000000000003"
    private fun legacy(scheduled: Boolean = false): JSONObject {
        val items = JSONArray().put(JSONObject().put("mediaId", second).put("seconds", 12))
            .put(JSONObject().put("mediaId", first).put("seconds", 6))
        val list = JSONObject().put("id", "old").put("title", "Old playlist").put("items", items)
        val rules = JSONArray()
        if (scheduled) rules.put(JSONObject().put("playlistId", "old").put("days", JSONArray(listOf(5)))
            .put("start", "08:00").put("end", "12:00").put("from", "").put("until", ""))
        return JSONObject().put("program", JSONObject().put("revision", 4).put("defaultPlaylistId", "old")
            .put("playlists", JSONArray().put(list)).put("schedules", rules))
            .put("media", JSONObject().put(first, MediaSettings(title = "First").json())
                .put(second, MediaSettings(title = "Second").json()).put(unused, MediaSettings(title = "Unused").json()))
    }

    @Test fun convertsFallbackOrderAndDurationsWithoutEnablingUnusedMedia() {
        val original = legacy()
        val oldPlan = original.getJSONObject("program").toString()
        val next = CatalogMigration.migrate(original, emptyList())
        assertEquals(oldPlan, next.getJSONObject("legacyProgram").toString())
        assertEquals(5, next.getJSONObject("program").getInt("revision"))
        val media = next.getJSONObject("media")
        assertEquals(0, media.getJSONObject(second).getInt("order"))
        assertEquals(12, media.getJSONObject(second).getInt("seconds"))
        assertEquals(6, media.getJSONObject(first).getInt("seconds"))
        assertTrue(media.getJSONObject(first).getBoolean("enabled"))
        assertFalse(media.getJSONObject(unused).getBoolean("enabled"))
        val stable = next.toString()
        assertEquals(stable, CatalogMigration.migrate(next, emptyList()).toString())
    }

    @Test fun doesNotBroadenLegacyScheduledAdvertisingWindows() {
        val next = CatalogMigration.migrate(legacy(true), emptyList())
        val media = next.getJSONObject("media")
        media.keys().forEach { assertFalse(media.getJSONObject(it).getBoolean("enabled")) }
        assertEquals(1, next.getJSONObject("legacyProgram").getJSONArray("schedules").length())
    }

    @Test fun repositoryPersistsMigrationAndAllowsOrderingAndDeletingPreviouslyReferencedItems() = runBlocking {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(target.cacheDir, "migration-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = directory }
        val file = File(directory, "program.json")
        try {
            file.writeText(legacy().toString())
            val repository = ContentRepository(context)
            val now = ZonedDateTime.parse("2026-12-11T10:00:00+01:00[Europe/Bratislava]")
            assertEquals(listOf(second, first), repository.playback(now, 8).map { it.media.file.name })
            assertFalse(JSONObject(file.readText()).getJSONObject("program").has("playlists"))
            repository.order(JSONObject().put("revision", repository.program().getLong("revision"))
                .put("ids", JSONArray(listOf(first, second, unused))))
            repository.deleteMedia(second)
            val loaded = ContentRepository(context)
            assertEquals(listOf(first), loaded.playback(now, 8).map { it.media.file.name })
            assertTrue(JSONObject(file.readText()).has("legacyProgram"))
        } finally { directory.deleteRecursively() }
    }
}
