package sk.parksnow.signage.maintenance

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.updates.ApkValidation
import sk.parksnow.signage.updates.Release
import java.io.File
import java.io.RandomAccessFile

/** Optional real APK fixtures. See docs/maintenance.md for preparation. */
@RunWith(AndroidJUnit4::class)
class ApkValidationTest {
    @Test fun verifiesRealSignedApkAndRejectsTamperSignerPackageAndDowngrade() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", context.packageName)
        val good = File(context.cacheDir, "candidate.apk")
        val wrongSigner = File(context.cacheDir, "wrong-signer.apk")
        val wrongPackage = File(context.cacheDir, "wrong-package.apk")
        assumeTrue("Prepare the APK fixtures before running this test", listOf(good, wrongSigner, wrongPackage).all { it.isFile })
        fun release(file: File, code: Long = 2L) = Release(code, "test", "", "", ApkValidation.sha256(file), file.length())
        ApkValidation.verify(context, good, release(good))
        fun rejected(file: File, expected: String, code: Long = 2L) {
            try { ApkValidation.verify(context, file, release(file, code)); fail("Accepted $expected") }
            catch (error: IllegalArgumentException) { assertEquals(expected, error.message) }
        }
        rejected(wrongSigner, "apk_wrong_signer")
        rejected(wrongPackage, "apk_wrong_package")
        rejected(good, "apk_version", 1L)
        val tampered = File(context.cacheDir, "tampered.apk")
        try {
            good.copyTo(tampered, overwrite = true)
            RandomAccessFile(tampered, "rw").use { it.seek(100); val byte = it.read(); it.seek(100); it.write(byte xor 1) }
            // Recompute SHA to prove the APK signature itself rejects modified payloads.
            rejected(tampered, "apk_signature_invalid")
            try { ApkValidation.verify(context, tampered, release(good)); fail("Accepted wrong digest") }
            catch (error: IllegalArgumentException) { assertEquals("apk_integrity", error.message) }
        } finally { tampered.delete() }
    }
}
