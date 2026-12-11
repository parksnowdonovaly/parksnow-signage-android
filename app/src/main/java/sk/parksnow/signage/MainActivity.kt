package sk.parksnow.signage

import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.withResumed
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.parksnow.signage.auth.TvSettingsAccess
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import sk.parksnow.signage.ui.TvSettingsGate
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.ui.TvSettingsScreen
import sk.parksnow.signage.ui.theme.ParkSnowSignageTheme

class MainActivity : ComponentActivity() {
    private var settingsActive by mutableStateOf(false)
    private var settingsGeneration by mutableStateOf(0)
    override fun attachBaseContext(base: Context) {
        val language = base.getSharedPreferences("appearance", Context.MODE_PRIVATE).getString("language", "sk") ?: "sk"
        val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }


    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startPlaybackAndServer()
    }

    private fun startAutomatically() {
        Startup.preferences(this).edit().putBoolean("initialized", true).apply()
        val required = buildList {
            if (!Startup.networkAllowed(this@MainActivity)) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (required.isEmpty()) startPlaybackAndServer() else permissions.launch(required.toTypedArray())
    }

    private fun startPlaybackAndServer() {
        try {
            Startup.server(this)
        } catch (error: RuntimeException) {
            Log.w(SWITCH_LOG_TAG, "Could not automatically start local server", error)
        }
        lifecycleScope.launch {
            val configured = try { withContext(Dispatchers.IO) { TvSettingsAccess(this@MainActivity).initialized() } }
                catch (_: java.io.IOException) { false }
            // First launch collects the local PIN before automatic playback. Corruption stays locked.
            if (configured) lifecycle.withResumed { startActivity(Startup.player(this@MainActivity)) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        settingsGeneration++
        if (!intent.getBooleanExtra(Startup.SHOW_SETTINGS, false)) startAutomatically()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            ParkSnowSignageTheme {
                if (settingsActive) key(settingsGeneration) {
                    TvSettingsGate(
                        onDismiss = { startPlaybackAndServer() },
                        onPinCreated = {
                            if (!intent.getBooleanExtra(Startup.SHOW_SETTINGS, false)) startPlaybackAndServer()
                        },
                    ) {
                        TvSettingsScreen(
                            language = getSharedPreferences("appearance", MODE_PRIVATE).getString("language", "sk") ?: "sk",
                            onLanguage = { language ->
                                getSharedPreferences("appearance", MODE_PRIVATE).edit().putString("language", language).apply()
                                recreate()
                            },
                            onPlay = { startPlaybackAndServer() },
                            onExit = { moveTaskToBack(true) },
                        )
                    }
                }
            }
        }
        if (savedInstanceState == null && !intent.getBooleanExtra(Startup.SHOW_SETTINGS, false)) {
            startAutomatically()
        }
    }

    override fun onResume() {
        super.onResume()
        settingsActive = true
        sk.parksnow.signage.player.OverlayPlayback.stop("local_settings")
        Log.i(SWITCH_LOG_TAG, "activity resumed")
    }

    override fun onPause() {
        settingsActive = false
        settingsGeneration++
        super.onPause()
        Log.i(SWITCH_LOG_TAG, "activity paused")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        DisplayActions.onFocus(this, hasFocus)
        Log.i(SWITCH_LOG_TAG, "window focus=$hasFocus")
    }
}

internal const val SWITCH_LOG_TAG = "ParkSnowSwitch"
