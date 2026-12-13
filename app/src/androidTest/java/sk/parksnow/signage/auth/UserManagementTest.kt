package sk.parksnow.signage.auth

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.server.AuthApi
import sk.parksnow.signage.server.DeviceApi
import sk.parksnow.signage.server.LocalApiServer
import java.io.File
import java.net.Socket

@RunWith(AndroidJUnit4::class)
class UserManagementTest {
    @Test fun adminCreatesBothRolesAndEditorCannotManageAccountsOrSettings() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val folder = File(target.cacheDir, "users-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = folder }
        val accounts = Accounts(context)
        accounts.setup("owner", "Owner-test-password-123")
        val auth = AuthApi(accounts, null) { }
        val server = LocalApiServer(0, auth::authenticate, auth = auth, device = DeviceApi(context)) { "{}" }
        fun request(path: String, method: String = "GET", token: String? = null, body: JSONObject? = null): Pair<Int, JSONObject> {
            val bytes = body?.toString()?.toByteArray() ?: ByteArray(0)
            return Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val headers = "$method /api/v1/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nAuthorization: Bearer ${token.orEmpty()}\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(headers.toByteArray() + bytes)
                val response = socket.getInputStream().bufferedReader().readText()
                response.substringBefore("\r\n").split(" ")[1].toInt() to JSONObject(response.substringAfter("\r\n\r\n"))
            }
        }
        fun data(name: String, role: String) = JSONObject().put("username", name).put("role", role).put("password", "User-test-password-123")
        fun login(name: String, password: String = "User-test-password-123"): String {
            val result = request("auth/login", "POST", body = JSONObject().put("username", name).put("password", password))
            assertEquals(200, result.first)
            return result.second.getString("token")
        }
        try {
            server.start(5000, true)
            assertEquals(401, request("users").first)
            val admin = login("owner", "Owner-test-password-123")
            assertEquals(201, request("users", "POST", admin, data("editor-one", "EDITOR")).first)
            assertEquals(201, request("users", "POST", admin, data("admin-two", "ADMIN")).first)
            assertEquals(409, request("users", "POST", admin, data("EDITOR-ONE", "EDITOR")).first)
            assertEquals(400, request("users", "POST", admin, data("bad-role", "OWNER")).first)
            assertEquals(400, request("users", "POST", admin, data("short-pass", "EDITOR").put("password", "short")).first)
            val editor = login("editor-one")
            val secondAdmin = login("admin-two")
            for (method in listOf("GET", "POST", "DELETE")) {
                assertEquals(403, request("users", method, editor, data("other-user", "ADMIN")).first)
            }
            for (method in listOf("GET", "PUT")) assertEquals(403, request("settings", method, editor, JSONObject()).first)
            assertEquals(200, request("health", token = editor).first)
            assertEquals(200, request("users", token = secondAdmin).first)
            val listed = request("users", token = admin).second.toString()
            assertFalse(listed.contains("password")); assertFalse(listed.contains("salt")); assertFalse(listed.contains("hash"))
            val reopened = Accounts(context)
            assertEquals(Role.EDITOR, reopened.authenticate("editor-one", "User-test-password-123")?.role)
            assertEquals(Role.ADMIN, reopened.authenticate("admin-two", "User-test-password-123")?.role)
            assertEquals(409, request("users", "DELETE", admin, JSONObject().put("username", "owner")).first)
            assertEquals(200, request("users", "DELETE", admin, JSONObject().put("username", "editor-one")).first)
            assertEquals(401, request("health", token = editor).first)
            assertNull(reopened.authenticate("editor-one", "User-test-password-123"))
            assertEquals(200, request("users", "DELETE", admin, JSONObject().put("username", "admin-two")).first)
            assertEquals(401, request("users", token = secondAdmin).first)
            assertEquals(listOf(Account("owner", Role.ADMIN)), reopened.list())
        } finally { server.stop(); folder.deleteRecursively() }
    }
}
