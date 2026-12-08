package sk.parksnow.signage.auth
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import sk.parksnow.signage.server.AuthApi
import sk.parksnow.signage.server.LocalApiServer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import java.io.File

@RunWith(AndroidJUnit4::class)
class PasswordChangeTest {
    @Test fun changingPasswordRevokesAllOldSessionsAndRequiresCurrentPassword() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val directory = File(target.cacheDir, "password-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = directory }
        val accounts = Accounts(context)
        accounts.setup("test-admin", "Before-password-123")
        val auth = AuthApi(accounts, null) { }
        val server = LocalApiServer(0, auth::authenticate, auth = auth) { "{}" }
        fun request(path: String, data: JSONObject? = null, token: String? = null): Pair<Int, JSONObject> {
            val bytes = data?.toString()?.toByteArray() ?: ByteArray(0)
            val method = if (data != null) "POST" else "GET"
            return java.net.Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val header = "$method /api/v1/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nAuthorization: Bearer ${token.orEmpty()}\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(header.toByteArray() + bytes)
                val response = socket.getInputStream().bufferedReader().readText()
                response.substringBefore("\r\n").split(" ")[1].toInt() to JSONObject(response.substringAfter("\r\n\r\n"))
            }
        }
        try {
            server.start(5000, true)
            val login = JSONObject().put("username", "test-admin").put("password", "Before-password-123")
            val first = request("auth/login", login).second.getString("token")
            val second = request("auth/login", login).second.getString("token")
            assertEquals(400, request("auth/password", JSONObject().put("currentPassword", "wrong").put("newPassword", "After-password-456"), first).first)
            assertEquals(200, request("health", token = first).first)
            val changed = request("auth/password", JSONObject().put("currentPassword", "Before-password-123").put("newPassword", "After-password-456"), first)
            assertEquals(200, changed.first)
            assertEquals(401, request("health", token = first).first)
            assertEquals(401, request("health", token = second).first)
            assertEquals(200, request("health", token = changed.second.getString("token")).first)
            assertNull(accounts.authenticate("test-admin", "Before-password-123"))
            assertNotNull(accounts.authenticate("test-admin", "After-password-456"))
        } finally { server.stop(); directory.deleteRecursively() }
    }
}
