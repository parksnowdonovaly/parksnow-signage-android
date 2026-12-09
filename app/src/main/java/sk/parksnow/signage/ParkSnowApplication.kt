package sk.parksnow.signage

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import sk.parksnow.signage.maintenance.AppLog
import sk.parksnow.signage.maintenance.ConfigurationBackup

class ParkSnowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.initialize(this)
        // Complete an interrupted configuration transaction before any server/player can read it.
        ConfigurationBackup(this).recoverInterrupted()
        AppLog.event("app_started")
        CoroutineScope(Dispatchers.IO).launch {
            try { sk.parksnow.signage.media.LocalMediaStore(this@ParkSnowApplication).cleanupInterruptedUploads() }
            catch (_: Exception) { AppLog.event("upload_cleanup_deferred") }
        }
    }
}
