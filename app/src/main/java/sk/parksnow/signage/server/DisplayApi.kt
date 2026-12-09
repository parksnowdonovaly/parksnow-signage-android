package sk.parksnow.signage.server

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import java.io.EOFException
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.Semaphore
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.display.PowerGate
import sk.parksnow.signage.display.DisplayGate
import sk.parksnow.signage.display.DisplayReading
import sk.parksnow.signage.display.SicpClient
import sk.parksnow.signage.display.SicpFailure

internal class DisplayApi(private val context: Context) {
    private val preferences = context.getSharedPreferences("philips-display", Context.MODE_PRIVATE)
    private val operations = Semaphore(1)

    fun serve(request: IHTTPSession, account: Account): Response? {
        val expected = routes[request.uri] ?: return null
        if (account.role != Role.ADMIN) return error(Status.FORBIDDEN, "forbidden")
        if (request.method !in expected) {
            return error(Status.METHOD_NOT_ALLOWED, "method_not_allowed")
                .apply { addHeader("Allow", expected.joinToString(", ")) }
        }
        if (!operations.tryAcquire()) return error(Status.CONFLICT, "display_busy")
        return try {
            when (request.uri) {
                "/api/v1/display/overlay", "/api/v1/display/overlay/start", "/api/v1/display/overlay/stop" -> {
                    val action = request.uri.substringAfterLast('/').takeIf { it != "overlay" }
                    val state = sk.parksnow.signage.player.OverlayPlayback.request(context, action)
                    val result = state.getString("result")
                    if (action == "start" && result != "overlay_started") error(Status.CONFLICT, result)
                    else json(Status.OK, state)
                }
                "/api/v1/display" -> {
                    if (request.method == Method.PUT) saveConfig(request)
                    json(Status.OK, configuration())
                }
                "/api/v1/display/status" -> json(Status.OK, reading(client().read()))
                "/api/v1/display/power/on", "/api/v1/display/power/off" -> {
                    if (!PowerGate.consume()) return error(Status.FORBIDDEN, "power_not_armed")
                    val confirmed = client().setPower(request.uri.endsWith("/on"))
                    sk.parksnow.signage.maintenance.AppLog.event("display_power", if (confirmed) "confirmed" else "unconfirmed")
                    json(Status.OK, JSONObject().put("result", if (confirmed) "power_confirmed" else "power_unconfirmed").put("confirmed", confirmed))
                }
                "/api/v1/display/qex" -> {
                    if (!DisplayGate.consume()) return error(Status.FORBIDDEN, "display_not_armed")
                    val value = client().returnToCustom()
                    DisplayActions.cancelParkSnowRequest(context)
                    DisplayActions.leaveParkSnow()
                    json(Status.OK, reading(value).put("result", "custom_confirmed"))
                }
                else -> {
                    if (!DisplayActions.notifyOpenParkSnow(context)) {
                        return error(Status.CONFLICT, "notifications_unavailable")
                    }
                    json(Status.ACCEPTED, JSONObject().put("result", "notification_posted"))
                }
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            error(Status.REQUEST_TIMEOUT, "overlay_timeout")
        } catch (failure: SicpFailure) {
            val status = when (failure.code) {
                "wrong_display", "display_off", "display_rejected", "command_unavailable", "source_unconfirmed" -> Status.CONFLICT
                "display_timeout" -> Status.REQUEST_TIMEOUT
                else -> Status.SERVICE_UNAVAILABLE
            }
            error(status, failure.code)
        } catch (_: IllegalArgumentException) {
            error(Status.BAD_REQUEST, "invalid_display_config")
        } catch (_: JSONException) {
            error(Status.BAD_REQUEST, "invalid_display_config")
        } catch (_: EOFException) {
            error(Status.BAD_REQUEST, "invalid_display_config")
        } catch (_: IOException) {
            error(Status.SERVICE_UNAVAILABLE, "display_connection")
        } finally {
            operations.release()
        }
    }

    private fun configuration() = JSONObject()
        .put("overlay", sk.parksnow.signage.player.OverlayPlayback.request(context))
        .put("host", host()).put("port", 5000).put("monitorId", monitorId())
        .put("targets", JSONArray(targets())).put("qexArmed", DisplayGate.armed()).put("powerArmed", PowerGate.armed())

    private fun reading(value: DisplayReading) = JSONObject()
        .put("model", value.model).put("powered", value.powered).put("source", value.source)
        .put("qexArmed", DisplayGate.armed())

    private fun host() = preferences.getString("host", LOOPBACK) ?: LOOPBACK

    private fun monitorId() = preferences.getInt("monitorId", 1)

    private fun client(): SicpClient {
        val address = host()
        if (address !in targets()) throw SicpFailure("display_address_changed")
        return SicpClient(address, monitorId())
    }

    private fun targets(): List<String> = listOf(LOOPBACK) + NetworkInterface.getNetworkInterfaces()
        ?.toList().orEmpty().filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>()
        .mapNotNull { it.hostAddress }.distinct().sorted()

    private fun saveConfig(request: IHTTPSession) {
        require(request.headers["content-type"]?.substringBefore(';') == "application/json")
        require(!request.headers.containsKey("transfer-encoding"))
        val length = request.headers["content-length"]?.toIntOrNull() ?: 0
        require(length in 1..512)
        val data = ByteArray(length)
        var used = 0
        while (used < length) {
            val count = request.inputStream.read(data, used, length - used)
            if (count < 0) throw EOFException()
            used += count
        }
        val payload = JSONObject(data.toString(Charsets.UTF_8))
        val address = payload.get("host") as? String ?: throw IllegalArgumentException()
        val monitorId = payload.get("monitorId") as? Int ?: throw IllegalArgumentException()
        require(address in targets() && monitorId in 1..255)
        DisplayGate.disarm()
        PowerGate.disarm()
        if (!preferences.edit().putString("host", address).putInt("monitorId", monitorId).commit()) {
            throw IOException("Could not save display settings")
        }
    }

    private fun error(status: Status, message: String) = json(status, JSONObject().put("error", message))

    private fun json(status: Status, value: JSONObject) =
        NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", value.toString()).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        val routes = mapOf(
            "/api/v1/display/overlay" to listOf(Method.GET),
            "/api/v1/display/overlay/start" to listOf(Method.POST),
            "/api/v1/display/overlay/stop" to listOf(Method.POST),
            "/api/v1/display" to listOf(Method.GET, Method.PUT),
            "/api/v1/display/status" to listOf(Method.GET),
            "/api/v1/display/qex" to listOf(Method.POST),
            "/api/v1/display/parksnow" to listOf(Method.POST),
            "/api/v1/display/power/on" to listOf(Method.POST),
            "/api/v1/display/power/off" to listOf(Method.POST),
        )
    }
}
