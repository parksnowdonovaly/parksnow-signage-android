package sk.parksnow.signage.maintenance

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.auth.Accounts
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.content.Notices
import sk.parksnow.signage.updates.ReleaseSource
import java.io.File

@RunWith(AndroidJUnit4::class)
class MaintenanceTest {
    private val password = "Backup-test-password-2026"
    private fun isolated(action: (Context) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val prefix = "maintenance-test-${System.nanoTime()}-"
        val folder = File(target.cacheDir, prefix).apply { mkdirs() }
        val names = mutableSetOf<String>()
        val context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir() = folder
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names += prefix + name
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        try { action(context) } finally { names.forEach { target.deleteSharedPreferences(it) }; folder.deleteRecursively() }
    }

    @Test fun encryptedBackupRestoresAccountsPreferencesAndNoticesAndKeepsMedia() = isolated { context ->
        val accounts = Accounts(context)
        accounts.setup("test-admin", "Account-password-123")
        val backup = ConfigurationBackup(context)
        val original = backup.export(password)
        assertFalse(original.toString().contains("test-admin"))
        accounts.create(accounts.list().first(), "test-editor", "Editor-password-456", Role.EDITOR)
        context.getSharedPreferences("offline-player", 0).edit().putInt("image-seconds", 20).commit()
        val media = File(context.noBackupFilesDir, "media/keep.mp4").apply { parentFile!!.mkdirs(); writeText("untouched") }
        var invalidated = false
        backup.restore(original, password) { invalidated = true }
        assertTrue(invalidated)
        assertEquals(listOf("test-admin"), accounts.list().map { it.username })
        assertNotNull(accounts.authenticate("test-admin", "Account-password-123"))
        assertEquals(8, context.getSharedPreferences("offline-player", 0).getInt("image-seconds", 0))
        assertTrue(Notices(context).all().isEmpty())
        assertEquals("untouched", media.readText())
        assertTrue(backup.hasRecovery())
        assertTrue(ContentRepository(context).program().getInt("revision") > 0)
        // Recovery snapshot is the state that existed immediately before restore.
        backup.restore(backup.exportRecovery(password), password) { }
        assertEquals(2, accounts.list().size)
        assertEquals(20, context.getSharedPreferences("offline-player", 0).getInt("image-seconds", 0))
    }

    @Test fun restoresLegacyDirectCatalogWithoutReintroducingPlaylistFields() = isolated { context ->
        Accounts(context).setup("test-admin", "Account-password-123")
        val catalog = File(context.noBackupFilesDir, "program.json")
        catalog.writeText(JSONObject().put("program", JSONObject().put("revision", 2)
            .put("defaultPlaylistId", "").put("playlists", JSONArray()).put("schedules", JSONArray()))
            .put("media", JSONObject()).toString())
        val backup = ConfigurationBackup(context)
        val old = backup.export(password)
        catalog.delete()
        backup.restore(old, password) { }
        val restored = JSONObject(catalog.readText()).getJSONObject("program")
        assertFalse(restored.has("playlists"))
        assertFalse(restored.has("schedules"))
        assertTrue(restored.getLong("revision") > 2)
    }

    @Test fun restoringAnOlderConfigurationDoesNotResetTheLocalTvPin() = isolated { context ->
        Accounts(context).setup("test-admin", "Account-password-123")
        val backup = ConfigurationBackup(context)
        val beforePin = backup.export(password)
        val pin = sk.parksnow.signage.auth.TvSettingsAccess(context)
        pin.setup("5821")
        val file = File(context.noBackupFilesDir, sk.parksnow.signage.auth.TvSettingsAccess.FILE_NAME)
        val original = file.readBytes()
        backup.restore(beforePin, password) { }
        assertArrayEquals(original, file.readBytes())
        assertEquals(sk.parksnow.signage.auth.TvSettingsAccess.Result.ALLOWED, pin.unlock("5821"))
    }

    @Test fun rejectsWrongPasswordTamperingAndFutureSchemaWithoutChangingAccounts() = isolated { context ->
        Accounts(context).setup("test-admin", "Account-password-123")
        val backup = ConfigurationBackup(context)
        val envelope = backup.export(password)
        fun rejected(value: JSONObject, key: String) {
            try { backup.restore(value, key) { fail("Invalid restore revoked sessions") }; fail("Accepted invalid backup") }
            catch (_: javax.crypto.AEADBadTagException) { }
            catch (_: IllegalArgumentException) { }
            assertEquals("test-admin", Accounts(context).list().single().username)
        }
        rejected(envelope, "Wrong-backup-password")
        val corrupt = JSONObject(envelope.toString())
        val data = corrupt.getString("data")
        corrupt.put("data", (if (data[0] == 'A') "B" else "A") + data.substring(1))
        rejected(corrupt, password)
        val future = JSONObject(ConfigurationBackup.open(envelope, password).toString(Charsets.UTF_8)).put("schema", 999)
        rejected(ConfigurationBackup.seal(future.toString().toByteArray(), password), password)
    }

    @Test fun completesInterruptedRestoreOnStartup() = isolated { context ->
        Accounts(context).setup("test-admin", "Account-password-123")
        val backup = ConfigurationBackup(context)
        val plain = ConfigurationBackup.open(backup.export(password), password)
        context.getSharedPreferences("offline-player", 0).edit().putInt("image-seconds", 99).commit()
        ConfigurationBackup.atomic(AtomicFile(File(context.noBackupFilesDir, "maintenance/restore-pending.json")), plain)
        ConfigurationBackup(context).recoverInterrupted()
        assertEquals(8, context.getSharedPreferences("offline-player", 0).getInt("image-seconds", 0))
        assertFalse(File(context.noBackupFilesDir, "maintenance/restore-pending.json").exists())
    }

    @Test fun selectsStableAndBetaByMonotonicVersionAndRequiresDigest() {
        fun release(code: Int, beta: Boolean) = JSONObject().put("draft", false).put("prerelease", beta)
            .put("tag_name", "v$code").put("body", "test").put("assets", JSONArray().put(JSONObject()
                .put("name", "parksnow-$code.apk").put("digest", "sha256:" + "a".repeat(64))
                .put("size", 100).put("browser_download_url", "https://github.com/test/repo/releases/download/v$code/parksnow-$code.apk")))
        val rows = JSONArray().put(release(3, true)).put(release(2, false)).put(release(1, false))
        assertEquals(2L, ReleaseSource.select(rows, false, 1)!!.code)
        assertEquals(3L, ReleaseSource.select(rows, true, 1)!!.code)
        assertNull(ReleaseSource.select(rows, false, 2))
        val bad = release(4, false)
        bad.getJSONArray("assets").getJSONObject(0).remove("digest")
        try { ReleaseSource.select(JSONArray().put(bad), false, 1); fail("Missing digest accepted") }
        catch (_: IllegalArgumentException) { }
    }
}
