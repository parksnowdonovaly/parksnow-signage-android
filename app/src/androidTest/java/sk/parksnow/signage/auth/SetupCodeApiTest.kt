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

@RunWith(AndroidJUnit4::class)
class SetupCodeApiTest {
    private class Fixture : AutoCloseable {
        val target = InstrumentationRegistry.getInstrumentation().targetContext.also {
            check(it.packageName == "sk.parksnow.signage.verification")
        }
        val folder = File(target.cacheDir, "setup-${System.nanoTime()}").apply { mkdirs() }
        val context = object : ContextWrapper(target) { override fun getNoBackupFilesDir() = folder }
        val accounts = Accounts(context)
        var time = 0L
        var consumed = false
        val api = AuthApi(accounts, "004207", now = { time }) { consumed = true }
        val server = LocalApiServer(0, api::authenticate, auth = api) { "{}" }.apply { start(5000, true) }
        fun request(path: String, data: JSONObject? = null, token: String? = null): Pair<Int, JSONObject> {
            val bytes = data?.toString()?.toByteArray() ?: ByteArray(0)
            return Socket("127.0.0.1", server.listeningPort).use { socket ->
                socket.soTimeout = 30000
                val header = "${if (data == null) "GET" else "POST"} /api/v1/$path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\nContent-Type: application/json\r\nAuthorization: Bearer ${token.orEmpty()}\r\nContent-Length: ${bytes.size}\r\n\r\n"
                socket.getOutputStream().write(header.toByteArray() + bytes)
                val result = socket.getInputStream().bufferedReader().readText()
                result.substringBefore("\r\n").split(" ")[1].toInt() to JSONObject(result.substringAfter("\r\n\r\n"))
            }
        }
        fun setup(code: String) = request("auth/setup", JSONObject().put("code", code)
            .put("username", "test-admin").put("password", "Test-only-password-456"))
        override fun close() { server.stop(); folder.deleteRecursively() }
    }

    @Test fun numericSetupAcceptsSpacingOnlyOnceAndKeepsLongSessionTokens() {
        Fixture().use { f ->
            assertTrue(f.request("auth/state").second.getBoolean("setupRequired"))
            assertEquals(401, f.setup("004208").first)
            assertFalse(f.accounts.initialized())
            val setup = f.setup(" 004\u00a0207 ")
            assertEquals(201, setup.first)
            assertTrue(f.consumed)
            val token = setup.second.getString("token")
            assertTrue(Regex("[A-Za-z0-9_-]{43}").matches(token))
            assertEquals(200, f.request("health", token = token).first)
            assertEquals(401, f.request("health", token = "004207").first)
            assertEquals(409, f.setup("004207").first)
            assertFalse(f.request("auth/state").second.getBoolean("setupRequired"))
        }
    }

    @Test fun expiredCodeCannotCreateAccount() {
        Fixture().use { f ->
            f.time = 15 * 60 * 1000L
            val response = f.setup("004207")
            assertEquals(403, response.first)
            assertEquals("setup_expired", response.second.getString("error"))
            assertFalse(f.accounts.initialized())
            assertFalse(f.consumed)
        }
    }

    @Test fun repeatedWrongCodesAreRateLimitedEvenWithCorrectCodeNext() {
        Fixture().use { f ->
            repeat(8) { assertEquals(401, f.setup("111111").first) }
            val response = f.setup("004207")
            assertEquals(429, response.first)
            assertEquals("rate_limited", response.second.getString("error"))
            assertFalse(f.accounts.initialized())
        }
    }
}
