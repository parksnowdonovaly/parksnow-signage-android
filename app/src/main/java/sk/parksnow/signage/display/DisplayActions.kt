package sk.parksnow.signage.display

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import sk.parksnow.signage.R
import sk.parksnow.signage.player.OfflinePlayerActivity

internal object DisplayGate {
    private val expires = MutableStateFlow(0L)
    val expiresAt = expires.asStateFlow()

    fun arm() {
        expires.value = SystemClock.elapsedRealtime() + 120_000L
    }

    fun disarm() {
        expires.value = 0L
    }

    fun armed() = expires.value > SystemClock.elapsedRealtime()

    fun consume(): Boolean {
        val deadline = expires.value
        return deadline > SystemClock.elapsedRealtime() && expires.compareAndSet(deadline, 0L)
    }
}

internal object PowerGate {
    private val expires = MutableStateFlow(0L)
    val expiresAt = expires.asStateFlow()

    fun arm() {
        expires.value = SystemClock.elapsedRealtime() + 120_000L
    }

    fun disarm() {
        expires.value = 0L
    }

    fun armed() = expires.value > SystemClock.elapsedRealtime()

    fun consume(): Boolean {
        val deadline = expires.value
        return deadline > SystemClock.elapsedRealtime() && expires.compareAndSet(deadline, 0L)
    }
}

internal object DisplayActions {
    private val main = Handler(Looper.getMainLooper())
    private var foreground = WeakReference<Activity>(null)

    /** Called only by ParkSnow activities on the main thread. */
    fun onFocus(activity: Activity, focused: Boolean) {
        if (focused) foreground = WeakReference(activity)
        else if (foreground.get() === activity) foreground.clear()
    }

    fun hasFocus(): Boolean = foreground.get()?.hasWindowFocus() == true

    fun leaveParkSnow() {
        main.post {
            foreground.get()?.takeIf { it.hasWindowFocus() }?.moveTaskToBack(true)
        }
    }

    fun notifyOpenParkSnow(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.display_open_title), NotificationManager.IMPORTANCE_DEFAULT,
        ))
        if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val seconds = context.getSharedPreferences("offline-player", Context.MODE_PRIVATE).getInt("image-seconds", 8)
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, OfflinePlayerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(OfflinePlayerActivity.IMAGE_DURATION_SECONDS, seconds),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_CANCEL_CURRENT,
        )
        manager.notify(NOTIFICATION_ID, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_server_notification)
            .setContentTitle(context.getString(R.string.display_open_title))
            .setContentText(context.getString(R.string.display_open_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(120_000L)
            .build())
        return true
    }

    fun cancelParkSnowRequest(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    private const val CHANNEL = "parksnow-display-request"
    private const val NOTIFICATION_ID = 8091
}
