package sk.parksnow.signage.server

import fi.iki.elonen.NanoHTTPD
import sk.parksnow.signage.auth.Account

internal class LocalApiServer(
    port: Int,
    private val authorize: (IHTTPSession) -> Account?,
    private val adminAssets: Map<String, AdminAsset> = emptyMap(),
    private val contentApi: ContentApi? = null,
    private val auth: AuthApi? = null,
    private val display: DisplayApi? = null,
    private val notices: NoticeApi? = null,
    private val maintenance: MaintenanceApi? = null,
    private val device: DeviceApi? = null,
    private val status: () -> String,
) : NanoHTTPD(port) {
    init {
        setAsyncRunner(BoundedConnections())
    }

    override fun serve(session: IHTTPSession): Response {
        adminAssets[session.uri]?.let { asset ->
            if (session.method != Method.GET) {
                return json(Response.Status.METHOD_NOT_ALLOWED, """{"error":"method_not_allowed"}""")
                    .apply { addHeader("Allow", "GET") }
            }
            return newFixedLengthResponse(Response.Status.OK, asset.mime, asset.content.inputStream(), asset.content.size.toLong()).apply {
                closeConnection(true)
                addHeader("Cache-Control", "no-store")
                addHeader("X-Content-Type-Options", "nosniff")
                addHeader("Content-Security-Policy", if (session.uri == "/clock/index.html")
                    ADMIN_POLICY.replace("frame-ancestors 'none'", "frame-ancestors 'self'") else ADMIN_POLICY)
                addHeader("Referrer-Policy", "no-referrer")
            }
        }
        val origin = session.headers["origin"]
        if (origin != null && origin != "https://${session.headers["host"]}") {
            return json(Response.Status.FORBIDDEN, """{"error":"forbidden_origin"}""")
        }
        auth?.publicEndpoint(session)?.let { return it }
        val account = authorize(session)
        if (account == null) {
            return json(Response.Status.UNAUTHORIZED, """{"error":"unauthorized"}""")
                .apply { addHeader("WWW-Authenticate", "Bearer") }
        }
        auth?.protectedEndpoint(session, account)?.let { return it }
        device?.serve(session, account)?.let { return it }
        maintenance?.serve(session, account)?.let { return it }
        display?.serve(session, account)?.let { return it }
        notices?.serve(session)?.let { return it }
        contentApi?.serve(session, account.role)?.let { return it }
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
            "connect-src 'self'; img-src 'self' blob:; font-src 'self'; base-uri 'none'; frame-src 'self'; form-action 'none'; frame-ancestors 'none'"
        const val MAX_CONNECTIONS = 16
        val routes = setOf("/api/v1/health", "/api/v1/status")
    }
}

internal data class AdminAsset(val mime: String, val content: ByteArray)
