package sk.parksnow.signage.media

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalMediaStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = LocalMediaStore(context)

    @Test
    fun importsImageAndRejectsBrokenMedia() = runBlocking {
        val image = File.createTempFile("parksnow-test-", ".png", context.cacheDir)
        val invalid = File.createTempFile("parksnow-test-", ".mp4", context.cacheDir)
        val before = store.list()
        var imported: LocalMedia? = null

        try {
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try {
                image.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
            invalid.writeText("This is not a video")

            val saved = image.inputStream().use { store.importUpload(it, image.length()) }
            imported = saved
            assertEquals("image/png", saved.mimeType)
            assertArrayEquals(image.readBytes(), saved.file.readBytes())
            assertEquals(before + saved, store.list())

            try {
                invalid.inputStream().use { store.importUpload(it, invalid.length()) }
                fail("Invalid file was imported")
            } catch (_: InvalidMediaException) {
                assertEquals(before + saved, store.list())
                assertTrue(saved.file.parentFile!!.listFiles().orEmpty().none { it.extension == "part" })
            }
        } finally {
            imported?.file?.delete()
            invalid.delete()
            image.delete()
        }
    }
}
