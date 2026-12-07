package sk.parksnow.signage.updates

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.parksnow.signage.R
import sk.parksnow.signage.maintenance.AppLog
import sk.parksnow.signage.maintenance.ConfigurationBackup
import sk.parksnow.signage.ui.TvButton
import sk.parksnow.signage.ui.theme.ParkSnowSignageTheme

internal object InstallCoordinator {
    @Volatile var confirmation: Intent? = null
    fun notify(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("updates", "ParkSnow aktualizácie", NotificationManager.IMPORTANCE_DEFAULT))
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel("updates").importance == NotificationManager.IMPORTANCE_NONE) return false
        val open = PendingIntent.getActivity(context, 8092, Intent(context, UpdateInstallActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(8092, Notification.Builder(context, "updates").setSmallIcon(R.drawable.ic_server_notification)
            .setContentTitle("ParkSnow Signage")
            .setContentText("Aktualizácia je pripravená. Potvrďte inštaláciu na obrazovke.")
            .setContentIntent(open).setAutoCancel(true).build())
        return true
    }

    fun install(context: Context) {
        val manager = UpdateManager.get(context)
        manager.exclusive {
            check(context.packageManager.canRequestPackageInstalls()) { "install_permission" }
            check(manager.status().getString("phase") in listOf("ready", "awaiting_local", "error")) { "update_not_ready" }
            ApkValidation.verify(context, manager.apk, manager.release())
            ConfigurationBackup(context).automatic()
            val installer = context.packageManager.packageInstaller
            // Retry only our own abandoned/interrupted self-update session.
            val settings = context.getSharedPreferences("update-install", Context.MODE_PRIVATE)
            val previous = settings.getInt("session", -1)
            installer.mySessions.firstOrNull { it.sessionId == previous }?.let { installer.abandonSession(it.sessionId) }
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            params.setSize(manager.apk.length())
            if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            val id = installer.createSession(params)
            try {
                check(settings.edit().putInt("session", id).commit())
                installer.openSession(id).use { session ->
                    manager.apk.inputStream().use { input -> session.openWrite("base.apk", 0, manager.apk.length()).use { output ->
                        input.copyTo(output, 65536)
                        session.fsync(output)
                    } }
                    val callback = PendingIntent.getBroadcast(context, id, Intent(context, InstallResultReceiver::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    manager.phase("installing")
                    session.commit(callback.intentSender)
                }
                AppLog.event("update_submitted")
            } catch (error: Exception) {
                installer.abandonSession(id)
                manager.phase("error", "install_failed")
                throw error
            }
        }
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        if (id < 0 || id != context.getSharedPreferences("update-install", Context.MODE_PRIVATE).getInt("session", -2)) return
        val manager = UpdateManager.get(context)
        when (val result = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                InstallCoordinator.confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT)
                manager.phase("awaiting_confirmation")
                InstallCoordinator.notify(context)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                InstallCoordinator.confirmation = null
                manager.phase("installed")
                manager.apk.delete()
                AppLog.event("update_installed")
            }
            else -> {
                InstallCoordinator.confirmation = null
                manager.phase("error", "installer_status_$result")
                AppLog.event("update_install_failed", "status_$result")
            }
        }
    }
}

/** This activity is opened by a local user action, never forced over QEX. */
class UpdateInstallActivity : ComponentActivity() {
    private var foreground = false
    override fun onResume() { super.onResume(); foreground = true }
    override fun onPause() { foreground = false; super.onPause() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = UpdateManager.get(this)
        val english = getSharedPreferences("appearance", MODE_PRIVATE).getString("language", "sk") == "en"
        fun t(sk: String, en: String) = if (english) en else sk
        setContent {
            var status by remember { mutableStateOf(manager.status()) }
            var error by remember { mutableStateOf("") }
            var working by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                while (true) {
                    status = manager.status()
                    if (foreground) InstallCoordinator.confirmation?.let { confirmation ->
                        InstallCoordinator.confirmation = null
                        try { startActivity(confirmation) } catch (_: RuntimeException) { error = t("Systémová inštalácia nie je dostupná.", "System installer is unavailable.") }
                    }
                    delay(500)
                }
            }
            ParkSnowSignageTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(t("Aktualizácia ParkSnow", "ParkSnow update"), style = MaterialTheme.typography.headlineLarge)
                        Text(t("Inštaláciu potvrdíte v systémovom okne Androidu. Konfigurácia sa predtým automaticky zálohuje.",
                            "Confirm installation in the Android system dialog. Configuration is backed up first."))
                        Text(status.optJSONObject("release")?.optString("name") ?: t("Žiadna pripravená aktualizácia", "No update prepared"))
                        Text(when (status.optString("phase")) {
                            "ready", "awaiting_local" -> t("Pripravené na inštaláciu", "Ready to install")
                            "installing" -> t("Pripravuje sa systémová inštalácia…", "Preparing system installation…")
                            "awaiting_confirmation" -> t("Čaká sa na potvrdenie Androidu", "Waiting for Android confirmation")
                            "installed" -> t("Aktualizácia je nainštalovaná", "Update installed")
                            "error" -> t("Android inštaláciu nedokončil. Skontrolujte systémové upozornenie alebo skúste znova.", "Android did not complete installation. Check the system notice or retry.")
                            else -> t("Aktualizáciu najprv stiahnite cez webovú administráciu.", "Download an update through web administration first.")
                        })
                        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                        TvButton(enabled = !working && manager.apk.exists() && status.optString("phase") !in listOf("installing", "awaiting_confirmation"), onClick = {
                            if (!packageManager.canRequestPackageInstalls()) {
                                try { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                                catch (_: RuntimeException) { error = t("Zariadenie neposkytuje toto oprávnenie.", "This device does not offer this permission.") }
                            } else {
                                working = true
                                lifecycleScope.launch {
                                    try { withContext(Dispatchers.IO) { InstallCoordinator.install(this@UpdateInstallActivity) } }
                                    catch (_: Exception) { error = t("Aktualizáciu sa nepodarilo pripraviť. Skontrolujte diagnostiku.", "Could not prepare the update. Check diagnostics.") }
                                    finally { working = false }
                                }
                            }
                        }) { Text(t("Pokračovať v inštalácii", "Continue installation")) }
                        TvButton(onClick = { finish() }) { Text(t("Späť", "Back")) }
                    }
                }
            }
        }
    }
}
