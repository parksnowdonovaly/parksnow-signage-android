package sk.parksnow.signage.server

import fi.iki.elonen.NanoHTTPD
import java.security.MessageDigest

internal class LocalApiServer(
    port: Int,
    token: String,
    private val adminAssets: Map<String, AdminAsset> = emptyMap(),
    private val contentApi: ContentApi? = null,
    private val status: () -> String,
) : NanoHTTPD(port) {
    private val authorization = "Bearer $token".toByteArray(Charsets.UTF_8)

    init {
        setAsyncRunner(BoundedConnections())
    }

    override fun serve(session: IHTTPSession): Response {
        adminAssets[session.uri]?.let { asset ->
            if (session.method != Method.GET) {
                return json(Response.Status.METHOD_NOT_ALLOWED, """{"error":"method_not_allowed"}""")
                    .apply { addHeader("Allow", "GET") }
            }
            return response(Response.Status.OK, asset.mime, asset.content).apply {
                addHeader("Content-Security-Policy", ADMIN_POLICY)
                addHeader("Referrer-Policy", "no-referrer")
            }
        }
        val supplied = session.headers["authorization"]?.toByteArray(Charsets.UTF_8)
        if (supplied == null || !MessageDigest.isEqual(authorization, supplied)) {
            return json(Response.Status.UNAUTHORIZED, """{"error":"unauthorized"}""")
                .apply { addHeader("WWW-Authenticate", "Bearer") }
        }
        contentApi?.serve(session)?.let { return it }
        if (session.uri !in routes) {
            return json(Response.Status.NOT_FOUND, """{"error":"not_found"}""")
        }
        if (session.method != Method.GET) {
            return json(Response.Status.METHOD_NOT_ALLOWED, """{"error":"method_not_allowed"}""")
                .apply { addHeader("Allow", "GET") }
        }
        return when (session.uri) {
            "/api/v1/health" -> json(Response.Status.OK, """{"status":"ok"}""")
            else -> json(Response.Status.OK, status())
        }
    }

    private fun json(status: Response.Status, body: String): Response =
        response(status, "application/json; charset=utf-8", body)

    private fun response(status: Response.Status, mime: String, body: String): Response =
        newFixedLengthResponse(status, mime, body).apply {
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
            closeConnection(true)
        }

    private class BoundedConnections : DefaultAsyncRunner() {
        private var closing = false

        @Synchronized
        override fun exec(handler: ClientHandler) {
            if (closing || running.size >= MAX_CONNECTIONS) {
                handler.close()
            } else {
                super.exec(handler)
            }
        }

        @Synchronized
        override fun closeAll() {
            closing = true
            super.closeAll()
        }
    }

    private companion object {
        const val ADMIN_POLICY = "default-src 'none'; script-src 'self'; style-src 'self'; " +
            "connect-src 'self'; img-src 'self' blob:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
        const val MAX_CONNECTIONS = 16
        val routes = setOf("/api/v1/health", "/api/v1/status")
    }
}

internal data class AdminAsset(val mime: String, val content: String)
