package sk.parksnow.signage.media

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import sk.parksnow.signage.maintenance.AppLog

/** Open private files in our own process; vendor media services receive an FD, not a path. */
internal fun MediaMetadataRetriever.openPrivateFile(file: File) {
    FileInputStream(file).use { setDataSource(it.fd, 0, file.length()) }
}

internal object VideoInspection {
    fun verify(file: File) {
        if (!Mp4Structure.complete(file)) {
            AppLog.event("upload_rejected", "invalid_container")
            throw InvalidMediaException()
        }
        val extractor = MediaExtractor()
        try {
            FileInputStream(file).use { extractor.setDataSource(it.fd, 0, file.length()) }
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                if (!format.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/")) continue
                extractor.selectTrack(index)
                try {
                    // Validate an actual encoded sample, independent of optional retriever
                    // HAS_VIDEO/container MIME/duration tags or the availability of a decoder.
                    if (extractor.sampleTrackIndex == index && extractor.sampleTime >= 0) {
                        if (android.os.Build.VERSION.SDK_INT < 28 || extractor.sampleSize in 1..file.length()) return
                    }
                } finally { extractor.unselectTrack(index) }
            }
            throw VideoInspectionException("video_track_missing")
        } catch (error: VideoInspectionException) {
            AppLog.event("upload_rejected", error.code)
            throw error
        } catch (error: IOException) {
            AppLog.event("upload_video_inspection", error.javaClass.simpleName)
            throw VideoInspectionException("video_inspection_failed")
        } catch (error: RuntimeException) {
            AppLog.event("upload_video_inspection", error.javaClass.simpleName)
            throw VideoInspectionException("video_inspection_failed")
        } finally { runCatching { extractor.release() } }
    }
}

internal class VideoInspectionException(val code: String) : IOException()
