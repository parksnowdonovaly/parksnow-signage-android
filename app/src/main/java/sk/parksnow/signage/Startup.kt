package sk.parksnow.signage

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.player.OfflinePlayerActivity
import sk.parksnow.signage.server.LocalServerService

internal object Startup {
    const val SHOW_SETTINGS = "sk.parksnow.signage.extra.SHOW_SETTINGS"
    fun preferences(context: Context) = context.getSharedPreferences("startup", Context.MODE_PRIVATE)

    fun networkAllowed(context: Context) = Build.VERSION.SDK_INT < 37 ||
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

    fun server(context: Context) {
        if (!networkAllowed(context)) return
        val port = context.getSharedPreferences("local-server", Context.MODE_PRIVATE)
            .getInt("port", LocalServerService.DEFAULT_PORT)
        context.startForegroundService(Intent(context, LocalServerService::class.java)
            .putExtra(LocalServerService.EXTRA_PORT, port))
    }

    fun player(context: Context) = Intent(context, OfflinePlayerActivity::class.java)
        .putExtra(OfflinePlayerActivity.IMAGE_DURATION_SECONDS,
            context.getSharedPreferences("offline-player", Context.MODE_PRIVATE).getInt("image-seconds", 8))
}

class StartupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // Restore administration after a confirmed self-update. Do not take the screen from QEX.
            if (Startup.preferences(context).getBoolean("initialized", false)) {
                try { Startup.server(context) }
                catch (error: RuntimeException) { Log.w("ParkSnowStartup", "Could not restart server after update", error) }
            }
            return
        }
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = Startup.preferences(context)
        if (!settings.getBoolean("initialized", false) || !settings.getBoolean("boot", true)) return
        try {
            Startup.server(context)
        } catch (error: RuntimeException) {
            Log.w("ParkSnowStartup", "Android could not start the server after boot", error)
        }
        // A single boot request. Manual source changes are respected for the rest of the session.
        if (Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(context)) {
            try {
                context.startActivity(Startup.player(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (error: RuntimeException) {
                Log.w("ParkSnowStartup", "Android could not open playback after boot", error)
                DisplayActions.notifyOpenParkSnow(context)
            }
        } else {
            DisplayActions.notifyOpenParkSnow(context)
        }
    }
}
