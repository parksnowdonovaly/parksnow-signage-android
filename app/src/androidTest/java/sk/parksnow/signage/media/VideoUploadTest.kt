package sk.parksnow.signage.media

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.server.ContentApi
import sk.parksnow.signage.server.LocalApiServer
import java.io.EOFException
import java.io.File
import java.net.Socket

@RunWith(AndroidJUnit4::class)
class VideoUploadTest {
    private fun isolated(test: (LocalMediaStore, android.content.Context, File) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        check(target.packageName == "sk.parksnow.signage.verification")
        val root = File(target.cacheDir, "video-upload-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir() = File(root, "private").apply { mkdirs() }
            override fun getCacheDir() = File(root, "cache").apply { mkdirs() }
        }
        try { test(LocalMediaStore(context), context, root) } finally { root.deleteRecursively() }
    }
    private fun asset(name: String) = InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { it.readBytes() }

    @Test fun importsPrivatePartFilesForAvcAnd4kHevcWithExactBytes() = isolated { store, context, _ ->
        runBlocking {
            for (name in listOf("loop.mp4", "hevc-4k.mp4")) {
                val bytes = asset(name)
                val media = store.importUpload(bytes.inputStream(), bytes.size.toLong())
                assertEquals("video/mp4", media.mimeType)
                assertArrayEquals(bytes, media.file.readBytes())
                assertEquals("mp4", media.file.extension)
                val details = MediaDetails(context).read(media)
                assertTrue(details.getLong("durationMs") > 0)
                assertTrue(details.getLong("width") > 0)
                if (name == "hevc-4k.mp4") assertEquals(3840, details.getInt("width"))
                else assertNotNull(MediaPreviews.renderPreview(media))
            }
            assertEquals(2, store.list().size)
        }
    }

    @Test fun rejectsAudioOnlyTruncatedContainerAndInterruptedUploadWithoutPublishing() = isolated { store, _, root ->
        runBlocking {
            val audio = asset("audio-only.m4a")
            try { store.importUpload(audio.inputStream(), audio.size.toLong()); fail("Audio accepted") }
            catch (e: VideoInspectionException) { assertEquals("video_track_missing", e.code) }
            val video = asset("hevc-4k.mp4")
            val truncated = video.copyOf(video.size / 2)
            try { store.importUpload(truncated.inputStream(), truncated.size.toLong()); fail("Truncated MP4 accepted") }
            catch (_: InvalidMediaException) { }
            try { store.importUpload(truncated.inputStream(), video.size.toLong()); fail("Partial upload accepted") }
            catch (_: EOFException) { }
            assertTrue(store.list().isEmpty())
            assertTrue(root.walkTopDown().none { it.extension == "part" })
        }
    }

    @Test fun restUploadPublishesPlayableVideoAndReportsAudioOnlyPrecisely() = isolated { store, context, _ ->
        val repository = ContentRepository(context)
        val server = LocalApiServer(0, { Account("test-admin", Role.ADMIN) }, contentApi = ContentApi(repository, store)) { "{}" }
        try {
            server.start(5000, true)
            fun upload(bytes: ByteArray): String = Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val header = "POST /api/v1/media HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nContent-Type: application/octet-stream\r\nX-Media-Name: Test.mp4\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(header.toByteArray() + bytes)
                socket.getInputStream().bufferedReader().readText()
            }
            assertTrue(upload(asset("loop.mp4")).startsWith("HTTP/1.1 201"))
            val rejected = upload(asset("audio-only.m4a"))
            assertTrue(rejected.startsWith("HTTP/1.1 415"))
            assertTrue(rejected.contains("video_track_missing"))
            assertEquals(1, store.listNow().size)
        } finally { server.stop() }
    }
}
