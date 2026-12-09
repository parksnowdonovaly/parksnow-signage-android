package sk.parksnow.signage.content

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.DateTimeException
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import sk.parksnow.signage.media.LocalMedia
import sk.parksnow.signage.media.LocalMediaStore

internal data class PlaybackEntry(val media: LocalMedia, val seconds: Int)
internal class ScheduleForbidden : IllegalStateException()
internal class ProgramConflict : IllegalStateException()
internal class MediaInUse : IllegalStateException()

internal class ContentRepository(context: Context) {
    private val catalog = AtomicFile(File(context.noBackupFilesDir, "program.json"))
    private val storage = LocalMediaStore(context)
    private val details = sk.parksnow.signage.media.MediaDetails(context)
    init {
        synchronized(catalogLock) {
            val legacy = context.getSharedPreferences("device-settings", 0)
            if (legacy.getBoolean("clockEnabled", false)) {
                val state = read()
                val id = "clock-00000000-0000-0000-0000-000000000001"
                if (id !in state.media) write(append(state, id, MediaSettings(
                    title = "Hodiny · Donovaly", seconds = legacy.getInt("clockSeconds", 10).coerceIn(1, 300))))
                legacy.edit().putBoolean("clockEnabled", false).commit()
            }
        }
    }

    suspend fun playback(now: ZonedDateTime, legacySeconds: Int): List<PlaybackEntry> = withContext(Dispatchers.IO) {
        val state = snapshot()
        val files = entries(state).associateBy { it.file.name }
        val active = state.program.active(now)
        val items = when {
            active != null -> active.items
            state.program.playlists.isEmpty() -> files.keys.sortedBy { state.media[it]?.order ?: 10000 }.map { PlaylistItem(it, state.media[it]?.seconds ?: legacySeconds) }
            else -> emptyList()
        }
        items.mapNotNull { item ->
            val file = files[item.mediaId] ?: return@mapNotNull null
            val settings = state.media[item.mediaId] ?: MediaSettings()
            if (settings.permits(now)) PlaybackEntry(file, item.seconds) else null
        }
    }

    fun currentTitle(id: String?): String? = id?.let { snapshot().media[it]?.title ?: it }

    fun order(input: JSONObject): JSONObject = synchronized(catalogLock) {
        val state = read()
        if (input.getLong("revision") != state.program.revision) throw ProgramConflict()
        // Existing legacy schedules are retained; direct plans use the ordered media catalog.
        require(state.program.playlists.isEmpty()) { "legacy_program" }
        val rows = input.getJSONArray("ids")
        require(rows.length() <= 10000)
        val ids = (0 until rows.length()).map { rows.getString(it) }
        require(ids.toSet().size == ids.size && ids.toSet() == entries(state).map { it.file.name }.toSet())
        val settings = state.media.toMutableMap()
        ids.forEachIndexed { index, id ->
            settings[id] = (settings[id] ?: MediaSettings(title = id)).copy(order = index)
        }
        write(state.copy(program = state.program.copy(revision = state.program.revision + 1), media = settings))
        program()
    }

    fun program(): JSONObject = snapshot().program.json()

    fun media(): JSONArray = synchronized(catalogLock) {
        val state = read()
        val settings = state.media
        JSONArray(entries(state).sortedBy { settings[it.file.name]?.order ?: 10000 }.map { entry -> mediaJson(entry, settings[entry.file.name]) })
    }

    fun file(id: String): LocalMedia = synchronized(catalogLock) {
        entries(read()).firstOrNull { it.file.name == id } ?: throw FileNotFoundException()
    }

    private fun entries(state: State): List<LocalMedia> = storage.listNow() + state.media.keys
        .filter { CLOCK_ID.matches(it) }.map { LocalMedia(File(it), CLOCK_MIME) }

    fun addClock(input: JSONObject): JSONObject = synchronized(catalogLock) {
        val seconds = input.get("seconds") as? Int ?: throw IllegalArgumentException()
        require(seconds in 1..300)
        val state = read()
        require(state.media.keys.count { CLOCK_ID.matches(it) } < 100)
        val id = "clock-" + java.util.UUID.randomUUID()
        val settings = MediaSettings(title = input.title(), seconds = seconds)
        val next = append(state, id, settings)
        write(next)
        mediaJson(LocalMedia(File(id), CLOCK_MIME), next.media[id])
    }

