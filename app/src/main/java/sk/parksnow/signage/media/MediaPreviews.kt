package sk.parksnow.signage.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.AtomicFile
import sk.parksnow.signage.maintenance.ConfigurationBackup
import sk.parksnow.signage.settings.DeviceSettings
import java.io.*
import java.security.MessageDigest
import java.util.concurrent.locks.ReentrantLock
import java.util.zip.CRC32
import kotlin.concurrent.withLock

internal data class MediaPreview(val jpeg: ByteArray, val width: Int, val height: Int, val durationMs: Long = 0)
internal class PreviewBusy : IOException()

/** Regenerable, bounded disk cache. One thumbnail decoder across all HTTP/server instances. */
internal class MediaPreviews(
    context: Context,
    private val byteBudget: Long = 16L * 1024 * 1024,
    private val entryLimit: Int = 256,
    private val freeBytes: () -> Long = { context.cacheDir.usableSpace },
    private val reserveBytes: () -> Long = { DeviceSettings(context).reserveBytes },
    private val render: (LocalMedia) -> MediaPreview? = ::renderPreview,
) {
    private val directory = File(context.cacheDir, "media-previews-v1")

    fun get(media: LocalMedia): MediaPreview? {
        if (!lock.tryLock()) throw PreviewBusy()
        try {
            if (!media.file.isFile || media.isClock) throw FileNotFoundException()
            val identity = "${media.file.length()}:${media.file.lastModified()}:${media.mimeType}"
            val key = prefix(media.file.name) + digest(identity) + ".preview"
            val file = File(directory, key)
            trim(0, 0)
            read(file)?.let {
                // Touch at most once per minute: keep LRU useful without a write on every request.
                if (System.currentTimeMillis() - file.lastModified() >= 60_000) file.setLastModified(System.currentTimeMillis())
                return it
            }
            val preview = render(media) ?: return null
            val bytes = encode(preview)
            if (bytes.size > MAX_ENTRY_BYTES || bytes.size > byteBudget) return preview
            // A concurrent delete must not republish a stale thumbnail.
            if (!media.file.isFile) throw FileNotFoundException()
            try {
                directory.mkdirs()
                files().filter { it.name.startsWith(prefix(media.file.name)) }.forEach { it.delete() }
                trim(bytes.size.toLong(), 1)
                if (files().sumOf { it.length() } + bytes.size <= byteBudget && files().size < entryLimit &&
                    freeBytes() - bytes.size >= reserveBytes()) {
                    ConfigurationBackup.atomic(AtomicFile(file), bytes)
                }
            } catch (_: IOException) { /* Cache storage is optional; the generated preview still works. */ }
            return preview
        } finally { lock.unlock() }
    }

    fun invalidate(id: String) = lock.withLock {
        directory.listFiles().orEmpty().filter { it.name.startsWith(prefix(id)) }.forEach { it.delete() }
    }

    private fun files() = directory.listFiles().orEmpty().filter { it.isFile && CACHE_NAME.matches(it.name) }
    private fun trim(incoming: Long, additional: Int) {
        // AtomicFile remnants are disposable here: this lock excludes every cache writer.
        directory.listFiles().orEmpty().filter {
            it.isFile && (it.name.endsWith(".preview.new") || it.name.endsWith(".preview.bak"))
        }.forEach { it.delete() }
        val entries = files().sortedBy { it.lastModified() }
        var bytes = entries.sumOf { it.length() }; var count = entries.size
        for (file in entries) {
            if (bytes + incoming <= byteBudget && count + additional <= entryLimit &&
                freeBytes() - incoming >= reserveBytes()) break
            val size = file.length()
            if (file.delete()) { bytes -= size; count-- }
        }
    }

    private fun read(file: File): MediaPreview? {
        if (!file.isFile) return null
        try {
            if (file.length() !in 33..MAX_ENTRY_BYTES.toLong()) throw IOException()
            DataInputStream(file.inputStream().buffered()).use { input ->
                if (input.readInt() != MAGIC) throw IOException()
                val width = input.readInt(); val height = input.readInt(); val duration = input.readLong()
                val length = input.readInt()
                if (width <= 0 || height <= 0 || duration < 0 || length <= 0 || length + 32L != file.length()) throw IOException()
                val jpeg = ByteArray(length); input.readFully(jpeg)
                if (CRC32().apply { update(jpeg) }.value != input.readLong()) throw IOException()
                return MediaPreview(jpeg, width, height, duration)
            }
        } catch (_: IOException) { file.delete(); return null }
    }

    private fun encode(preview: MediaPreview): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.writeInt(MAGIC); output.writeInt(preview.width); output.writeInt(preview.height)
            output.writeLong(preview.durationMs); output.writeInt(preview.jpeg.size); output.write(preview.jpeg)
            output.writeLong(CRC32().apply { update(preview.jpeg) }.value)
        }
        buffer.toByteArray()
    }

    companion object {
        private val lock = ReentrantLock()
        private const val MAGIC = 0x50535031
        private const val MAX_ENTRY_BYTES = 512 * 1024
        private val CACHE_NAME = Regex("[0-9a-f]{128}\\.preview")
        private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
        private fun prefix(id: String) = digest(id)

        internal fun renderPreview(media: LocalMedia): MediaPreview? {
            var width: Int; var height: Int; var duration = 0L
            val bitmap: Bitmap = if (media.isImage) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(media.file.path, options)
                width = options.outWidth; height = options.outHeight
                if (width <= 0 || height <= 0) return null
                options.inJustDecodeBounds = false
                options.inSampleSize = 1
                while (maxOf(width, height) / options.inSampleSize > 640) options.inSampleSize *= 2
                BitmapFactory.decodeFile(media.file.path, options) ?: return null
            } else {
                if (Build.VERSION.SDK_INT < 27) return null
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.openPrivateFile(media.file)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
                    if (width <= 0 || height <= 0) return null
                    retriever.getScaledFrameAtTime(-1, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270) ?: return null
                } catch (_: IOException) { return null }
                catch (_: RuntimeException) { return null }
                finally { runCatching { retriever.release() } }
            }
            return try {
                ByteArrayOutputStream().use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)) return null
                    MediaPreview(output.toByteArray(), width, height, duration)
                }
            } finally { bitmap.recycle() }
        }
    }
}
