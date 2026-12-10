package sk.parksnow.signage.server

import android.util.Log
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URLDecoder
import java.time.DateTimeException
import java.util.concurrent.Semaphore
import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.json.JSONObject
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.content.ScheduleForbidden
import sk.parksnow.signage.content.MediaInUse
import sk.parksnow.signage.content.MediaSettings
import sk.parksnow.signage.content.ProgramConflict
import sk.parksnow.signage.content.title
import sk.parksnow.signage.media.InvalidMediaException
import sk.parksnow.signage.media.LocalMedia
import sk.parksnow.signage.media.LocalMediaStore
import sk.parksnow.signage.media.MediaCapacityException

internal class ContentApi(private val repository: ContentRepository, private val storage: LocalMediaStore) {
    private val uploadSlots = Semaphore(1)

    fun serve(request: IHTTPSession, role: Role): Response? = try {
        when (request.uri) {
            "/api/v1/media" -> when (request.method) {
                Method.GET -> json(Status.OK, JSONObject().put("media", repository.media()))
                Method.POST -> upload(request)
                else -> methods("GET, POST")
            }
            "/api/v1/media/clock" -> if (request.method == Method.POST) json(Status.CREATED, repository.addClock(body(request))) else methods("POST")
            "/api/v1/media/order" -> if (request.method == Method.PUT) json(Status.OK, repository.order(body(request))) else methods("PUT")
            "/api/v1/program" -> when (request.method) {
                Method.GET -> json(Status.OK, repository.program())
                Method.PUT -> json(Status.OK, repository.saveProgram(body(request), canEditSchedule = role == Role.ADMIN))
                else -> methods("GET, PUT")
            }
            else -> mediaRoute(request)
        }
    } catch (error: RequestError) {
        problem(error.status, error.code)
    } catch (_: sk.parksnow.signage.media.PreviewBusy) {
        problem(Status.TOO_MANY_REQUESTS, "preview_busy")
    } catch (_: MediaCapacityException) {
        problem(Status.PAYLOAD_TOO_LARGE, "storage_limit")
    } catch (_: InvalidMediaException) {
        problem(Status.UNSUPPORTED_MEDIA_TYPE, "invalid_media")
    } catch (_: ScheduleForbidden) {
        problem(Status.FORBIDDEN, "forbidden")
    } catch (_: ProgramConflict) {
        problem(Status.CONFLICT, "program_changed")
    } catch (_: MediaInUse) {
        problem(Status.CONFLICT, "media_in_use")
    } catch (_: FileNotFoundException) {
        problem(Status.NOT_FOUND, "not_found")
    } catch (_: EOFException) {
        problem(Status.BAD_REQUEST, "incomplete_body")
    } catch (_: IllegalArgumentException) {
        problem(Status.BAD_REQUEST, "invalid_input")
    } catch (_: JSONException) {
        problem(Status.BAD_REQUEST, "invalid_input")
    } catch (_: DateTimeException) {
        problem(Status.BAD_REQUEST, "invalid_input")
    } catch (error: IOException) {
        Log.w(TAG, "Content request failed", error)
        problem(Status.INTERNAL_ERROR, "storage_error")
    }

    private fun mediaRoute(request: IHTTPSession): Response? {
        val match = MEDIA_ROUTE.matchEntire(request.uri) ?: return null
        val id = match.groupValues[1]
        if (match.groupValues[2].isNotEmpty()) {
            if (request.method != Method.GET) return methods("GET")
            val media = repository.file(id)
            if (media.isClock) return problem(Status.NOT_FOUND, "not_found")
            return if (match.groupValues[2] == "/file") download(request, media) else preview(media)
        }
        return when (request.method) {
            Method.PUT -> json(Status.OK, repository.setMedia(id, MediaSettings.read(body(request))))
            Method.DELETE -> {
                repository.deleteMedia(id)
                storage.previews.invalidate(id)
                json(Status.OK, JSONObject().put("deleted", true))
            }
            else -> methods("PUT, DELETE")
        }
    }

