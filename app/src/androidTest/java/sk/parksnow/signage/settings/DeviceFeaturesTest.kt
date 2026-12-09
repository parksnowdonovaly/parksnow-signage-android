package sk.parksnow.signage.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import sk.parksnow.signage.auth.*
import sk.parksnow.signage.content.*
import sk.parksnow.signage.media.*
import sk.parksnow.signage.maintenance.ConfigurationBackup
import sk.parksnow.signage.server.*

@RunWith(AndroidJUnit4::class)
class DeviceFeaturesTest {
    private fun isolated(action: (Context) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val prefix = "device-test-${System.nanoTime()}-"
        val folder = File(target.cacheDir, prefix).apply { mkdirs() }
        val names = mutableSetOf<String>()
        val context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir() = folder
            override fun getCacheDir() = File(folder, "cache").apply { mkdirs() }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names += prefix + name
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        try { action(context) } finally { names.forEach { target.deleteSharedPreferences(it) }; folder.deleteRecursively() }
    }
    @Test fun settingsAreAdminOnlyAndValidateBeforeWriting() = isolated { context ->
        val server = LocalApiServer(0, { request -> when (request.headers["authorization"]) {
            "admin" -> Account("test-admin", Role.ADMIN)
            "editor" -> Account("test-editor", Role.EDITOR)
            else -> null
        } }, device = DeviceApi(context)) { "{}" }
        fun request(path: String, method: String = "GET", token: String = "admin", body: JSONObject? = null): Pair<Int, String> {
            val bytes = body?.toString()?.toByteArray() ?: ByteArray(0)
            return java.net.Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 10000
                val headers = "$method /api/v1/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nAuthorization: $token\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(headers.toByteArray() + bytes)
                val result = socket.getInputStream().bufferedReader().readText()
                result.substringBefore("\r\n").split(" ")[1].toInt() to result.substringAfter("\r\n\r\n")
            }
        }
        try {
            server.start(5000, true)
            assertEquals(401, request("settings", token = "none").first)
            assertEquals(403, request("settings", token = "editor").first)
            val settings = DeviceSettings(context)
            val original = settings.json()
            assertEquals(400, request("settings", "PUT", body = JSONObject(original.toString()).put("port", 80)).first)
            assertEquals(original.toString(), settings.json().toString())
            assertEquals(400, request("settings", "PUT", body = JSONObject(original.toString()).put("reserveMiB", 0)).first)
            assertEquals(400, request("settings", "PUT", body = JSONObject(original.toString()).put("boot", "true")).first)
            assertEquals(405, request("settings", "DELETE").first)
            assertEquals(403, request("rotation", token = "editor").first)
            val rotation = JSONObject(sk.parksnow.signage.display.RotationSettings.DEFAULT)
            assertEquals(409, request("rotation", "PUT", body = JSONObject(rotation.toString()).put("enabled", true)).first)
            assertEquals(400, request("rotation", "PUT", body = JSONObject(rotation.toString()).put("parksnowPercent", 101)).first)
            assertEquals(200, request("rotation", "PUT", body = rotation).first)
            val plan = JSONObject(request("rotation").second)
            assertFalse(plan.getBoolean("enabled")); assertFalse(plan.getBoolean("switchingVerified"))
            assertEquals(1260, plan.getInt("plannedParkSnowSeconds")); assertTrue(plan.isNull("qexObservedSeconds"))
            val changed = JSONObject(original.toString()).put("name", "Yeti Bar").put("muted", true).put("imageSeconds", 12)
            assertEquals(200, request("settings", "PUT", body = changed).first)
            assertEquals("Yeti Bar", settings.name)
            assertTrue(settings.muted)
            assertEquals(12, context.getSharedPreferences("offline-player", 0).getInt("image-seconds", 0))
            assertEquals(200, request("player", token = "editor").first)
            assertEquals(409, request("player", "POST", token = "editor", body = JSONObject().put("command", "next")).first)
            assertEquals(400, request("player", "POST", body = JSONObject().put("command", "shell")).first)
        } finally { server.stop() }
    }
    @Test fun directOrderMetadataAndSchedulesSurviveRepositoryReload() = isolated { context -> runBlocking {
        val store = LocalMediaStore(context)
        val source = InstrumentationRegistry.getInstrumentation().context.assets.open("loop.mp4").use { it.readBytes() }
        val first = store.importUpload(source.inputStream(), source.size.toLong())
        val second = store.importUpload(source.inputStream(), source.size.toLong())
        val repository = ContentRepository(context)
        repository.setMedia(first.file.name, MediaSettings("First"))
        repository.setMedia(second.file.name, MediaSettings("Second"))
        val details = repository.media().getJSONObject(0).getJSONObject("details")
        assertTrue(details.getLong("durationMs") > 0)
        assertTrue(details.getInt("width") > 0)
        val order = JSONObject().put("revision", 0).put("ids", JSONArray(listOf(second.file.name, first.file.name)))
        repository.order(order)
        assertEquals(second.file.name, ContentRepository(context).media().getJSONObject(0).getString("id"))
        assertEquals(second.file.name, repository.playback(ZonedDateTime.now(), 8).first().media.file.name)
        try { repository.order(order); fail("Accepted stale revision") } catch (_: ProgramConflict) { }
        val config = repository.media().getJSONObject(0).put("days", JSONArray(listOf(1))).put("start", "22:00").put("end", "02:00")
            .put("from", "2026-12-07").put("until", "2026-12-07")
        repository.setMedia(second.file.name, MediaSettings.read(config))
        assertEquals(2, repository.playback(ZonedDateTime.parse("2026-12-08T01:00:00+01:00[Europe/Bratislava]"), 8).size)
        assertEquals(1, repository.playback(ZonedDateTime.parse("2026-12-08T02:00:00+01:00[Europe/Bratislava]"), 8).size)
        assertEquals(1, repository.playback(ZonedDateTime.parse("2026-12-08T23:00:00+01:00[Europe/Bratislava]"), 8).size)
    } }
    @Test fun clocksAreOrderedScheduledBackedUpAndDeletedWithoutFiles() = isolated { context -> runBlocking {
        Accounts(context).setup("test-admin", "Account-password-123")
        val repository = ContentRepository(context)
        val clock = repository.addClock(JSONObject().put("title", "Hodiny").put("seconds", 10))
        val id = clock.getString("id")
        assertEquals("clock", clock.getString("kind"))
        assertEquals(0L, clock.getLong("bytes"))
        assertTrue(repository.file(id).isClock)
        assertFalse(repository.file(id).file.exists())
        val source = InstrumentationRegistry.getInstrumentation().context.assets.open("loop.mp4").use { it.readBytes() }
        val video = LocalMediaStore(context).importUpload(source.inputStream(), source.size.toLong())
        repository.setMedia(video.file.name, MediaSettings("Video"))
        assertEquals(id, repository.media().getJSONObject(0).getString("id"))
        assertEquals(video.file.name, repository.media().getJSONObject(1).getString("id"))
        repository.order(JSONObject().put("revision", repository.program().getLong("revision"))
            .put("ids", JSONArray(listOf(id, video.file.name))))
        assertEquals(id, repository.playback(ZonedDateTime.now(), 8).first().media.file.name)
        val backup = ConfigurationBackup(context)
        val saved = backup.export("Clock-backup-password")
        repository.deleteMedia(id)
        assertEquals(1, repository.media().length())
        backup.restore(saved, "Clock-backup-password") { }
        assertEquals(id, ContentRepository(context).media().getJSONObject(0).getString("id"))
        repository.setMedia(id, MediaSettings.read(clock.put("enabled", false)))
        assertEquals(1, repository.playback(ZonedDateTime.now(), 8).size)
        repository.setMedia(id, MediaSettings.read(clock.put("enabled", true).put("until", "2020-01-01")))
        assertEquals(1, repository.playback(ZonedDateTime.now(), 8).size)
        for (invalid in listOf(0, 301)) {
            try { repository.addClock(JSONObject().put("title", "Clock").put("seconds", invalid)); fail("Invalid duration accepted") }
            catch (_: IllegalArgumentException) { }
        }
        repository.deleteMedia(id)
        assertEquals(1, repository.media().length())
    } }
    @Test fun formerPeriodicClockMigratesOnceToAnOrdinaryItem() = isolated { context ->
        context.getSharedPreferences("device-settings", 0).edit().putBoolean("clockEnabled", true).putInt("clockSeconds", 12).commit()
        assertEquals(1, ContentRepository(context).media().length())
        assertEquals(1, ContentRepository(context).media().length())
        assertEquals(12, ContentRepository(context).media().getJSONObject(0).getInt("seconds"))
        assertFalse(context.getSharedPreferences("device-settings", 0).getBoolean("clockEnabled", true))
    }

    @Test fun uploadHonorsConfiguredReserveAndDoesNotPublishPartialFiles() = isolated { context -> runBlocking {
        val settings = DeviceSettings(context)
        settings.save(settings.json().put("reserveMiB", 65536))
        try { LocalMediaStore(context).importUpload(byteArrayOf(1,2,3).inputStream(), 3); fail("Ignored reserve") }
        catch (_: MediaCapacityException) { }
        assertTrue(LocalMediaStore(context).listNow().isEmpty())
        assertTrue(File(context.noBackupFilesDir, "media").listFiles().orEmpty().none { it.extension == "part" })
    } }
    @Test fun oldBackupsGetDefaultsAndNewSettingsRoundTrip() = isolated { context ->
        Accounts(context).setup("test-admin", "Account-password-123")
        val backup = ConfigurationBackup(context)
        val password = "Backup-password-test"
        val original = JSONObject(ConfigurationBackup.open(backup.export(password), password).toString(Charsets.UTF_8))
        original.getJSONObject("preferences").remove("device-settings")
        DeviceSettings(context).save(DeviceSettings(context).json().put("name", "Changed"))
        backup.restore(ConfigurationBackup.seal(original.toString().toByteArray(), password), password) { }
        assertEquals("ParkSnow Signage", DeviceSettings(context).name)
        DeviceSettings(context).save(DeviceSettings(context).json().put("name", "Yeti Bar").put("muted", true))
        val updated = backup.export(password)
        DeviceSettings(context).save(DeviceSettings(context).json().put("name", "Changed"))
        backup.restore(updated, password) { }
        assertEquals("Yeti Bar", DeviceSettings(context).name)
        assertTrue(DeviceSettings(context).muted)
    }
}
