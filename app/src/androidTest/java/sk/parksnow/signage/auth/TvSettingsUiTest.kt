package sk.parksnow.signage.auth

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.MainActivity
import sk.parksnow.signage.Startup
import sk.parksnow.signage.player.OfflinePlayerActivity
import java.io.File

@RunWith(AndroidJUnit4::class)
class TvSettingsUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun visible(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(15000) { visible(tag) }
    private fun pin(value: String) = compose.onNodeWithTag("tv-pin").performTextReplacement(value)
    private fun minimalLock() {
        compose.onNodeWithTag("tv-settings").assertDoesNotExist()
        compose.onNodeWithTag("tv-username").assertDoesNotExist()
        compose.onNodeWithTag("tv-password").assertDoesNotExist()
        compose.onAllNodes(hasContentDescription("Park Snow Donovaly")).assertCountEquals(0)
        compose.onAllNodes(hasClickAction().and(hasText("Spustiť prehrávanie"))).assertCountEquals(0)
    }
    private fun withFreshPin(test: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", context.packageName)
        val file = File(context.noBackupFilesDir, TvSettingsAccess.FILE_NAME)
        val original = file.takeIf { it.exists() }?.readBytes()
        try { file.delete(); test() } finally { if (original == null) file.delete() else file.writeBytes(original) }
    }

    @Test fun confirmsSetupRejectsWrongPinAndRelocksAfterRecreationAndBackground() = withFreshPin {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).putExtra(Startup.SHOW_SETTINGS, true)).use { scenario ->
            waitFor("tv-pin"); minimalLock()
            pin("1357")
            compose.onNodeWithText("Zopakujte PIN").assertExists()
            assertFalse(TvSettingsAccess(context).initialized())
            pin("2468")
            waitFor("tv-lock-error")
            assertFalse(TvSettingsAccess(context).initialized())
            pin("1357"); pin("1357")
            waitFor("tv-settings")
            scenario.recreate()
            waitFor("tv-pin"); minimalLock()
            pin("9999")
            waitFor("tv-lock-error"); minimalLock()
            pin("1357")
            waitFor("tv-settings")
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            waitFor("tv-pin"); minimalLock()
        }
    }

    @Test fun firstLauncherStartCollectsPinThenStartsPlayerAndLaterLaunchNeedsNoPinForPlayback() = withFreshPin {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        if (android.os.Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.executeShellCommand(
            "pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS").close()
        fun playing(): Boolean {
            var found = false
            instrumentation.runOnMainSync { found = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).any { it is OfflinePlayerActivity } }
            return found
        }
        fun stopPlayer() = instrumentation.runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<OfflinePlayerActivity>().forEach { it.finish() }
        }
        try {
            ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use {
                waitFor("tv-pin"); assertFalse(playing()); minimalLock()
                pin("4702"); pin("4702")
                compose.waitUntil(20000) { playing() }
                stopPlayer()
                waitFor("tv-pin"); minimalLock()
            }
            ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use {
                compose.waitUntil(20000) { playing() }
                stopPlayer()
            }
        } finally { stopPlayer() }
    }
}
