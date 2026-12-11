package sk.parksnow.signage.auth

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.MainActivity
import sk.parksnow.signage.Startup
import java.io.File

@RunWith(AndroidJUnit4::class)
class TvSettingsUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun visible(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(15000) { visible(tag) }
    private fun login(name: String, password: String) {
        compose.onNodeWithTag("tv-username").performTextReplacement(name)
        compose.onNodeWithTag("tv-password").performTextReplacement(password)
        compose.onNodeWithTag("tv-unlock").performScrollTo().performClick()
    }
    @Test fun setupDoesNotExposeSettingsAndAdminUnlockIsLostOnRecreateAndBackground() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", context.packageName)
        val file = File(context.noBackupFilesDir, "accounts-v1.json")
        val original = file.takeIf { it.exists() }?.readBytes()
        var scenario: ActivityScenario<MainActivity>? = null
        try {
            file.delete()
            scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).putExtra(Startup.SHOW_SETTINGS, true))
            waitFor("tv-lock")
            compose.onNodeWithTag("tv-settings").assertDoesNotExist()
            compose.onNodeWithTag("tv-unlock").assertDoesNotExist()
            val accounts = Accounts(context)
            val admin = accounts.setup("admin-test", "Admin-test-password")
            accounts.create(admin, "editor-test", "Editor-test-password", Role.EDITOR)
            waitFor("tv-username")
            login("editor-test", "Editor-test-password")
            waitFor("tv-lock-error")
            compose.onNodeWithTag("tv-settings").assertDoesNotExist()
            login("admin-test", "Admin-test-password")
            waitFor("tv-settings")
            scenario.recreate()
            waitFor("tv-username")
            compose.onNodeWithTag("tv-settings").assertDoesNotExist()
            login("admin-test", "Admin-test-password")
            waitFor("tv-settings")
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            waitFor("tv-username")
            compose.onNodeWithTag("tv-settings").assertDoesNotExist()
        } finally {
            scenario?.close()
            if (original == null) file.delete() else file.writeBytes(original)
        }
    }
}
