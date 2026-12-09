package sk.parksnow.signage.media

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class UploadRecoveryTest {
    @Test fun cleanupPreservesMediaAndRefusesToTouchAnActiveUpload() = runBlocking {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val folder = File(target.cacheDir, "upload-recovery-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = folder }
        val store = LocalMediaStore(context)
        val bytes = InstrumentationRegistry.getInstrumentation().context.assets.open("loop.mp4").use { it.readBytes() }
        val release = CountDownLatch(1)
        try {
            val original = store.importUpload(bytes.inputStream(), bytes.size.toLong())
            val abandoned = File(folder, "media/import-abandoned.part").apply { writeBytes(ByteArray(4096)) }
            val unrelated = File(folder, "media/keep.part").apply { writeText("not an upload") }
            assertEquals(4096, store.storageStatus().getLong("temporaryBytes"))
            val cleaned = store.cleanupInterruptedUploads()
            assertEquals(1, cleaned.getInt("removedFiles"))
            assertEquals(4096, cleaned.getLong("freedBytes"))
            assertFalse(abandoned.exists()); assertTrue(unrelated.exists())
            assertArrayEquals(bytes, original.file.readBytes())
            val entered = CountDownLatch(1)
            val input = object : ByteArrayInputStream(bytes) {
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    entered.countDown()
                    check(release.await(10, TimeUnit.SECONDS))
                    return super.read(buffer, offset, length)
                }
            }
            val pending = async(Dispatchers.IO) { store.importUpload(input, bytes.size.toLong()) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            try {
                store.cleanupInterruptedUploads()
                fail("Cleanup must not remove an active transfer")
            } catch (error: IllegalStateException) { assertEquals("upload_busy", error.message) }
            assertEquals(1, store.storageStatus().getInt("temporaryCount"))
            release.countDown()
            val uploaded = pending.await()
            assertArrayEquals(bytes, uploaded.file.readBytes())
            assertEquals(0, store.storageStatus().getInt("temporaryCount"))
            assertEquals(2, store.listNow().size)
            assertEquals(0, store.cleanupInterruptedUploads().getInt("removedFiles"))
        } finally { release.countDown(); folder.deleteRecursively() }
    }
}
