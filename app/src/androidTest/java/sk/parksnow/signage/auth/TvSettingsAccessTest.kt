package sk.parksnow.signage.auth

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class TvSettingsAccessTest {
    private fun isolated(test: (ContextWrapper, File) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val dir = File(target.cacheDir, "tv-pin-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = dir }
        try { test(context, dir) } finally { dir.deleteRecursively() }
    }

    @Test fun storesOnlySaltedHashAndPinIsIndependentOfWebPassword() = isolated { context, dir ->
        val access = TvSettingsAccess(context)
        assertFalse(access.initialized())
        for (invalid in listOf("", "123", "12345", "abcd", "１２３４", "12 4")) {
            try { access.setup(invalid); fail("Invalid PIN accepted") } catch (_: IllegalArgumentException) { }
        }
        access.setup("0047")
        assertTrue(TvSettingsAccess(context).initialized())
        val data = org.json.JSONObject(File(dir, TvSettingsAccess.FILE_NAME).readText())
        assertEquals(setOf("version", "salt", "hash", "failures", "lockedUntil"), data.keys().asSequence().toSet())
        assertEquals(32, android.util.Base64.decode(data.getString("hash"), 0).size)
        assertEquals(TvSettingsAccess.Result.REJECTED, access.unlock("0000"))
        assertEquals(TvSettingsAccess.Result.ALLOWED, TvSettingsAccess(context).unlock("0047"))
        try { access.setup("1234"); fail("Existing PIN overwritten") } catch (_: AlreadyConfigured) { }
        val accounts = Accounts(context)
        val admin = accounts.setup("admin-test", "Admin-test-password")
        accounts.changePassword(admin, "Changed-admin-password")
        assertEquals(TvSettingsAccess.Result.ALLOWED, access.unlock("0047"))
        assertNotNull(accounts.authenticate("admin-test", "Changed-admin-password"))
    }

    @Test fun failureLimitSurvivesReopeningAndExpiresAndCorruptionStaysLocked() = isolated { context, dir ->
        var time = 1_000_000L
        TvSettingsAccess(context) { time }.setup("8136")
        repeat(TvSettingsAccess.MAX_ATTEMPTS - 1) {
            assertEquals(TvSettingsAccess.Result.REJECTED, TvSettingsAccess(context) { time }.unlock("0000"))
        }
        assertEquals(TvSettingsAccess.Result.LIMITED, TvSettingsAccess(context) { time }.unlock("0000"))
        assertEquals(TvSettingsAccess.Result.LIMITED, TvSettingsAccess(context) { time }.unlock("8136"))
        time += TvSettingsAccess.LOCK_MS + 1
        assertEquals(TvSettingsAccess.Result.ALLOWED, TvSettingsAccess(context) { time }.unlock("8136"))
        assertEquals(TvSettingsAccess.Result.REJECTED, TvSettingsAccess(context) { time }.unlock("0000"))
        File(dir, TvSettingsAccess.FILE_NAME).writeText("invalid storage")
        try { TvSettingsAccess(context).initialized(); fail("Corruption opened setup") } catch (_: java.io.IOException) { }
        try { TvSettingsAccess(context).setup("1234"); fail("Corruption was overwritten") } catch (_: java.io.IOException) { }
    }
}
