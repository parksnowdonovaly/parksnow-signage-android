package sk.parksnow.signage.player

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.widget.FrameLayout
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.R
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.content.*
import sk.parksnow.signage.media.LocalMediaStore
import sk.parksnow.signage.server.*
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@androidx.annotation.OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class OverlayPlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).use {
        android.os.ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText()
    }
    private fun waitFor(timeout: Long = 12000, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) { if (condition()) return; SystemClock.sleep(100) }
        fail("Overlay condition timed out")
    }
    private fun root(): FrameLayout = OverlayPlayback.javaClass.getDeclaredField("window").apply { isAccessible = true }.get(OverlayPlayback) as FrameLayout

    @Test fun continuousMixedOverlayPreservesOtherAppAndCanBeStopped() = runBlocking {
        assertEquals("sk.parksnow.signage.verification", context.packageName)
        org.junit.Assume.assumeTrue("Install test-fixtures/overlay-underlay to run the two-app test",
            shell("pm path sk.parksnow.signage.overlayfixture").contains("package:"))
        val store = LocalMediaStore(context)
        val repository = ContentRepository(context)
        val catalog = File(context.noBackupFilesDir, "program.json")
        val original = catalog.takeIf { it.exists() }?.readBytes()
        val notices = context.getSharedPreferences("announcements-v1", Context.MODE_PRIVATE)
        val originalNotices = notices.getString("items", null)
        val files = mutableListOf<File>()
        val server = LocalApiServer(0, { req -> when (req.headers["authorization"]) {
            "Bearer admin-test" -> Account("test", Role.ADMIN)
            "Bearer editor-test" -> Account("editor", Role.EDITOR)
            else -> null
        } }, display = DisplayApi(context)) { "{}" }
        fun request(path: String = "", method: String = "GET", token: String? = "admin-test", origin: String? = null): Pair<Int, JSONObject> {
            return java.net.Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 10000
                val headers = buildString {
                    append("$method /api/v1/display/overlay$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n")
                    if (token != null) append("Authorization: Bearer $token\r\n")
                    if (origin != null) append("Origin: $origin\r\n")
                    append("\r\n")
                }
                socket.getOutputStream().write(headers.toByteArray())
                val result = socket.getInputStream().bufferedReader().readText()
                result.substringBefore("\r\n").split(" ")[1].toInt() to JSONObject(result.substringAfter("\r\n\r\n"))
            }
        }
        try {
            server.start(5000, true)
            for (route in listOf("", "/start", "/stop")) {
                assertEquals(401, request(route, token = null).first)
                assertEquals(403, request(route, token = "editor-test").first)
            }
            assertEquals(405, request("/start").first)
            assertEquals(403, request("/start", "POST", origin = "https://untrusted.invalid").first)
            assertEquals(200, request("/stop", "POST").first)
            context.startForegroundService(Intent(context, LocalServerService::class.java).putExtra(LocalServerService.EXTRA_PORT, 8099))
            waitFor { LocalServerService.state.value is LocalServerState.Running }
            shell("appops set ${context.packageName} SYSTEM_ALERT_WINDOW deny")
            assertEquals("overlay_permission_required", request("/start", "POST").second.getString("error"))
            shell("appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow")
            notices.edit().putString("items", "[]").commit()
            val source = File(context.cacheDir, "overlay-test.mp4").also(files::add)
            instrumentation.context.assets.open("loop.mp4").use { input -> source.outputStream().use { input.copyTo(it) } }
            val video = store.import(Uri.fromFile(source)).also { files.add(it.file) }
            val image = File(context.cacheDir, "overlay-test.png").also(files::add)
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.WHITE)
                image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
                recycle()
            }
            val still = store.import(Uri.fromFile(image)).also { files.add(it.file) }
            val clock = repository.addClock(JSONObject().put("title", "Test clock").put("seconds", 2))
            val order = listOf(video.file.name, clock.getString("id"), still.file.name)
            repository.saveProgram(Program(repository.program().getLong("revision"), "overlay-test", listOf(
                Playlist("overlay-test", "Overlay test", listOf(PlaylistItem(order[0], 3), PlaylistItem(order[1], 2), PlaylistItem(order[2], 1)))
            )).json(), true)
            shell("am force-stop sk.parksnow.signage.overlayfixture")
            shell("am start -W -n sk.parksnow.signage.overlayfixture/.MainActivity")
            val pid = shell("pidof sk.parksnow.signage.overlayfixture").trim()
            fun underlay() = shell("logcat -d --pid=$pid -s ParkSnowUnderlay:I '*:S'")
            waitFor { underlay().contains("resumed=true playing=true") }
            shell("input tap 960 540")
            waitFor { underlay().contains("TOUCH_DOWN") }
            val touchesBeforeOverlay = underlay().lineSequence().count { it.contains("TOUCH_DOWN") }
            assertEquals(200, request("/start", "POST").first)
            waitFor { request().second.getBoolean("windowAttached") }
            assertTrue(request().second.isNull("timeLimitSeconds"))
            val seen = java.util.Collections.synchronizedList(mutableListOf<String>())
            val repeats = AtomicInteger()
            val frames = AtomicInteger()
            waitFor {
                var ready = false
                instrumentation.runOnMainSync {
                    val player = root().findViewById<PlayerView>(R.id.offline_player).player
                    ready = player?.isPlaying == true
                    if (ready) player!!.addListener(object : Player.Listener {
                        override fun onRenderedFirstFrame() { frames.incrementAndGet() }
                        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                                item?.mediaId?.let(seen::add)
                                repeats.incrementAndGet()
                            }
                        }
                    })
                }
                ready
            }
            // Deliberately exceed 30 seconds; verify both apps throughout, not merely service liveness.
            val started = SystemClock.elapsedRealtime()
            while (SystemClock.elapsedRealtime() - started < 42000) {
                assertTrue(request().second.getBoolean("active"))
                val logs = underlay()
                assertFalse("Overlay paused the underlying activity: $logs", logs.contains("PAUSED"))
                assertTrue(logs.lineSequence().last { it.contains("resumed=") }.contains("resumed=true playing=true"))
                SystemClock.sleep(1000)
            }
            assertTrue("Mixed program did not repeat: $seen", repeats.get() >= 12)
            assertTrue("Videos must render, not merely advance the timeline", frames.get() >= 3)
            assertTrue(seen.containsAll(order))
            seen.toList().zipWithNext().forEach { (a, b) -> assertEquals(order[(order.indexOf(a) + 1) % order.size], b) }
            // Verify composed screen pixels, not only the requested window alpha: Android may clamp it.
            waitFor {
                var stillPlaying = false
                instrumentation.runOnMainSync {
                    val player = root().findViewById<PlayerView>(R.id.offline_player).player
                    stillPlaying = player?.isPlaying == true && player.currentMediaItem?.mediaId == order[2]
                }
                stillPlaying && PlaybackControl.execute("pause")
            }
            waitFor {
                val screenshot = instrumentation.uiAutomation.takeScreenshot()
                try {
                    listOf(.4 to .4, .6 to .4, .5 to .5, .4 to .6, .6 to .6).all { (x, y) ->
                        val color = screenshot.getPixel((screenshot.width * x).toInt(), (screenshot.height * y).toInt())
                        android.graphics.Color.red(color) >= 250 && android.graphics.Color.green(color) >= 250 &&
                            android.graphics.Color.blue(color) >= 250
                    }
                } finally { screenshot.recycle() }
            }
            shell("input tap 960 540")
            assertEquals("Touches must not reach the hidden application", touchesBeforeOverlay,
                underlay().lineSequence().count { it.contains("TOUCH_DOWN") })
            assertTrue(PlaybackControl.execute("pause"))
            instrumentation.runOnMainSync { assertFalse(root().findViewById<PlayerView>(R.id.offline_player).player!!.isPlaying) }
            assertTrue(PlaybackControl.execute("resume"))
            assertTrue(PlaybackControl.execute("next"))
            assertEquals(200, request("/start", "POST").first) // idempotent, no second decoder
            assertEquals(200, request("/stop", "POST").first)
            assertFalse(request().second.getBoolean("active"))
            assertFalse(PlaybackControl.execute("next"))
            assertFalse(underlay().contains("PAUSED"))
            assertTrue(shell("dumpsys window windows").contains("sk.parksnow.signage.overlayfixture"))
            assertEquals(200, request("/start", "POST").first)
            shell("input keyevent 223")
            waitFor { !request().second.getBoolean("screenAwake") }
            instrumentation.runOnMainSync { assertFalse(root().findViewById<PlayerView>(R.id.offline_player).player?.isPlaying == true) }
            shell("input keyevent 224")
            waitFor { request().second.getBoolean("screenAwake") }
            waitFor {
                var playing = false
                instrumentation.runOnMainSync { playing = root().findViewById<PlayerView>(R.id.offline_player).player?.isPlaying == true }
                playing
            }
            // Recreating the service must not re-cover another app without a new request.
            context.stopService(Intent(context, LocalServerService::class.java))
            waitFor { LocalServerService.state.value is LocalServerState.Stopped }
            assertFalse(request().second.getBoolean("active"))
            context.startForegroundService(Intent(context, LocalServerService::class.java).putExtra(LocalServerService.EXTRA_PORT, 8099))
            waitFor { LocalServerService.state.value is LocalServerState.Running }
            assertFalse(request().second.getBoolean("active"))
            // A stalled overlay must reveal the underlying app, not hold a frozen ad indefinitely.
            assertEquals(200, request("/start", "POST").first)
            waitFor {
                var videoPlaying = false
                instrumentation.runOnMainSync {
                    val player = root().findViewById<PlayerView>(R.id.offline_player).player
                    videoPlaying = player?.isPlaying == true && player.currentMediaItem?.mediaId == order[0]
                    if (videoPlaying) player!!.stop()
                }
                videoPlaying
            }
            waitFor(38000) { !request().second.getBoolean("active") }
            assertEquals("playback_error", request().second.getString("result"))
            assertEquals(1, sk.parksnow.signage.maintenance.PlaybackHealth.snapshot().getInt("stalls"))
            assertTrue(underlay().lineSequence().last { it.contains("resumed=") }.contains("resumed=true playing=true"))
            // Opening our own UI is a second, local escape route.
            assertEquals(200, request("/start", "POST").first)
            shell("am start -W -n ${context.packageName}/sk.parksnow.signage.MainActivity --ez sk.parksnow.signage.extra.SHOW_SETTINGS true")
            waitFor { !request().second.getBoolean("active") }
        } finally {
            shell("input keyevent 224")
            instrumentation.runOnMainSync { OverlayPlayback.stop() }
            context.stopService(Intent(context, LocalServerService::class.java))
            server.stop()
            shell("am force-stop sk.parksnow.signage.overlayfixture")
            if (original == null) catalog.delete() else catalog.writeBytes(original)
            notices.edit().apply { if (originalNotices == null) remove("items") else putString("items", originalNotices) }.commit()
            files.forEach { it.delete() }
        }
    }
}
