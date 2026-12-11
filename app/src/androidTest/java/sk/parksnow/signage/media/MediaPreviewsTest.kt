package sk.parksnow.signage.media

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class MediaPreviewsTest {
    private fun isolated(test: (Context, File) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val folder = File(target.cacheDir, "previews-test-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) {
            override fun getCacheDir() = folder
            override fun getNoBackupFilesDir() = File(folder, "data").apply { mkdirs() }
        }
        try { test(context, folder) } finally { folder.deleteRecursively() }
    }
    private fun media(folder: File, id: String) = LocalMedia(File(folder, "$id.mp4").apply { writeText(id) }, "video/mp4")
    private fun entries(folder: File) = File(folder, "media-previews-v1").listFiles().orEmpty().filter { it.extension == "preview" }
    private fun tiny() = MediaPreview(ByteArray(100) { it.toByte() }, 100, 50, 1000)

    @Test fun realVideoAndImageAreScaledAndCachedAcrossInstancesWithoutAnotherDecode() = isolated { context, folder ->
        val image = File(folder, "source.png")
        Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.CYAN)
            image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle()
        }
        val video = File(folder, "source.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("loop.mp4").use { input ->
            video.outputStream().use { input.copyTo(it) }
        }
        val calls = AtomicInteger()
        val cache = MediaPreviews(context, reserveBytes = { 0 }, render = { calls.incrementAndGet(); MediaPreviews.renderPreview(it) })
        for (entry in listOf(LocalMedia(image, "image/png"), LocalMedia(video, "video/mp4"))) {
            val original = entry.file.readBytes()
            val first = cache.get(entry)!!
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(first.jpeg, 0, first.jpeg.size, bounds)
            assertEquals("image/jpeg", bounds.outMimeType)
            assertTrue(bounds.outWidth in 1..640 && bounds.outHeight in 1..640)
            assertTrue(first.width > 0 && first.height > 0)
            if (!entry.isImage) assertTrue(first.durationMs > 0)
            val reopened = MediaPreviews(context, reserveBytes = { 0 }, render = { error("Cached request must not decode") })
            assertArrayEquals(first.jpeg, reopened.get(entry)!!.jpeg)
            assertArrayEquals(original, entry.file.readBytes())
        }
        assertEquals(2, calls.get())
    }

    @Test fun corruptionInterruptedWriteAndChangedSourceRegenerateSafely() = isolated { context, folder ->
        val source = media(folder, "source")
        val calls = AtomicInteger()
        val cache = MediaPreviews(context, reserveBytes = { 0 }, render = { calls.incrementAndGet(); tiny() })
        cache.get(source)
        val first = entries(folder).single()
        val damaged = first.readBytes(); damaged[30] = (damaged[30].toInt() xor 0xff).toByte(); first.writeBytes(damaged)
        File(first.path + ".new").writeText("incomplete write")
        assertArrayEquals(tiny().jpeg, cache.get(source)!!.jpeg)
        assertEquals(2, calls.get()); assertFalse(File(first.path + ".new").exists())
        source.file.appendText("changed size")
        cache.get(source)
        assertEquals(3, calls.get()); assertEquals(1, entries(folder).size)
        cache.invalidate(source.file.name)
        assertTrue(entries(folder).isEmpty()); assertTrue(source.file.exists())
    }

    @Test fun byteCountEntryCountAndReserveBoundTheCacheWithoutDeletingMedia() = isolated { context, folder ->
        var free = 10000L
        val cache = MediaPreviews(context, byteBudget = 300, entryLimit = 2, freeBytes = { free }, reserveBytes = { 100 }, render = { tiny() })
        val sources = (1..4).map { media(folder, "item-$it") }
        cache.get(sources[0]); entries(folder).single().setLastModified(1)
        cache.get(sources[1]); val oldest = entries(folder).minBy { it.lastModified() }
        cache.get(sources[2])
        assertFalse(oldest.exists()); assertEquals(2, entries(folder).size)
        assertTrue(entries(folder).sumOf { it.length() } <= 300)
        free = 100
        assertNotNull(cache.get(sources[3])); assertTrue(entries(folder).isEmpty())
        assertTrue(sources.all { it.file.exists() })
        val one = MediaPreviews(context, byteBudget = 10000, entryLimit = 1, reserveBytes = { 0 }, render = { tiny() })
        one.get(sources[0]); one.get(sources[1]); assertEquals(1, entries(folder).size)
    }

    @Test fun concurrentRequestsCannotAllocateTwoThumbnailDecoders() = isolated { context, folder ->
        val source = media(folder, "one")
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        val calls = AtomicInteger()
        val cache = MediaPreviews(context, reserveBytes = { 0 }, render = {
            calls.incrementAndGet(); entered.countDown()
            check(release.await(10, TimeUnit.SECONDS)); tiny()
        })
        try {
            val first = pool.submit<MediaPreview?> { cache.get(source) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            try { MediaPreviews(context).get(source); fail("Second decoder started") } catch (_: PreviewBusy) { }
            release.countDown(); assertNotNull(first.get(5, TimeUnit.SECONDS))
            assertNotNull(cache.get(source)); assertEquals(1, calls.get())
        } finally { release.countDown(); pool.shutdownNow() }
    }

    @Test fun cachedHttpPreviewStillRequiresAuthenticationAndDeletionRemovesIt() = isolated { context, folder ->
        val source = File(folder, "source.png")
        Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888).apply {
            source.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle()
        }
        val storage = LocalMediaStore(context)
        val saved = runBlocking { source.inputStream().use { storage.importUpload(it, source.length()) } }
        val server = LocalApiServer(0, { request -> when (request.headers["authorization"]) {
            "Bearer editor-test" -> Account("editor", Role.EDITOR)
            "Bearer admin-test" -> Account("admin", Role.ADMIN)
            else -> null
        } }, contentApi = ContentApi(ContentRepository(context), storage)) { "{}" }
        fun request(suffix: String = "/preview", method: String = "GET", token: String? = "editor-test"): Pair<Int, ByteArray> {
            return java.net.Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 10000
                val headers = buildString {
                    append("$method /api/v1/media/${saved.file.name}$suffix HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n")
                    token?.let { append("Authorization: Bearer $it\r\n") }
                    append("\r\n")
                }
                socket.getOutputStream().write(headers.toByteArray())
                val response = socket.getInputStream().readBytes()
                val split = response.toString(Charsets.ISO_8859_1).indexOf("\r\n\r\n")
                check(split >= 0)
                val head = response.copyOfRange(0, split).toString(Charsets.US_ASCII)
                val code = head.substringBefore("\r\n").split(" ")[1].toInt()
                if (code == 200 && suffix == "/preview") {
                    assertTrue(head.contains("Cache-Control: no-store", ignoreCase = true))
                    assertTrue(head.contains("X-Media-Width: 32", ignoreCase = true))
                }
                code to response.copyOfRange(split + 4, response.size)
            }
        }
        try {
            server.start(5000, true)
            val first = request(); assertEquals(200, first.first); assertEquals(1, entries(folder).size)
            assertArrayEquals(first.second, request(token = "admin-test").second)
            assertEquals(401, request(token = null).first)
            assertEquals(405, request(method = "POST").first)
            assertEquals(200, request(suffix = "", method = "DELETE").first)
            assertFalse(saved.file.exists()); assertTrue(entries(folder).isEmpty())
            assertEquals(404, request().first)
        } finally { server.stop() }
    }
}
