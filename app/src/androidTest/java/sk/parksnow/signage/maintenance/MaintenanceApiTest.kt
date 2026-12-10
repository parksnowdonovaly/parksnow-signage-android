package sk.parksnow.signage.maintenance

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Accounts
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.server.LocalApiServer
import sk.parksnow.signage.server.MaintenanceApi
import sk.parksnow.signage.updates.UpdateManager
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class MaintenanceApiTest {
    @Test fun allMaintenanceRoutesRequireAdminAndRestoreRevokesSessions() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val prefix = "api-test-${System.nanoTime()}-"
        val folder = File(target.cacheDir, prefix).apply { mkdirs() }
        val names = mutableSetOf<String>()
        val context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir() = folder
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                names += prefix + name
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        var invalidated = false
        val api = MaintenanceApi(context, { invalidated = true }, UpdateManager(context))
        val server = LocalApiServer(0, { request -> when (request.headers["authorization"]) {
            "Bearer admin-test" -> if (!invalidated) Account("test-admin", Role.ADMIN) else null
            "Bearer editor-test" -> Account("test-editor", Role.EDITOR)
            else -> null
        } }, maintenance = api) { "{}" }
        fun request(path: String, method: String = "GET", token: String? = "admin-test", body: JSONObject? = null, origin: String? = null): Pair<Int, String> {
            val bytes = body?.toString()?.toByteArray() ?: ByteArray(0)
            return java.net.Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val headers = buildString {
                    append("$method /api/v1/maintenance/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n")
                    token?.let { append("Authorization: Bearer $it\r\n") }
                    origin?.let { append("Origin: $it\r\n") }
                    if (body != null) append("Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\n")
                    append("\r\n")
                }
                socket.getOutputStream().write(headers.toByteArray() + bytes)
                val response = socket.getInputStream().bufferedReader().readText()
                response.substringBefore("\r\n").split(" ")[1].toInt() to response.substringAfter("\r\n\r\n")
            }
        }
        try {
            Accounts(context).setup("test-admin", "Account-password-123")
            server.start(5000, true)
            for (route in listOf("diagnostics", "diagnostics/export", "diagnostics/playback", "diagnostics/details", "diagnostics/logs", "storage/cleanup", "backup", "restore", "backup/status", "updates", "updates/config", "updates/check", "updates/download", "updates/install")) {
                assertEquals(route, 401, request(route, token = null).first)
                assertEquals(route, 403, request(route, token = "editor-test").first)
            }
            assertEquals(403, request("diagnostics", origin = "https://untrusted.invalid").first)
            assertEquals(405, request("restore").first)
            assertEquals(200, request("diagnostics").first)
            assertEquals(200, request("diagnostics/playback").first)
            assertEquals(405, request("diagnostics/playback", "POST").first)
            assertEquals(405, request("storage/cleanup").first)
            assertEquals(403, request("storage/cleanup", "POST", origin = "https://untrusted.invalid").first)
            val details = request("diagnostics/details")
            assertEquals(200, details.first)
            val health = JSONObject(details.second)
            assertTrue(health.getJSONObject("network").getBoolean("available"))
            assertTrue(health.getJSONObject("network").getBoolean("networkPermission"))
            assertTrue(health.getJSONObject("decoders").getBoolean("available"))
            assertTrue(health.getJSONObject("storage").getLong("reserveBytes") > 0)
            val logs = request("diagnostics/logs")
            assertEquals(200, logs.first)
            assertTrue(JSONObject(logs.second).getJSONArray("events").length() <= 250)
            assertEquals(200, request("storage/cleanup", "POST").first)
            assertEquals(200, request("diagnostics/export").first)
            val exported = request("backup", "POST", body = JSONObject().put("password", "Backup-password-test"))
            assertEquals(200, exported.first)
            assertFalse(exported.second.contains("test-admin"))
            assertEquals(400, request("restore", "POST", body = JSONObject().put("password", "Wrong-password-test").put("backup", JSONObject(exported.second))).first)
            assertFalse(invalidated)
            assertEquals(200, request("restore", "POST", body = JSONObject().put("password", "Backup-password-test").put("backup", JSONObject(exported.second))).first)
            assertTrue(invalidated)
            assertEquals(401, request("diagnostics").first)
        } finally { server.stop(); names.forEach { target.deleteSharedPreferences(it) }; folder.deleteRecursively() }
    }
}
