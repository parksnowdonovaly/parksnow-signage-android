package sk.parksnow.signage.server

import android.os.SystemClock
import android.util.Log
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import java.io.EOFException
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.AccountConflict
import sk.parksnow.signage.auth.Accounts
import sk.parksnow.signage.auth.AlreadyConfigured
import sk.parksnow.signage.auth.AttemptLimit
import sk.parksnow.signage.auth.Role
import sk.parksnow.signage.auth.Sessions
import sk.parksnow.signage.auth.SetupCodes

internal class AuthApi(
    private val accounts: Accounts,
    setupCode: String?,
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
    private val recovery: sk.parksnow.signage.auth.PasswordRecoveryGate = sk.parksnow.signage.auth.LocalPasswordRecovery.gate,
    private val onSetup: () -> Unit,
) {
    private val sessions = Sessions(now)
    private val attempts = AttemptLimit()
    private val recoveryAttempts = AttemptLimit()
    private val passwordSlots = Semaphore(2)
    private val accountChanges = sk.parksnow.signage.maintenance.ConfigurationLock.monitor
    fun invalidateSessions() { sessions.clear() }
    private val setupExpires = now() + TimeUnit.MINUTES.toMillis(15)
    @Volatile private var code = setupCode

    fun authenticate(request: IHTTPSession): Account? = bearer(request)?.let(sessions::find)

    fun publicEndpoint(request: IHTTPSession): Response? = safely {
        when (request.uri) {
            STATE -> {
                if (request.method != Method.GET) return@safely methods("GET")
                json(Status.OK, JSONObject().put("setupRequired", !accounts.initialized()))
            }
            SETUP, LOGIN, RECOVER -> {
                if (request.method != Method.POST) return@safely methods("POST")
                if (!(if (request.uri == RECOVER) recoveryAttempts else attempts).permit(request.remoteIpAddress)) return@safely limited()
                val input = body(request)
                when (request.uri) { SETUP -> setup(input); RECOVER -> recover(input); else -> login(input) }
            }
            else -> null
        }
    }

    fun protectedEndpoint(request: IHTTPSession, actor: Account): Response? = safely {
        when (request.uri) {
            "/api/v1/auth/session" -> {
                if (request.method != Method.GET) return@safely methods("GET")
                json(Status.OK, JSONObject().put("user", actor.json()))
            }
            "/api/v1/auth/logout" -> {
                if (request.method != Method.POST) return@safely methods("POST")
                bearer(request)?.let(sessions::close)
                json(Status.OK, JSONObject().put("signedOut", true))
            }
            "/api/v1/auth/password" -> {
                if (request.method != Method.POST) return@safely methods("POST")
                if (!attempts.permit(request.remoteIpAddress)) return@safely limited()
                withPasswordSlot {
                    val input = body(request)
                    synchronized(accountChanges) {
                        if (accounts.authenticate(actor.username, input.text("currentPassword")) != actor)
                            return@synchronized problem(Status.BAD_REQUEST, "invalid_credentials")
                        accounts.changePassword(actor, input.text("newPassword"))
                        sessions.revoke(actor.username)
                        session(Status.OK, actor)
                    }
                }
            }
            "/api/v1/users" -> {
                if (actor.role != Role.ADMIN) return@safely problem(Status.FORBIDDEN, "forbidden")
                when (request.method) {
                    Method.GET -> json(Status.OK, JSONObject().put("users", JSONArray(accounts.list().map { it.json() })))
                    Method.POST -> withPasswordSlot {
                        val input = body(request)
                        val account = synchronized(accountChanges) {
                            accounts.create(actor, input.text("username"), input.text("password"), Role.valueOf(input.text("role")))
                        }
                        json(Status.CREATED, account.json())
                    }
                    Method.DELETE -> {
                        val username = body(request).text("username")
                        synchronized(accountChanges) {
                            sessions.revoke(accounts.remove(actor, username))
                        }
                        json(Status.OK, JSONObject().put("deleted", true))
                    }
                    else -> methods("GET, POST, DELETE")
                }
            }
            else -> null
        }
    }

    private fun setup(input: JSONObject): Response = withPasswordSlot {
        synchronized(accountChanges) {
            if (accounts.initialized()) throw AlreadyConfigured()
            val expected = code
            if (expected == null || now() >= setupExpires) {
                return@synchronized problem(Status.FORBIDDEN, "setup_expired")
            }
            val supplied = SetupCodes.normalize(input.text("code"))
            if (supplied == null || !MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), supplied.toByteArray(Charsets.UTF_8))) {
                return@synchronized problem(Status.UNAUTHORIZED, "invalid_setup_code")
            }
            val account = accounts.setup(input.text("username"), input.text("password"))
            code = null
            onSetup()
            session(Status.CREATED, account)
        }
    }

    private fun recover(input: JSONObject): Response = withPasswordSlot {
        synchronized(accountChanges) {
            val password = input.text("password")
            require(password.length in 12..128 && password.isNotBlank())
            val username = input.text("username").trim().lowercase(java.util.Locale.ROOT)
            if (!recovery.consume(username, input.text("code")))
                return@synchronized problem(Status.FORBIDDEN, "recovery_unavailable")
            val admin = accounts.list().firstOrNull { it.username == username && it.role == Role.ADMIN }
                ?: return@synchronized problem(Status.FORBIDDEN, "recovery_unavailable")
            accounts.changePassword(admin, password)
            sessions.clear()
            sk.parksnow.signage.maintenance.AppLog.event("admin_password_recovered")
            session(Status.OK, admin)
        }
    }

    private fun login(input: JSONObject): Response = withPasswordSlot {
        synchronized(accountChanges) {
            val username = input.text("username")
            val password = input.text("password")
            val account = accounts.authenticate(username, password)
                ?: return@synchronized problem(Status.UNAUTHORIZED, "invalid_credentials")
            session(Status.OK, account)
        }
    }

    private fun session(status: Status, account: Account) =
        json(status, JSONObject().put("token", sessions.open(account)).put("user", account.json()))

    private fun withPasswordSlot(action: () -> Response): Response {
        if (!passwordSlots.tryAcquire()) return problem(Status.TOO_MANY_REQUESTS, "auth_busy")
        return try {
            action()
        } finally {
            passwordSlots.release()
        }
    }

    private fun safely(action: () -> Response?): Response? = try {
        action()
    } catch (error: AuthRequestError) {
        problem(error.status, error.code)
    } catch (_: AlreadyConfigured) {
        problem(Status.CONFLICT, "already_configured")
    } catch (_: AccountConflict) {
        problem(Status.CONFLICT, "account_conflict")
    } catch (_: IllegalArgumentException) {
        problem(Status.BAD_REQUEST, "invalid_account")
    } catch (_: JSONException) {
        problem(Status.BAD_REQUEST, "invalid_input")
    } catch (_: EOFException) {
        problem(Status.BAD_REQUEST, "incomplete_body")
    } catch (error: IOException) {
        Log.w("ParkSnowAuth", "Account request failed", error)
        problem(Status.INTERNAL_ERROR, "storage_error")
    }

    private fun body(request: IHTTPSession): JSONObject {
        val contentType = request.headers["content-type"]?.substringBefore(';')?.trim()
        if (!contentType.equals("application/json", ignoreCase = true) ||
            request.headers.containsKey("transfer-encoding")
        ) throw AuthRequestError(Status.BAD_REQUEST, "invalid_input")

        val length = request.headers["content-length"]?.toIntOrNull()?.takeIf { it in 1..8192 }
            ?: throw AuthRequestError(Status.BAD_REQUEST, "invalid_input")
        val bytes = ByteArray(length)
        try {
            var position = 0
            while (position < length) {
                val count = request.inputStream.read(bytes, position, length - position)
                if (count < 0) throw EOFException()
                position += count
            }
            return JSONObject(bytes.toString(Charsets.UTF_8))
        } finally {
            bytes.fill(0)
        }
    }

    private fun bearer(request: IHTTPSession): String? {
        val header = request.headers["authorization"] ?: return null
        if (!header.startsWith("Bearer ")) return null
        return header.substring(7).takeIf { TOKEN.matches(it) }
    }

    private fun JSONObject.text(key: String) = get(key) as? String ?: throw JSONException("Expected string")

    private fun limited() = problem(Status.TOO_MANY_REQUESTS, "rate_limited")
        .apply { addHeader("Retry-After", "300") }

    private fun methods(allow: String) = problem(Status.METHOD_NOT_ALLOWED, "method_not_allowed")
        .apply { addHeader("Allow", allow) }

    private fun problem(status: Status, code: String) = json(status, JSONObject().put("error", code))

    private fun json(status: Status, data: JSONObject) =
        NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", data.toString()).apply {
            closeConnection(true)
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }

    private class AuthRequestError(val status: Status, val code: String) : IOException()

    companion object {
        private const val STATE = "/api/v1/auth/state"
        private const val SETUP = "/api/v1/auth/setup"
        private const val LOGIN = "/api/v1/auth/login"
        private const val RECOVER = "/api/v1/auth/recover"
        private val TOKEN = Regex("[A-Za-z0-9_-]{43}")
    }
}
