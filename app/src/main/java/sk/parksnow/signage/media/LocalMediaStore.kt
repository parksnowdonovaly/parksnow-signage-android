package sk.parksnow.signage.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class LocalMedia(val file: File, val mimeType: String) {
    val isClock: Boolean get() = mimeType == "application/x-parksnow-clock"
    val isImage: Boolean get() = mimeType.startsWith("image/")
}

internal class LocalMediaStore(context: Context) {
    val previews = MediaPreviews(context)
    private val directory = File(context.noBackupFilesDir, "media")
    private val appContext = context.applicationContext
    private val resolver = context.contentResolver
    private val deviceSettings = sk.parksnow.signage.settings.DeviceSettings(context)

    suspend fun list(): List<LocalMedia> = withContext(Dispatchers.IO) { readMedia() }

    fun listNow(): List<LocalMedia> = readMedia()

    suspend fun inboxFiles(): List<Uri> = withContext(Dispatchers.IO) {
        appContext.getExternalFilesDir("inbox")?.listFiles().orEmpty()
            .filter { it.isFile && !it.isHidden && it.extension.lowercase(Locale.ROOT) in INBOX_EXTENSIONS }
            .sortedBy { it.name }
            .map(Uri::fromFile)
    }

    suspend fun import(uri: Uri): LocalMedia = withContext(Dispatchers.IO) {
        val size = sourceSize(uri)
        val input = resolver.openInputStream(uri) ?: throw IOException("Media stream unavailable")
        input.use { importStream(it, size, bounded = false) }
    }

    suspend fun importUpload(input: InputStream, length: Long): LocalMedia =
        importStream(input, length, bounded = true)

    private suspend fun importStream(
        input: InputStream,
        knownSize: Long?,
        bounded: Boolean,
    ): LocalMedia = withContext(Dispatchers.IO) {
        val exactLength = if (bounded) checkNotNull(knownSize) else null
        importLock.withLock {
            if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Media directory unavailable")
            removeTemporaryFiles()
            val media = readMedia()
            val used = media.sumOf { it.file.length() }
            checkCapacity(knownSize ?: 1L, used)

            val temporary = File.createTempFile("import-", ".part", directory)
            try {
                var written = 0L
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (exactLength == null || written < exactLength) {
                        ensureActive()
                        val size = exactLength?.let { minOf(buffer.size.toLong(), it - written).toInt() }
                            ?: buffer.size
                        val count = input.read(buffer, 0, size)
                        if (count < 0) break
                        checkCapacity(count.toLong(), used + written)
                        output.write(buffer, 0, count)
                        written += count
                    }
                    if (written == 0L || (knownSize != null && knownSize != written)) {
                        throw EOFException("Empty or incomplete media")
                    }
                    output.fd.sync()
                }
                val format = inspect(temporary) ?: throw InvalidMediaException()
                ensureActive()
                val previous = media.lastOrNull()?.file?.name?.substringBefore('-')?.toLongOrNull() ?: 0L
                val order = maxOf(System.currentTimeMillis(), previous + 1)
                val filename = "%013d-%s.%s".format(Locale.ROOT, order, UUID.randomUUID(), format.extension)
                val destination = File(directory, filename)
                if (!temporary.renameTo(destination)) throw IOException("Could not publish media file")
                LocalMedia(destination, format.mimeType)
            } finally {
                temporary.delete()
            }
        }
    }

    fun storageStatus(): org.json.JSONObject {
        val files = readMedia()
        val temporary = temporaryFiles()
        return org.json.JSONObject().put("mediaCount", files.size).put("mediaBytes", files.sumOf { it.file.length() })
            .put("limitBytes", deviceSettings.mediaLimitBytes).put("reserveBytes", deviceSettings.reserveBytes)
            .put("freeBytes", directory.takeIf { it.isDirectory }?.usableSpace ?: appContext.noBackupFilesDir.usableSpace)
            .put("temporaryCount", temporary.size).put("temporaryBytes", temporary.sumOf { it.length() })
    }

    // Share the upload lock. Never remove an active transfer, a published file or configuration.
    fun cleanupInterruptedUploads(): org.json.JSONObject {
        check(importLock.tryLock()) { "upload_busy" }
        return try { removeTemporaryFiles() } finally { importLock.unlock() }
    }

    private fun temporaryFiles() = directory.listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("import-") && it.name.endsWith(".part") }

    private fun removeTemporaryFiles(): org.json.JSONObject {
        var removed = 0
        var bytes = 0L
        var failed = 0
        for (file in temporaryFiles()) {
            val size = file.length()
            if (file.delete()) { removed++; bytes += size } else failed++
        }
        if (removed > 0) sk.parksnow.signage.maintenance.AppLog.event("upload_cleanup", "files_$removed")
        return org.json.JSONObject().put("removedFiles", removed).put("freedBytes", bytes).put("failedFiles", failed)
    }

    private fun readMedia(): List<LocalMedia> = directory.listFiles().orEmpty()
        .filter { it.isFile && MEDIA_NAME.matches(it.name) }
        .sortedBy { it.name }
        .mapNotNull { file ->
            MediaFormat.entries.firstOrNull { it.extension == file.extension }
                ?.let { LocalMedia(file, it.mimeType) }
        }

    private fun sourceSize(uri: Uri): Long? {
        if (uri.scheme == ContentResolver.SCHEME_FILE) return uri.path?.let { File(it).length() }
        return resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (column < 0 || !cursor.moveToFirst() || cursor.isNull(column)) null
            else cursor.getLong(column).takeIf { it >= 0L }
        }
    }

    private fun checkCapacity(incoming: Long, alreadyUsed: Long) {
        val settings = deviceSettings
        if (incoming > settings.mediaLimitBytes - alreadyUsed || incoming > directory.usableSpace - settings.reserveBytes) {
            throw MediaCapacityException()
        }
    }

    private fun inspect(file: File): MediaFormat? {
        val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, image)
        if (image.outMimeType != null) {
            if (file.length() > MAX_IMAGE_BYTES || image.outWidth <= 0 || image.outHeight <= 0 ||
                image.outWidth.toLong() * image.outHeight > MAX_IMAGE_PIXELS
            ) return null
            return MediaFormat.entries.firstOrNull { it.mimeType == image.outMimeType }
        }

        val metadata = MediaMetadataRetriever()
        return try {
            metadata.setDataSource(file.path)
            MediaFormat.MP4.takeIf {
                metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes" &&
                    metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) == it.mimeType &&
                    (metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L) > 0L
            }
        } catch (_: RuntimeException) {
            null
        } finally {
            metadata.release()
        }
    }

    private enum class MediaFormat(val extension: String, val mimeType: String) {
        MP4("mp4", "video/mp4"),
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        WEBP("webp", "image/webp"),
    }

    companion object {
        private val importLock = Mutex()
        private val MEDIA_NAME = Regex("[0-9]{13}-[0-9a-f-]{36}\\.(mp4|jpg|png|webp)")
        private val INBOX_EXTENSIONS = setOf("mp4", "jpg", "jpeg", "png", "webp")
        private const val MAX_IMAGE_BYTES = 32L * 1024 * 1024
        private const val MAX_IMAGE_PIXELS = 12_000_000L
    }
}

internal class MediaCapacityException : IOException()
internal class InvalidMediaException : IOException()
