package sk.parksnow.signage.player

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.R
import sk.parksnow.signage.content.*
import sk.parksnow.signage.media.LocalMedia
import sk.parksnow.signage.media.LocalMediaStore

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class OfflinePlaybackTest {
    @Test fun loopsVideoInterleavesInterruptsAndReturnsToClock() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val repository = ContentRepository(context)
        val store = LocalMediaStore(context)
        val notices = Notices(context)
        val preferences = context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE)
        val originalNotices = preferences.getString("items", null)
        val catalog = File(context.noBackupFilesDir, "program.json")
        val originalCatalog = catalog.takeIf { it.exists() }?.readBytes()
        val video = File(context.cacheDir, "loop-test.mp4")
        val image = File(context.cacheDir, "image-test.png")
        var importedImage: LocalMedia? = null
        var imported: LocalMedia? = null
        var scenario: ActivityScenario<OfflinePlayerActivity>? = null
        try {
            instrumentation.context.assets.open("loop.mp4").use { input ->
                video.outputStream().use { input.copyTo(it) }
            }
            imported = store.import(Uri.fromFile(video))
            val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(android.graphics.Color.BLUE)
                image.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
            importedImage = store.import(Uri.fromFile(image))
            preferences.edit().putString("items", "[]").commit()
            fun program(items: List<PlaylistItem>) {
                repository.saveProgram(Program(repository.program().getLong("revision"), "test",
                    listOf(Playlist("test", "Playback verification", items))).json(), true)
            }
            program(listOf(PlaylistItem(imported.file.name, 3)))
            val launched = ActivityScenario.launch<OfflinePlayerActivity>(Intent(context, OfflinePlayerActivity::class.java))
            scenario = launched
            val loops = AtomicInteger()
            waitUntil {
                var ready = false
                launched.onActivity { activity ->
                    val player = activity.findViewById<PlayerView>(R.id.offline_player).player
                    ready = player?.isPlaying == true
                    if (ready) player!!.addListener(object : Player.Listener {
                        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) loops.incrementAndGet()
                        }
                    })
                }
                ready
            }
            waitUntil { loops.get() >= 2 }
            assertTrue(PlaybackControl.execute("pause"))
            var pausedPosition = 0L
            launched.onActivity { pausedPosition = it.findViewById<PlayerView>(R.id.offline_player).player!!.currentPosition }
            SystemClock.sleep(1500)
            launched.onActivity {
                val player = it.findViewById<PlayerView>(R.id.offline_player).player!!
                assertFalse(player.isPlaying)
                assertTrue(kotlin.math.abs(pausedPosition - player.currentPosition) < 100)
            }
            assertEquals(imported.file.name, context.getSharedPreferences("playback-resume", 0).getString("mediaId", null))
            assertTrue(PlaybackControl.execute("resume"))
            waitUntil { isPlaying(launched) }
            val videoId = imported.file.name
            val imageId = importedImage.file.name
            waitUntil {
                var beginning = false
                launched.onActivity {
                    val player = it.findViewById<PlayerView>(R.id.offline_player).player!!
                    beginning = player.currentPosition < 500 && player.isPlaying
                }
                beginning
            }
            program(listOf(PlaylistItem(videoId, 3), PlaylistItem(imageId, 1)))
            SystemClock.sleep(1200)
            launched.onActivity {
                val player = it.findViewById<PlayerView>(R.id.offline_player).player!!
                assertEquals(videoId, player.currentMediaItem?.mediaId)
                assertTrue("Program update restarted the current video", player.currentPosition >= 1000)
            }
            waitUntil {
                var shown = false
                launched.onActivity {
                    shown = it.findViewById<PlayerView>(R.id.offline_player).player?.currentMediaItem?.mediaId == imageId
                }
                shown
            }
            waitUntil {
                var shown = false
                launched.onActivity {
                    shown = it.findViewById<PlayerView>(R.id.offline_player).player?.currentMediaItem?.mediaId == videoId
                }
                shown
            }
            val between = notices.save(notice("Between", "interleave").json(), null)
            waitUntil { headline(launched) == "\"Between\"" }
            launched.onActivity {
                assertFalse(it.findViewById<PlayerView>(R.id.offline_player).player!!.isPlaying)
            }
            waitUntil { isPlaying(launched) }
            notices.delete(between.id)
            launched.moveToState(Lifecycle.State.CREATED)
            assertFalse(PlaybackControl.execute("next"))
            launched.moveToState(Lifecycle.State.RESUMED)
            waitUntil { isPlaying(launched) }
            val exclusive = notices.save(notice("Operational", "exclusive", "operation").json(), null)
            waitUntil { headline(launched) == "\"Operational\"" }
            val urgent = notices.save(notice("Urgent", "exclusive", "urgent").json(), null)
            waitUntil(4000) { headline(launched) == "\"Urgent\"" }
            notices.delete(urgent.id)
            notices.delete(exclusive.id)
            waitUntil { isPlaying(launched) }
            val clock = repository.addClock(org.json.JSONObject().put("title", "Hodiny · Donovaly").put("seconds", 2))
            val clockId = clock.getString("id")
            val sequence = listOf(videoId, clockId, imageId)
            program(listOf(PlaylistItem(videoId, 3), PlaylistItem(clockId, 2), PlaylistItem(imageId, 1)))
            waitUntil { isClock(launched) }
            launched.onActivity { assertEquals(clockId, it.findViewById<PlayerView>(R.id.offline_player).player!!.currentMediaItem!!.mediaId) }
            assertTrue("Clock can be paused", PlaybackControl.execute("pause"))
            SystemClock.sleep(2500)
            assertTrue("Paused clock must remain the current item", isClock(launched))
            assertTrue(PlaybackControl.execute("resume"))
            val observed = java.util.Collections.synchronizedList(mutableListOf<String>())
            launched.onActivity {
                it.findViewById<PlayerView>(R.id.offline_player).player!!.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
                            item?.mediaId?.let(observed::add)
                    }
                })
            }
            waitUntil(22000) { observed.size >= 7 }
            val actual = observed.take(7)
            assertTrue("Clock was skipped: $actual", actual.contains(clockId))
            actual.zipWithNext().forEach { (before, after) ->
                assertEquals("Wrong mixed order", sequence[(sequence.indexOf(before) + 1) % sequence.size], after)
            }
            waitUntil { isClock(launched) }
            assertTrue(PlaybackControl.execute("next"))
            launched.onActivity { assertEquals(imageId, it.findViewById<PlayerView>(R.id.offline_player).player!!.currentMediaItem!!.mediaId) }
            assertFalse(isClock(launched))
            program(listOf(PlaylistItem(clockId, 2)))
            waitUntil { isClock(launched) }
            waitUntil(6000) { var count = 0; launched.onActivity { count = it.findViewById<PlayerView>(R.id.offline_player).player!!.mediaItemCount }; count == 1 }
            SystemClock.sleep(4500)
            assertTrue("A single clock loops", isClock(launched))
            program(emptyList())
            waitUntil {
                var count = -1
                launched.onActivity { count = it.findViewById<PlayerView>(R.id.offline_player).player?.mediaItemCount ?: 0 }
                count == 0 && isClock(launched)
            }
            val alone = notices.save(notice("Without media", "interleave").json(), null)
            waitUntil { headline(launched) == "\"Without media\"" }
            notices.delete(alone.id)
            waitUntil { isClock(launched) }
        } finally {
            scenario?.close()
            if (originalCatalog == null) catalog.delete() else catalog.writeBytes(originalCatalog)
            preferences.edit().apply {
                if (originalNotices == null) remove("items") else putString("items", originalNotices)
            }.commit()
            importedImage?.file?.delete()
            image.delete()
            imported?.file?.delete()
            video.delete()
        }
    }

    private fun notice(title: String, mode: String, category: String = "info") =
        Notice("", title, "", "", "", category, mode, 5, 1, true, null, null)

    private fun isPlaying(scenario: ActivityScenario<OfflinePlayerActivity>): Boolean {
        var result = false
        scenario.onActivity { result = it.findViewById<PlayerView>(R.id.offline_player).player?.isPlaying == true }
        return result
    }

    private fun web(activity: OfflinePlayerActivity): WebView? {
        val root = activity.findViewById<FrameLayout>(R.id.offline_root)
        return (0 until root.childCount).map { root.getChildAt(it) }.filterIsInstance<WebView>().firstOrNull()
    }

    private fun isClock(scenario: ActivityScenario<OfflinePlayerActivity>): Boolean {
        var result = false
        scenario.onActivity { result = web(it)?.url == "file:///android_asset/clock/index.html" }
        return result
    }

    private fun headline(scenario: ActivityScenario<OfflinePlayerActivity>): String? {
        val ready = CountDownLatch(1)
        var result: String? = null
        scenario.onActivity { activity ->
            val view = web(activity)
            if (view == null) ready.countDown()
            else view.evaluateJavascript("document.querySelector('h1')?.textContent || ''") {
                result = it
                ready.countDown()
            }
        }
        // A page transition can discard an in-flight JS callback. The outer wait checks
        // the actual rendered headline again, with its own deadline.
        return if (ready.await(500, TimeUnit.MILLISECONDS)) result else null
    }

    private fun waitUntil(timeout: Long = 12000, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            SystemClock.sleep(100)
        }
        fail("Playback did not reach expected state in ${timeout}ms")
    }
}
