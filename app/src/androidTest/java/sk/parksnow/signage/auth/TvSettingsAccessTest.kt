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
    @Test fun requiresAdminHonorsPasswordChangesAndLimitsAttempts() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val dir = File(target.cacheDir, "tv-lock-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = dir }
        try {
            val accounts = Accounts(context)
            val access = TvSettingsAccess(context, AttemptLimit())
            assertFalse(access.initialized())
            val admin = accounts.setup("admin-test", "Admin-test-password")
            accounts.create(admin, "editor-test", "Editor-test-password", Role.EDITOR)
            assertTrue(access.initialized())
            assertEquals(TvSettingsAccess.Result.REJECTED, access.unlock("admin-test", "Wrong-password"))
            assertEquals(TvSettingsAccess.Result.REJECTED, access.unlock("editor-test", "Editor-test-password"))
            assertEquals(TvSettingsAccess.Result.ALLOWED, access.unlock("admin-test", "Admin-test-password"))
            accounts.changePassword(admin, "Changed-admin-password")
            assertEquals(TvSettingsAccess.Result.REJECTED, access.unlock("admin-test", "Admin-test-password"))
            assertEquals(TvSettingsAccess.Result.ALLOWED, access.unlock("admin-test", "Changed-admin-password"))
            repeat(3) { assertEquals(TvSettingsAccess.Result.REJECTED, access.unlock("unknown-test", "Wrong-password")) }
            assertEquals(TvSettingsAccess.Result.LIMITED, access.unlock("admin-test", "Changed-admin-password"))
            File(dir, "accounts-v1.json").writeText("invalid storage")
            try { access.initialized(); fail("Corrupt accounts must not enter setup") } catch (_: java.io.IOException) { }
        } finally { dir.deleteRecursively() }
    }
}
