package sk.parksnow.signage

import android.app.Application
import sk.parksnow.signage.maintenance.AppLog
import sk.parksnow.signage.maintenance.ConfigurationBackup

class ParkSnowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.initialize(this)
        // Complete an interrupted configuration transaction before any server/player can read it.
        ConfigurationBackup(this).recoverInterrupted()
        AppLog.event("app_started")
    }
}
