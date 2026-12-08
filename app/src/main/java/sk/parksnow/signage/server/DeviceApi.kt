package sk.parksnow.signage.server

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.*
import org.json.JSONObject
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.settings.DeviceSettings
import sk.parksnow.signage.media.LocalMediaStore
import sk.parksnow.signage.maintenance.PlaybackTelemetry
import sk.parksnow.signage.player.PlaybackControl
import java.io.EOFException
import java.io.IOException

internal class DeviceApi(private val context: Context) {
    fun serve(request: IHTTPSession, actor: Account): Response? {
        if (request.uri !in listOf("/api/v1/settings", "/api/v1/player", "/api/v1/rotation")) return null
        if (!request.uri.endsWith("player") && actor.role != Role.ADMIN) return error(Response.Status.FORBIDDEN, "forbidden")
        val allowed = if (!request.uri.endsWith("player")) listOf(Method.GET, Method.PUT) else listOf(Method.GET, Method.POST)
        if (request.method !in allowed) return error(Response.Status.METHOD_NOT_ALLOWED, "method_not_allowed")
            .apply { addHeader("Allow", allowed.joinToString(", ")) }
        return try {
            if (request.uri.endsWith("rotation")) {
                val rotation = sk.parksnow.signage.display.RotationSettings(context)
                json(Response.Status.OK, if (request.method == Method.PUT) rotation.save(body(request)) else rotation.state())
            } else if (request.uri.endsWith("settings")) {
                val settings = DeviceSettings(context)
                if (request.method == Method.PUT) settings.save(body(request))
                val active = LocalServerService.state.value as? LocalServerState.Running
                json(Response.Status.OK, settings.json().put("activePort", active?.port ?: JSONObject.NULL)
                    .put("restartForPort", active != null && active.port != settings.json().getInt("port"))
                    .put("mediaUsedBytes", LocalMediaStore(context).listNow().sumOf { it.file.length() })
                    .put("freeBytes", context.noBackupFilesDir.usableSpace))
            } else {
                if (request.method == Method.POST) {
                    val command = body(request).getString("command")
                    require(command in listOf("previous", "next", "pause", "resume"))
                    if (!PlaybackControl.execute(command)) return error(Response.Status.CONFLICT, "player_not_available")
                }
                json(Response.Status.OK, PlaybackTelemetry.json())
            }
        } catch (_: IllegalArgumentException) { error(Response.Status.BAD_REQUEST, "invalid_settings") }
        catch (_: org.json.JSONException) { error(Response.Status.BAD_REQUEST, "invalid_settings") }
        catch (e: IllegalStateException) { error(Response.Status.CONFLICT, if (e.message == "switching_not_verified") "switching_not_verified" else "limit_below_usage") }
        catch (_: java.time.DateTimeException) { error(Response.Status.BAD_REQUEST, "invalid_settings") }
        catch (_: EOFException) { error(Response.Status.BAD_REQUEST, "incomplete_body") }
        catch (_: IOException) { error(Response.Status.INTERNAL_ERROR, "storage_error") }
    }
    private fun body(request: IHTTPSession): JSONObject {
        require(request.headers["content-type"]?.substringBefore(';') == "application/json")
        require(!request.headers.containsKey("transfer-encoding"))
        val length = request.headers["content-length"]?.toIntOrNull() ?: 0
        require(length in 1..4096)
        val bytes = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val count = request.inputStream.read(bytes, offset, length - offset)
            if (count < 0) throw EOFException()
            offset += count
        }
        return JSONObject(bytes.toString(Charsets.UTF_8))
    }
    private fun error(status: Response.Status, code: String) = json(status, JSONObject().put("error", code))
    private fun json(status: Response.Status, data: JSONObject) = NanoHTTPD.newFixedLengthResponse(status,
        "application/json; charset=utf-8", data.toString()).apply {
        closeConnection(true); addHeader("Cache-Control", "no-store"); addHeader("X-Content-Type-Options", "nosniff")
    }
}
