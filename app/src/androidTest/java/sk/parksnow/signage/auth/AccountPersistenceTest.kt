package sk.parksnow.signage.auth

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountPersistenceTest {
    @Test fun savedAdministratorSurvivesReopeningAndCannotBeReplacedBySetup() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val directory = File(target.cacheDir, "account-persistence-" + System.nanoTime())
        assertTrue(directory.mkdirs())
        val isolated = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir(): File = directory
        }
        try {
            val first = Accounts(isolated)
            assertFalse(first.initialized())
            first.setup("persistence-test", "Test-only-password-456")
            val reopened = Accounts(isolated)
            assertTrue(reopened.initialized())
            assertEquals(Role.ADMIN, reopened.authenticate("persistence-test", "Test-only-password-456")?.role)
            try {
                reopened.setup("replacement", "Another-test-password-123")
                fail("Existing administrator was replaced")
            } catch (_: AlreadyConfigured) {
                assertEquals("persistence-test", Accounts(isolated).list().single().username)
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
