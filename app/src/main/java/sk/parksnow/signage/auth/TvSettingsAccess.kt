package sk.parksnow.signage.auth

import android.content.Context

/** Local TV login shares existing administrator credentials, never a universal PIN. */
internal class TvSettingsAccess(context: Context, private val attempts: AttemptLimit = localAttempts) {
    private val accounts = Accounts(context)
    fun initialized() = accounts.initialized()
    fun unlock(username: String, password: String): Result {
        if (!attempts.permit("tv-settings")) return Result.LIMITED
        return if (accounts.authenticate(username, password)?.role == Role.ADMIN) Result.ALLOWED else Result.REJECTED
    }
    enum class Result { ALLOWED, REJECTED, LIMITED }
    companion object { private val localAttempts = AttemptLimit() }
}
