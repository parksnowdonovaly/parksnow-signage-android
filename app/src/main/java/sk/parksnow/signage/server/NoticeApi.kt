package sk.parksnow.signage.server

import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response.Status
import java.io.DataInputStream
import java.io.IOException
import java.time.DateTimeException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import sk.parksnow.signage.content.Notices

internal class NoticeApi(private val notices: Notices) {
    fun serve(request: NanoHTTPD.IHTTPSession): NanoHTTPD.Response? {
        val match = route.matchEntire(request.uri) ?: return null
        val id = match.groupValues[1].ifEmpty { null }
        return try {
            when {
                id == null && request.method == Method.GET ->
                    reply(Status.OK, JSONObject().put("notices", JSONArray(notices.all().map { it.json() })))
                id == null && request.method == Method.POST ->
                    reply(Status.CREATED, notices.save(body(request), null).json())
                id != null && request.method == Method.PUT -> reply(Status.OK, notices.save(body(request), id).json())
                id != null && request.method == Method.DELETE -> {
                    notices.delete(id)
                    reply(Status.OK, JSONObject().put("deleted", true))
                }
                else -> error(Status.METHOD_NOT_ALLOWED, "method_not_allowed")
            }
        } catch (_: NoSuchElementException) {
            error(Status.NOT_FOUND, "not_found")
        } catch (_: IllegalArgumentException) {
            error(Status.BAD_REQUEST, "invalid_input")
        } catch (_: JSONException) {
            error(Status.BAD_REQUEST, "invalid_input")
        } catch (_: DateTimeException) {
            error(Status.BAD_REQUEST, "invalid_input")
        } catch (_: IOException) {
            error(Status.INTERNAL_ERROR, "storage_error")
        }
    }

    private fun body(request: NanoHTTPD.IHTTPSession): JSONObject {
        require(request.headers["content-type"]?.substringBefore(';') == "application/json")
        require("transfer-encoding" !in request.headers)
        val count = request.headers["content-length"]?.toIntOrNull() ?: 0
        require(count in 1..8192)
        val bytes = ByteArray(count)
        DataInputStream(request.inputStream).readFully(bytes)
        return JSONObject(bytes.toString(Charsets.UTF_8))
    }

    private fun error(status: Status, key: String) = reply(status, JSONObject().put("error", key))

    private fun reply(status: Status, json: JSONObject) =
        NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", json.toString()).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }

    private companion object {
        val route = Regex("/api/v1/announcements(?:/([a-f0-9-]{36}))?")
    }
}
