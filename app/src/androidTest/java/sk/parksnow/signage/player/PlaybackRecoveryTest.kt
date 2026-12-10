package sk.parksnow.signage.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.R
import sk.parksnow.signage.content.*
import sk.parksnow.signage.maintenance.PlaybackHealth
import sk.parksnow.signage.media.LocalMediaStore
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class PlaybackRecoveryTest {
    @Test fun measuresFramesRespectsPauseAndRepairsAStoppedTimelineWithoutLaunchingAnActivity() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals("sk.parksnow.signage.verification", context.packageName)
        val repository = ContentRepository(context)
        val store = LocalMediaStore(context)
        val catalog = File(context.noBackupFilesDir, "program.json")
        val original = catalog.takeIf { it.exists() }?.readBytes()
        val notices = context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE)
        val originalNotices = notices.getString("items", null)
        val source = File(context.cacheDir, "recovery-test.mp4")
        var media: File? = null
        var scenario: ActivityScenario<OfflinePlayerActivity>? = null
        try {
            notices.edit().putString("items", "[]").commit()
            instrumentation.context.assets.open("loop.mp4").use { input -> source.outputStream().use { input.copyTo(it) } }
            media = store.import(Uri.fromFile(source)).file
            repository.saveProgram(Program(repository.program().getLong("revision"), "recovery-test", listOf(
                Playlist("recovery-test", "Recovery test", listOf(PlaylistItem(media.name, 3)))
            )).json(), true)
            val launched = ActivityScenario.launch<OfflinePlayerActivity>(Intent(context, OfflinePlayerActivity::class.java))
            scenario = launched
            waitFor { PlaybackHealth.snapshot().optLong("renderedFrames") > 10 }
            val first = PlaybackHealth.snapshot()
            assertEquals("activity", first.getString("mode"))
            assertTrue(first.getJSONArray("decoders").length() > 0)
            assertTrue(first.getJSONObject("videoFormat").getInt("width") > 0)
            assertEquals("renderer_diagnostics_not_proof_of_display", first.getString("evidence"))
            assertTrue(PlaybackControl.execute("pause"))
            SystemClock.sleep(32000)
            assertEquals("paused", PlaybackHealth.snapshot().getString("state"))
            assertEquals(0, PlaybackHealth.snapshot().getInt("stalls"))
            assertTrue(PlaybackControl.execute("resume"))
            waitFor { PlaybackHealth.snapshot().optString("state") == "playing" }
            // Media3 stop retains the timeline but cannot advance until prepared again.
            // This injects a real stopped decoder; no production test hook is used.
            var activityIdentity = 0
            launched.onActivity {
                activityIdentity = System.identityHashCode(it)
                it.findViewById<PlayerView>(R.id.offline_player).player!!.stop()
            }
            waitFor(38000) { PlaybackHealth.snapshot().optInt("recoveries") == 1 }
            waitFor { PlaybackHealth.snapshot().optString("state") == "playing" }
            launched.onActivity {
                assertEquals("Recovery must reuse the current Activity", activityIdentity, System.identityHashCode(it))
                assertTrue(it.findViewById<PlayerView>(R.id.offline_player).player!!.isPlaying)
            }
            assertEquals(1, PlaybackHealth.snapshot().getInt("stalls"))
            launched.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            assertFalse(PlaybackHealth.snapshot().getBoolean("active"))
            assertEquals("suspended", PlaybackHealth.snapshot().getString("state"))
        } finally {
            scenario?.close()
            if (original == null) catalog.delete() else catalog.writeBytes(original)
            notices.edit().apply { if (originalNotices == null) remove("items") else putString("items", originalNotices) }.commit()
            media?.delete(); source.delete()
        }
    }
    private fun waitFor(timeout: Long = 12000, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) { if (condition()) return; SystemClock.sleep(100) }
        fail("Playback recovery condition timed out")
    }
}
