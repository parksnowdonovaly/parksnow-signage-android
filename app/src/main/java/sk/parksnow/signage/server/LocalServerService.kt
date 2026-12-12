package sk.parksnow.signage.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import sk.parksnow.signage.MainActivity
import sk.parksnow.signage.Startup
import sk.parksnow.signage.R
import sk.parksnow.signage.auth.Accounts
import sk.parksnow.signage.auth.SetupCodes
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.content.Notices
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.display.DisplayGate
import sk.parksnow.signage.media.LocalMediaStore

internal sealed interface LocalServerState {
    data object Stopped : LocalServerState
    data class Starting(val port: Int) : LocalServerState
    data class Running(
        val port: Int,
        val setupCode: String?,
        val fingerprint: String,
        val addresses: List<String>,
    ) : LocalServerState
    data class Error(val port: Int) : LocalServerState
}

class LocalServerService : Service() {
    private var server: LocalApiServer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startup: Job? = null

    override fun onCreate() {
        super.onCreate()
        sk.parksnow.signage.player.OverlayPlayback.bind(this, scope)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_OVERLAY) {
            sk.parksnow.signage.player.OverlayPlayback.stop()
            return START_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (server != null || startup?.isActive == true) return START_STICKY

        val savedPort = getSharedPreferences("local-server", MODE_PRIVATE).getInt("port", DEFAULT_PORT)
        val port = intent?.getIntExtra(EXTRA_PORT, savedPort) ?: savedPort
        if (port !in 1024..65535) {
            mutableState.value = LocalServerState.Error(port)
            stopSelf()
            return START_NOT_STICKY
        }

        val foregroundNotification = notification(port)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, foregroundNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, foregroundNotification)
        }

        mutableState.value = LocalServerState.Starting(port)
        startup = scope.launch {
            try {
                startServer(port)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                sk.parksnow.signage.maintenance.AppLog.event("server_error", error.javaClass.simpleName)
                Log.w(TAG, "Cannot start HTTPS server on port $port", error)
                mutableState.value = LocalServerState.Error(port)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private suspend fun startServer(port: Int) {
        sk.parksnow.signage.auth.LocalPasswordRecovery.gate.cancel()
        val accounts = Accounts(this)
        val (tls, setupCode) = withContext(Dispatchers.IO) {
            DeviceTls.load() to (if (accounts.initialized()) null else SetupCodes.create())
        }
        val appVersion = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        val startedAt = SystemClock.elapsedRealtime()
        val adminAssets = mutableMapOf(
            "/" to readAdminAsset("index.html", "text/html"),
            "/assets/space-grotesk.ttf" to readAdminAsset("space-grotesk.ttf", "font/ttf"),
            "/assets/parksnow-logo.svg" to readAdminAsset("parksnow-logo.svg", "image/svg+xml"),
            "/assets/parksnow-logo-dark.svg" to readAdminAsset("parksnow-logo-dark.svg", "image/svg+xml"),
            "/assets/admin.css" to readAdminAsset("admin.css", "text/css"),
            "/notices/notice.css" to AdminAsset("text/css", assets.open("notices/notice.css").use { it.readBytes() }),
            "/assets/announcements.js" to readAdminAsset("announcements.js", "text/javascript"),
            "/assets/admin.js" to readAdminAsset("admin.js", "text/javascript"),
            "/assets/add-content.js" to readAdminAsset("add-content.js", "text/javascript"),
            "/assets/device.js" to readAdminAsset("device.js", "text/javascript"),
            "/assets/maintenance.js" to readAdminAsset("maintenance.js", "text/javascript"),
            "/assets/diagnostics.js" to readAdminAsset("diagnostics.js", "text/javascript"),
            "/assets/content.js" to readAdminAsset("content.js", "text/javascript"),
            "/assets/accounts.js" to readAdminAsset("accounts.js", "text/javascript"),
            "/assets/display.js" to readAdminAsset("display.js", "text/javascript"),
        )
        for ((name, mime) in mapOf("index.html" to "text/html", "clock.css" to "text/css", "clock.js" to "text/javascript",
            "donovaly.jpg" to "image/jpeg", "SpaceGrotesk-VariableFont_wght.woff2" to "font/woff2")) {
            if (name == "donovaly.jpg" && assets.list("clock")?.contains(name) != true) continue
            val bytes = assets.open("clock/$name").use { it.readBytes() }
            adminAssets["/clock/$name"] = AdminAsset(mime, if (name == "index.html")
                bytes.toString(Charsets.UTF_8).replace("file:", "'self'").toByteArray() else bytes)
        }
        adminAssets["/admin/parksnow-logo-dark.svg"] = readAdminAsset("parksnow-logo-dark.svg", "image/svg+xml")
        if (assets.list("admin")?.contains("Neulis-Bold.woff2") == true) {
            adminAssets["/assets/Neulis-Bold.woff2"] = readAdminAsset("Neulis-Bold.woff2", "font/woff2")
        }
        adminAssets["/assets/space-grotesk.ttf"]?.let { adminAssets["/admin/space-grotesk.ttf"] = it }
        adminAssets["/assets/Neulis-Bold.woff2"]?.let { adminAssets["/admin/Neulis-Bold.woff2"] = it }
        val auth = AuthApi(accounts, setupCode, onSetup = ::clearSetupCode)
        val content = ContentApi(ContentRepository(this), LocalMediaStore(this))
        val listener = LocalApiServer(port, auth::authenticate, adminAssets, content, auth, DisplayApi(this), NoticeApi(Notices(this)), MaintenanceApi(this, auth::invalidateSessions), DeviceApi(this)) {
            sk.parksnow.signage.maintenance.Diagnostics(this).snapshot()
                .put("currentMediaTitle", ContentRepository(this).currentTitle(sk.parksnow.signage.maintenance.PlaybackTelemetry.mediaId) ?: JSONObject.NULL)
                .put("deviceName", sk.parksnow.signage.settings.DeviceSettings(this).name)
                .put("player", sk.parksnow.signage.maintenance.PlaybackTelemetry.json())
                .put("service", "parksnow-signage")
                .put("version", appVersion)
                .put("port", port)
                .put("uptimeSeconds", (SystemClock.elapsedRealtime() - startedAt) / 1000)
                .toString()
        }
        val protocols = tls.context.supportedSSLParameters.protocols
            .filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        listener.makeSecure(tls.context.serverSocketFactory, protocols)
        try {
            listener.start(5_000, false)
        } catch (error: IOException) {
            listener.stop()
            throw error
        }
        server = listener
        sk.parksnow.signage.maintenance.AppLog.event("server_started")
        mutableState.value = LocalServerState.Running(port, setupCode, tls.fingerprint, ipv4Addresses())
        if (setupCode != null) {
            scope.launch {
                delay(15 * 60 * 1000L)
                clearSetupCode()
            }
        }
    }

    private fun clearSetupCode() {
        val current = mutableState.value
        if (current is LocalServerState.Running && current.setupCode != null) {
            mutableState.compareAndSet(current, current.copy(setupCode = null))
        }
    }

    override fun onDestroy() {
        sk.parksnow.signage.auth.LocalPasswordRecovery.gate.cancel()
        sk.parksnow.signage.maintenance.AppLog.event("server_stopped")
        DisplayGate.disarm()
        sk.parksnow.signage.display.PowerGate.disarm()
        DisplayActions.cancelParkSnowRequest(this)
        sk.parksnow.signage.player.OverlayPlayback.unbind()
        scope.cancel()
        server?.stop()
        server = null
        if (mutableState.value !is LocalServerState.Error) {
            mutableState.value = LocalServerState.Stopped
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun readAdminAsset(name: String, mime: String): AdminAsset =
        assets.open("admin/$name").use {
            AdminAsset(if (mime.startsWith("text/")) "$mime; charset=utf-8" else mime, it.readBytes())
        }

    private fun notification(port: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.server_title), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(Startup.SHOW_SETTINGS, true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(
            this, 0, Intent(this, LocalServerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_server_notification)
            .setContentTitle(getString(R.string.server_title))
            .setContentText(getString(R.string.server_listening, port))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.overlay_stop),
                PendingIntent.getService(this, 8092, Intent(this, LocalServerService::class.java).setAction(ACTION_STOP_OVERLAY), PendingIntent.FLAG_IMMUTABLE)).build())
            .addAction(Notification.Action.Builder(null, getString(R.string.server_stop), stop).build())
            .build()
    }

    private fun ipv4Addresses(): List<String> = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .distinct()
            .sorted()
    } catch (error: IOException) {
        Log.w(TAG, "Cannot list local addresses", error)
        emptyList()
    }

    internal companion object {
        const val DEFAULT_PORT = 8090
        const val EXTRA_PORT = "sk.parksnow.signage.extra.HTTP_PORT"
        private const val ACTION_STOP_OVERLAY = "sk.parksnow.signage.action.STOP_OVERLAY"
        private const val ACTION_STOP = "sk.parksnow.signage.action.STOP_HTTP"
        private const val TAG = "ParkSnowHttp"
        private const val CHANNEL_ID = "parksnow-local-server"
        private const val NOTIFICATION_ID = 8090

        private val mutableState = MutableStateFlow<LocalServerState>(LocalServerState.Stopped)
        val state = mutableState.asStateFlow()
    }
}
