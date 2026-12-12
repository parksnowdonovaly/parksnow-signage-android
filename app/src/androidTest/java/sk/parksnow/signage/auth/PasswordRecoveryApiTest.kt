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
class PasswordRecoveryApiTest {
    @Test fun localRecoveryPreservesAccountsMediaAndPinAndRevokesSessions() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val directory = File(target.cacheDir, "password-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = directory }
        val accounts = Accounts(context)
        accounts.setup("test-admin", "Before-password-123")
        val gate = PasswordRecoveryGate()
        val auth = AuthApi(accounts, null, recovery = gate) { }
        val admin = accounts.list().single()
        accounts.create(admin, "test-editor", "Editor-password-456", Role.EDITOR)
        val pin = File(directory, "tv-settings-pin-v1.json").apply { writeText("unchanged-pin-fixture") }
        val media = File(directory, "retained.mp4").apply { writeText("unchanged-media-fixture") }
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
            val oldToken = request("auth/login", login).second.getString("token")
            val recovery = JSONObject().put("username", "test-admin").put("password", "After-password-456").put("code", "123456")
            assertEquals(403, request("auth/recover", recovery).first)
            assertEquals(401, request("health").first)
            val ticket = gate.begin(admin)
            recovery.put("code", ticket.code).put("username", "test-editor")
            assertEquals(403, request("auth/recover", recovery).first)
            recovery.put("username", "test-admin").put("code", ticket.code.chunked(3).joinToString(" "))
            val result = request("auth/recover", recovery)
            assertEquals(200, result.first)
            assertEquals(401, request("health", token = oldToken).first)
            assertEquals(200, request("health", token = result.second.getString("token")).first)
            assertEquals(403, request("auth/recover", recovery).first)
            assertNull(accounts.authenticate("test-admin", "Before-password-123"))
            assertNotNull(accounts.authenticate("test-admin", "After-password-456"))
            assertNotNull(accounts.authenticate("test-editor", "Editor-password-456"))
            assertEquals(2, accounts.list().size)
            assertEquals("unchanged-pin-fixture", pin.readText())
            assertEquals("unchanged-media-fixture", media.readText())

        } finally { server.stop(); directory.deleteRecursively() }
    }
}
