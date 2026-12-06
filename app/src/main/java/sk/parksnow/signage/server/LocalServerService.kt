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
import android.util.Base64
import android.util.Log
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import sk.parksnow.signage.MainActivity
import sk.parksnow.signage.R
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.media.LocalMediaStore

internal sealed interface LocalServerState {
    data object Stopped : LocalServerState
    data class Running(val port: Int, val token: String, val addresses: List<String>) : LocalServerState
    data class Error(val port: Int) : LocalServerState
}

class LocalServerService : Service() {
    private var server: LocalApiServer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (server != null) return START_NOT_STICKY

        val port = intent?.getIntExtra(EXTRA_PORT, DEFAULT_PORT) ?: DEFAULT_PORT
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

        val token = ByteArray(32).also(SecureRandom()::nextBytes).let {
            Base64.encodeToString(it, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }
        val appVersion = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        val startedAt = SystemClock.elapsedRealtime()
        val adminAssets = try {
            mapOf(
                "/" to readAdminAsset("index.html", "text/html"),
                "/assets/admin.css" to readAdminAsset("admin.css", "text/css"),
                "/assets/admin.js" to readAdminAsset("admin.js", "text/javascript"),
                "/assets/content.js" to readAdminAsset("content.js", "text/javascript"),
            )
        } catch (error: IOException) {
            Log.e(TAG, "Cannot load bundled administration", error)
            mutableState.value = LocalServerState.Error(port)
            stopSelf()
            return START_NOT_STICKY
        }
        val content = ContentApi(ContentRepository(this), LocalMediaStore(this))
        val listener = LocalApiServer(port, token, adminAssets, content) {
            JSONObject()
                .put("service", "parksnow-signage")
                .put("version", appVersion)
                .put("port", port)
                .put("uptimeSeconds", (SystemClock.elapsedRealtime() - startedAt) / 1000)
                .toString()
        }
        try {
            listener.start(5_000, false)
            server = listener
            mutableState.value = LocalServerState.Running(port, token, ipv4Addresses())
        } catch (error: IOException) {
            listener.stop()
            Log.w(TAG, "Cannot listen on port $port", error)
            mutableState.value = LocalServerState.Error(port)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        server?.stop()
        server = null
        if (mutableState.value is LocalServerState.Running) {
            mutableState.value = LocalServerState.Stopped
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun readAdminAsset(name: String, mime: String): AdminAsset =
        assets.open("admin/$name").bufferedReader(Charsets.UTF_8).use {
            AdminAsset("$mime; charset=utf-8", it.readText())
        }

    private fun notification(port: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.server_title), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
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
        private const val ACTION_STOP = "sk.parksnow.signage.action.STOP_HTTP"
        private const val TAG = "ParkSnowHttp"
        private const val CHANNEL_ID = "parksnow-local-server"
        private const val NOTIFICATION_ID = 8090

        private val mutableState = MutableStateFlow<LocalServerState>(LocalServerState.Stopped)
        val state = mutableState.asStateFlow()
    }
}
