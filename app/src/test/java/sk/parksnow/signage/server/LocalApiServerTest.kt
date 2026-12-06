package sk.parksnow.signage.server

import java.net.HttpURLConnection
import java.net.URL
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Role

class LocalApiServerTest {
    private val token = "test-token"
    private val status = """{"service":"parksnow-signage"}"""
    private val server = LocalApiServer(0, authorize = { request ->
        if (request.headers["authorization"] == "Bearer $token") Account("test", Role.ADMIN) else null
    }) { status }

    @Before
    fun start() {
        server.start(2_000, true)
    }

    @After
    fun stop() {
        server.stop()
    }

    @Test
    fun rejectsMissingAndIncorrectAuthorization() {
        request("/api/v1/health") {
            assertEquals(401, responseCode)
            assertEquals("Bearer", getHeaderField("WWW-Authenticate"))
            assertEquals("no-store", getHeaderField("Cache-Control"))
        }
        request("/api/v1/status", auth = "Bearer invalid") {
            assertEquals(401, responseCode)
        }
    }

    @Test
    fun servesAuthenticatedJson() {
        request("/api/v1/health", auth = "Bearer $token") {
            assertEquals(200, responseCode)
            assertEquals("""{"status":"ok"}""", inputStream.bufferedReader().use { it.readText() })
        }
        request("/api/v1/status", auth = "Bearer $token") {
            assertEquals(200, responseCode)
            assertEquals(status, inputStream.bufferedReader().use { it.readText() })
        }
    }

    @Test
    fun rejectsUnknownRoutesAndUnsupportedMethods() {
        request("/api/v1/unknown", auth = "Bearer $token") {
            assertEquals(404, responseCode)
        }
        request("/api/v1/status", method = "POST", auth = "Bearer $token") {
            assertEquals(405, responseCode)
            assertEquals("GET", getHeaderField("Allow"))
        }
    }

    private fun request(
        path: String,
        method: String = "GET",
        auth: String? = null,
        verify: HttpURLConnection.() -> Unit,
    ) {
        val connection = URL("http://127.0.0.1:${server.listeningPort}$path").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 2_000
            connection.readTimeout = 2_000
            connection.requestMethod = method
            auth?.let { connection.setRequestProperty("Authorization", it) }
            connection.verify()
        } finally {
            connection.disconnect()
        }
    }
}