    fun saveProgram(input: JSONObject, canEditSchedule: Boolean): JSONObject = synchronized(catalogLock) {
        val state = read()
        val proposed = Program.read(input)
        if (proposed.revision != state.program.revision) throw ProgramConflict()
        if (!canEditSchedule && proposed.schedules != state.program.schedules) throw ScheduleForbidden()
        val known = entries(state).mapTo(hashSetOf()) { it.file.name }
        require(proposed.playlists.all { playlist -> playlist.items.all { it.mediaId in known } })
        val next = proposed.copy(revision = state.program.revision + 1)
        write(state.copy(program = next))
        next.json()
    }

    fun setMedia(id: String, settings: MediaSettings): JSONObject = synchronized(catalogLock) {
        val entry = file(id)
        val state = read()
        val next = if (id in state.media) state.copy(media = state.media +
            (id to settings.copy(order = state.media.getValue(id).order))) else append(state, id, settings)
        write(next)
        mediaJson(entry, next.media[id])
    }

    // Normalize existing positions when appending, so a later upload also follows virtual items.
    private fun append(state: State, id: String, settings: MediaSettings): State {
        val ordered = entries(state).filter { it.file.name != id }
            .sortedBy { state.media[it.file.name]?.order ?: 10000 }
        val next = state.media.toMutableMap()
        ordered.forEachIndexed { index, entry ->
            val key = entry.file.name
            next[key] = (next[key] ?: MediaSettings(title = key)).copy(order = index)
        }
        require(ordered.size < 10000)
        next[id] = settings.copy(order = ordered.size)
        return state.copy(media = next)
    }

    fun deleteMedia(id: String) = synchronized(catalogLock) {
        val entry = file(id)
        val state = read()
        if (state.program.playlists.any { playlist -> playlist.items.any { it.mediaId == id } }) {
            throw MediaInUse()
        }
        if (entry.isClock) {
            write(state.copy(media = state.media - id))
            return@synchronized
        }
        if (!entry.file.delete()) throw IOException("Could not delete media")
        // File presence is authoritative. Stale metadata is ignored even if cleanup fails.
        try {
            write(state.copy(media = state.media - id))
        } catch (error: IOException) {
            Log.w("ParkSnowContent", "Could not discard metadata for removed media", error)
        }
    }

    private fun mediaJson(entry: LocalMedia, settings: MediaSettings?): JSONObject {
        val id = entry.file.name
        val shown = settings ?: MediaSettings()
        return shown.json().put("title", shown.title.ifEmpty { id })
            .put("id", id).put("mimeType", entry.mimeType).put("kind", if (entry.isClock) "clock" else "file")
            .put("bytes", if (entry.isClock) 0 else entry.file.length())
            .put("details", if (entry.isClock) JSONObject() else details.read(entry))
    }

    private data class State(val program: Program = Program(), val media: Map<String, MediaSettings> = emptyMap())

    private fun snapshot() = synchronized(catalogLock) { read() }

    private fun read(): State {
        val raw = try {
            catalog.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: FileNotFoundException) {
            return State()
        }
        return try {
            val data = JSONObject(raw)
            val settings = data.getJSONObject("media")
            State(Program.read(data.getJSONObject("program")), settings.keys().asSequence().associateWith {
                MediaSettings.read(settings.getJSONObject(it))
            })
        } catch (error: JSONException) {
            throw IOException("Invalid media catalog", error)
        } catch (error: IllegalArgumentException) {
            throw IOException("Invalid media catalog", error)
        } catch (error: DateTimeException) {
            throw IOException("Invalid catalog dates", error)
        }
    }

    private fun write(state: State) {
        val settings = JSONObject()
        state.media.forEach { (id, value) -> settings.put(id, value.json()) }
        val bytes = JSONObject().put("program", state.program.json()).put("media", settings)
            .toString().toByteArray(Charsets.UTF_8)
        val stream = catalog.startWrite()
        try {
            stream.write(bytes)
            catalog.finishWrite(stream)
        } catch (error: IOException) {
            catalog.failWrite(stream)
            throw error
        }
    }

    companion object {
        const val CLOCK_MIME = "application/x-parksnow-clock"
        val CLOCK_ID = Regex("clock-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        private val catalogLock = sk.parksnow.signage.maintenance.ConfigurationLock.monitor
    }
}