    private fun upload(request: IHTTPSession): Response {
        val length = length(request)
        val header = request.headers["x-media-name"] ?: throw RequestError(Status.BAD_REQUEST, "invalid_input")
        val title = JSONObject().put("title", URLDecoder.decode(header, "UTF-8")).title()
        if (!uploadSlots.tryAcquire()) return problem(Status.TOO_MANY_REQUESTS, "upload_busy")
        return try {
            val entry = runBlocking { storage.importUpload(request.inputStream, length) }
            val saved = try {
                repository.setMedia(entry.file.name, MediaSettings(title))
            } catch (error: IOException) {
                entry.file.delete()
                throw error
            }
            json(Status.CREATED, saved)
        } finally {
            uploadSlots.release()
        }
    }

    private fun body(request: IHTTPSession): JSONObject {
        val count = length(request)
        if (count > 512 * 1024) throw RequestError(Status.PAYLOAD_TOO_LARGE, "invalid_input")
        val bytes = ByteArray(count.toInt())
        var cursor = 0
        while (cursor < bytes.size) {
            val read = request.inputStream.read(bytes, cursor, bytes.size - cursor)
            if (read < 0) throw EOFException()
            cursor += read
        }
        return JSONObject(bytes.toString(Charsets.UTF_8))
    }

    private fun length(request: IHTTPSession): Long {
        if (request.headers.containsKey("transfer-encoding")) {
            throw RequestError(Status.BAD_REQUEST, "invalid_input")
        }
        return request.headers["content-length"]?.toLongOrNull()?.takeIf { it > 0 }
            ?: throw RequestError(Status.LENGTH_REQUIRED, "length_required")
    }

    private fun download(request: IHTTPSession, entry: LocalMedia): Response {
        val size = entry.file.length()
        val range = request.headers["range"]?.let { header ->
            try { ByteRange.parse(header, size) }
            catch (_: IllegalArgumentException) {
                return problem(Status.RANGE_NOT_SATISFIABLE, "invalid_range").apply { addHeader("Content-Range", "bytes */$size") }
            }
        }
        val input = entry.file.inputStream()
        try { input.channel.position(range?.first ?: 0L) }
        catch (error: IOException) { input.close(); throw error }
        return NanoHTTPD.newFixedLengthResponse(if (range == null) Status.OK else Status.PARTIAL_CONTENT,
            entry.mimeType, input, range?.length ?: size).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
            addHeader("Accept-Ranges", "bytes")
            addHeader("Content-Disposition", "attachment; filename=\"${entry.file.name}\"")
            if (range != null) addHeader("Content-Range", "bytes ${range.first}-${range.last}/$size")
        }
    }

    private fun preview(entry: LocalMedia): Response {
        val preview = storage.previews.get(entry) ?: return problem(Status.NOT_FOUND, "preview_unavailable")
        return NanoHTTPD.newFixedLengthResponse(
            Status.OK, "image/jpeg", preview.jpeg.inputStream(), preview.jpeg.size.toLong(),
        ).apply {
            closeConnection(true)
            // Only the private device cache is reused. HTTP authentication remains mandatory.
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
            addHeader("X-Media-Width", preview.width.toString())
            addHeader("X-Media-Height", preview.height.toString())
            if (preview.durationMs > 0) addHeader("X-Media-Duration-Ms", preview.durationMs.toString())
        }
    }

    private fun methods(allow: String) = problem(Status.METHOD_NOT_ALLOWED, "method_not_allowed")
        .apply { addHeader("Allow", allow) }

    private fun problem(status: Status, code: String) = json(status, JSONObject().put("error", code))

    private fun json(status: Status, value: JSONObject) =
        NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", value.toString()).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }

    private class RequestError(val status: Status, val code: String) : IOException()

    companion object {
        private const val TAG = "ParkSnowContent"
        private val MEDIA_ROUTE = Regex("/api/v1/media/([0-9]{13}-[0-9a-f-]{36}\\.(?:mp4|jpg|png|webp)|clock-[0-9a-f-]{36})(/preview|/file)?")
    }
}
