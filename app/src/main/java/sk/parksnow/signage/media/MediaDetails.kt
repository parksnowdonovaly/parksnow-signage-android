package sk.parksnow.signage.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

/** Small regenerable metadata cache. No video frames or full media files enter RAM. */
internal class MediaDetails(context: Context) {
    private val directory = File(context.cacheDir, "media-details")
    fun read(media: LocalMedia): JSONObject = synchronized(lock) {
        val cache = AtomicFile(File(directory, media.file.name + ".json"))
        try {
            val stored = JSONObject(cache.readFully().toString(Charsets.UTF_8))
            if (stored.getLong("bytes") == media.file.length() && stored.getLong("modified") == media.file.lastModified())
                return@synchronized stored.getJSONObject("details")
        } catch (_: Exception) { }
        val result = JSONObject()
        try {
            if (media.isImage) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(media.file.path, bounds)
                result.put("width", bounds.outWidth).put("height", bounds.outHeight)
            } else {
                val metadata = MediaMetadataRetriever()
                try {
                    metadata.openPrivateFile(media.file)
                    fun value(key: Int) = metadata.extractMetadata(key)?.toLongOrNull() ?: 0L
                    result.put("width", value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                        .put("height", value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                        .put("durationMs", value(MediaMetadataRetriever.METADATA_KEY_DURATION))
                } finally { runCatching { metadata.release() } }
            }
        } catch (_: java.io.IOException) { result.put("unavailable", true)
        } catch (_: RuntimeException) { result.put("unavailable", true) }
        try {
            directory.mkdirs()
            if (directory.usableSpace > 32L * 1024 * 1024) sk.parksnow.signage.maintenance.ConfigurationBackup.atomic(cache,
                JSONObject().put("bytes", media.file.length()).put("modified", media.file.lastModified())
                    .put("details", result).toString().toByteArray())
        } catch (_: Exception) { }
        result
    }
    companion object { private val lock = Any() }
}
