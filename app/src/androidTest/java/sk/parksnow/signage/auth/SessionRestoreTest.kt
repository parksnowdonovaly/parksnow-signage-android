package sk.parksnow.signage.auth

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import sk.parksnow.signage.server.AuthApi
import sk.parksnow.signage.server.LocalApiServer
import java.io.File
import java.net.Socket
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SessionRestoreTest {
    @Test fun restoredIdentityComesFromServerAndExpiredOrRevokedSessionsAreRejected() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("sk.parksnow.signage.verification", target.packageName)
        val directory = File(target.cacheDir, "session-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = directory }
        val accounts = Accounts(context)
        val owner = accounts.setup("test-admin", "Password-for-test-123")
        accounts.create(owner, "test-editor", "Password-for-test-123", Role.EDITOR)
        var clock = 0L
        val auth = AuthApi(accounts, null, now = { clock }) { }
        val server = LocalApiServer(0, auth::authenticate, auth = auth) { "{}" }
        fun request(path: String, method: String = "GET", token: String = "", data: JSONObject? = null): Pair<Int, JSONObject> {
            val bytes = data?.toString()?.toByteArray() ?: ByteArray(0)
            return Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val header = "$method /api/v1/auth/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nAuthorization: Bearer $token\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(header.toByteArray() + bytes)
                val result = socket.getInputStream().bufferedReader().readText()
                result.substringBefore("\r\n").split(" ")[1].toInt() to JSONObject(result.substringAfter("\r\n\r\n"))
            }
        }
        fun login(name: String): String {
            val result = request("login", "POST", data = JSONObject().put("username", name).put("password", "Password-for-test-123"))
            assertEquals(200, result.first)
            return result.second.getString("token")
        }
        try {
            server.start(5000, true)
            assertEquals(401, request("session").first)
            val admin = login("test-admin")
            val editor = login("test-editor")
            val identity = request("session", token = editor)
            assertEquals(200, identity.first)
            assertEquals("EDITOR", identity.second.getJSONObject("user").getString("role"))
            assertFalse(identity.second.has("token"))
            assertEquals("ADMIN", request("session", token = admin).second.getJSONObject("user").getString("role"))
            assertEquals(405, request("session", "POST", editor).first)
            assertEquals(200, request("logout", "POST", editor).first)
            assertEquals(401, request("session", token = editor).first)
            val changed = request("password", "POST", admin, JSONObject().put("currentPassword", "Password-for-test-123").put("newPassword", "Changed-password-123"))
            assertEquals(200, changed.first)
            assertEquals(401, request("session", token = admin).first)
            val fresh = changed.second.getString("token")
            assertEquals(200, request("session", token = fresh).first)
            clock += TimeUnit.MINUTES.toMillis(30)
            assertEquals(401, request("session", token = fresh).first)
        } finally { server.stop(); directory.deleteRecursively() }
    }

    @Test fun activityCannotExtendSessionPastEightHours() {
        var clock = 0L
        val sessions = Sessions { clock }
        val account = Account("test-editor", Role.EDITOR)
        val token = sessions.open(account)
        repeat(31) {
            clock += TimeUnit.MINUTES.toMillis(15)
            assertEquals(account, sessions.find(token))
        }
        clock += TimeUnit.MINUTES.toMillis(15)
        assertNull(sessions.find(token))
    }
}
