package sk.parksnow.signage.server

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import org.json.JSONObject
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.maintenance.ConfigurationBackup
import sk.parksnow.signage.maintenance.Diagnostics
import sk.parksnow.signage.updates.UpdateManager
import sk.parksnow.signage.updates.InstallCoordinator
import java.io.EOFException
import java.util.concurrent.Semaphore

internal class MaintenanceApi(private val context: Context, private val invalidateSessions: () -> Unit,
    private val updates: UpdateManager = UpdateManager.get(context)) {
    private val slots = Semaphore(1)
    private val backup = ConfigurationBackup(context)

    fun serve(request: IHTTPSession, actor: Account): Response? {
        if (!request.uri.startsWith("/api/v1/maintenance/")) return null
        if (actor.role != Role.ADMIN) return error(Status.FORBIDDEN, "forbidden")
        val method = routes[request.uri.removePrefix("/api/v1/maintenance/")] ?: return error(Status.NOT_FOUND, "not_found")
        if (request.method != method) return error(Status.METHOD_NOT_ALLOWED, "method_not_allowed").apply { addHeader("Allow", method.name) }
        if (!slots.tryAcquire()) return error(Status.CONFLICT, "maintenance_busy")
        return try {
            when (request.uri.substringAfter("/maintenance/")) {
                "diagnostics" -> json(Status.OK, Diagnostics(context).snapshot())
                "diagnostics/playback" -> json(Status.OK, sk.parksnow.signage.maintenance.PlaybackHealth.snapshot())
                "diagnostics/details" -> json(Status.OK, sk.parksnow.signage.maintenance.DeviceHealth(context).snapshot())
                "diagnostics/logs" -> {
                    val all = sk.parksnow.signage.maintenance.AppLog.entries()
                    val recent = org.json.JSONArray()
                    for (i in all.length() - 1 downTo maxOf(0, all.length() - 250)) recent.put(all.getJSONObject(i))
                    json(Status.OK, JSONObject().put("events", recent).put("total", all.length()).put("limit", 250))
                }
                "storage/cleanup" -> json(Status.OK, sk.parksnow.signage.media.LocalMediaStore(context).cleanupInterruptedUploads())
                "diagnostics/export" -> json(Status.OK, Diagnostics(context).snapshot(true)).apply {
                    addHeader("Content-Disposition", "attachment; filename=parksnow-diagnostics.json")
                }
                "backup" -> {
                    val body = body(request)
                    val password = body.getString("password")
                    json(Status.OK, if (body.optBoolean("recovery")) backup.exportRecovery(password) else backup.export(password))
                        .apply { addHeader("Content-Disposition", "attachment; filename=parksnow-backup.json") }
                }
                "restore" -> {
                    val body = body(request)
                    updates.exclusive { backup.restore(body.getJSONObject("backup"), body.getString("password"), invalidateSessions) }
                    json(Status.OK, JSONObject().put("restored", true).put("signInRequired", true).put("restartForSettings", true))
                }
                "backup/status" -> json(Status.OK, JSONObject().put("recoveryAvailable", backup.hasRecovery()))
                "updates" -> json(Status.OK, updates.status())
                "updates/config" -> {
                    val body = body(request)
                    updates.configure(body.getString("repository"), body.getString("channel"))
                    json(Status.OK, updates.status())
                }
                "updates/check" -> { updates.check(); json(Status.ACCEPTED, JSONObject().put("accepted", true)) }
                "updates/download" -> { updates.download(); json(Status.ACCEPTED, JSONObject().put("accepted", true)) }
                "updates/install" -> {
                    updates.exclusive {
                        check(updates.apk.isFile && updates.status().getString("phase") in listOf("ready", "awaiting_local")) { "update_not_ready" }
                        updates.phase("awaiting_local")
                        json(Status.ACCEPTED, JSONObject().put("localConfirmationRequired", true)
                            .put("notificationPosted", InstallCoordinator.notify(context)))
                    }
                }
                else -> error(Status.NOT_FOUND, "not_found")
            }
        } catch (_: javax.crypto.AEADBadTagException) {
            error(Status.BAD_REQUEST, "backup_password_or_damage")
        } catch (e: IllegalStateException) {
            error(Status.CONFLICT, e.message?.takeIf { Regex("[a-z0-9_]{1,60}").matches(it) } ?: "maintenance_failed")
        } catch (_: IllegalArgumentException) {
            error(Status.BAD_REQUEST, "invalid_backup_or_settings")
        } catch (_: org.json.JSONException) {
            error(Status.BAD_REQUEST, "invalid_backup_or_settings")
        } catch (_: java.time.DateTimeException) {
            error(Status.BAD_REQUEST, "invalid_backup_or_settings")
        } catch (_: Exception) {
            error(Status.INTERNAL_ERROR, "maintenance_failed")
        } finally { slots.release() }
    }

    private fun body(request: IHTTPSession): JSONObject {
        require(request.headers["content-type"]?.substringBefore(';') == "application/json")
        require(!request.headers.containsKey("transfer-encoding"))
        val length = request.headers["content-length"]?.toIntOrNull() ?: 0
        require(length in 1..ConfigurationBackup.MAX_BYTES * 2 + 1024)
        val bytes = ByteArray(length)
        try {
            var offset = 0
            while (offset < length) {
                val count = request.inputStream.read(bytes, offset, length - offset)
                if (count < 0) throw EOFException()
                offset += count
            }
            return JSONObject(bytes.toString(Charsets.UTF_8))
        } finally { bytes.fill(0) }
    }
    private fun error(status: Status, code: String) = json(status, JSONObject().put("error", code))
    private fun json(status: Status, data: JSONObject): Response =
        NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", data.toString()).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }
    companion object {
        private val routes = mapOf("diagnostics" to Method.GET, "diagnostics/export" to Method.GET,
            "diagnostics/playback" to Method.GET, "diagnostics/details" to Method.GET, "diagnostics/logs" to Method.GET, "storage/cleanup" to Method.POST,
            "backup" to Method.POST, "restore" to Method.POST, "backup/status" to Method.GET,
            "updates" to Method.GET, "updates/config" to Method.PUT, "updates/check" to Method.POST,
            "updates/download" to Method.POST, "updates/install" to Method.POST)
    }
}
