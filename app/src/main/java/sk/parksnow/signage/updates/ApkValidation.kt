package sk.parksnow.signage.updates

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.android.apksig.ApkVerifier
import sk.parksnow.signage.maintenance.longVersionCodeCompat
import java.io.File
import java.security.MessageDigest

internal object ApkValidation {
    fun sha256(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) { val count = input.read(buffer); if (count < 0) break; hash.update(buffer, 0, count) }
        }
        return hash.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    fun verify(context: Context, file: File, release: Release) {
        require(file.length() == release.bytes && sha256(file) == release.sha256) { "apk_integrity" }
        val result = ApkVerifier.Builder(file).setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT).build().verify()
        require(result.isVerified) { "apk_signature_invalid" }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val current = if (Build.VERSION.SDK_INT >= 28) installed.signingInfo!!.apkContentsSigners else installed.signatures!!
        fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).toList()
        require(result.signerCertificates.map { digest(it.encoded) }.toSet() == current.map { digest(it.toByteArray()) }.toSet()) { "apk_wrong_signer" }
        val archive = pm.getPackageArchiveInfo(file.path, 0) ?: error("apk_invalid")
        require(archive.packageName == context.packageName) { "apk_wrong_package" }
        require(archive.longVersionCodeCompat() == release.code && release.code > installed.longVersionCodeCompat()) { "apk_version" }
        require((archive.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) <= Build.VERSION.SDK_INT) { "apk_sdk" }
    }
}
