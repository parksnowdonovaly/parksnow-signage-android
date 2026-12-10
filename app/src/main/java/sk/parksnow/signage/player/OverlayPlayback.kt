package sk.parksnow.signage.player

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.graphics.PixelFormat
import android.widget.FrameLayout
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import sk.parksnow.signage.R
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.maintenance.AppLog

/** Main-thread owned window. No source changes, focus, audio focus, or automatic restart. */
internal object OverlayPlayback {
    private var context: Context? = null
    private var scope: CoroutineScope? = null
    private var window: FrameLayout? = null
    private var manager: WindowManager? = null
    private var playback: PlaybackEngine? = null
    private var watch: Job? = null
    private var startedAt = 0L
    private var awake = false
    private var lastResult = "stopped"
    private val mutableActive = MutableStateFlow(false)
    val active = mutableActive.asStateFlow()

    fun bind(context: Context, scope: CoroutineScope) { this.context = context; this.scope = scope }
    fun unbind() { stop("service_stopped"); context = null; scope = null }

    fun status(context: Context): JSONObject = JSONObject()
        .put("active", window != null).put("permissionGranted", Settings.canDrawOverlays(context))
        .put("windowAttached", window?.isAttachedToWindow == true).put("screenAwake", awake)
        .put("uptimeSeconds", if (window == null) 0 else (SystemClock.elapsedRealtime() - startedAt) / 1000)
        .put("timeLimitSeconds", JSONObject.NULL).put("muted", true)
        .put("visibility", if (window == null) "inactive" else "unverified")
        .put("underlyingPlayback", "unknown").put("result", lastResult)

    fun start(): String {
        val service = context ?: return "overlay_service_unavailable"
        val scope = scope ?: return "overlay_service_unavailable"
        if (!Settings.canDrawOverlays(service)) return "overlay_permission_required"
        if (window != null) return "overlay_started"
        // Opening our own local UI is also a reliable escape route from an existing overlay.
        if (DisplayActions.hasFocus()) return "overlay_open_other_app"
        val power = service.getSystemService(PowerManager::class.java)
        val keyguard = service.getSystemService(KeyguardManager::class.java)
        if (!power.isInteractive || keyguard.isKeyguardLocked) return "overlay_screen_unavailable"
        try {
            val windowContext = if (Build.VERSION.SDK_INT >= 30)
                service.createDisplayContext(service.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(0))
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                else service
            val themed = ContextThemeWrapper(windowContext, R.style.Theme_ParkSnowSignage)
            val wm = themed.getSystemService(WindowManager::class.java)
            val root = LayoutInflater.from(themed).inflate(R.layout.overlay_player, null) as FrameLayout
            // Own pointer events while covering the other app, but keep its keyboard focus.
            // Android can clamp NOT_TOUCHABLE application overlays to alpha 0.8.
            root.isClickable = true
            val params = WindowManager.LayoutParams(
                -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.OPAQUE,
            ).apply {
                alpha = 1f
                title = "ParkSnow playback overlay"
                if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
                if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            wm.addView(root, params)
            window = root
            manager = wm
            playback = PlaybackEngine(themed, root, scope, { awake && window === root }, silent = true,
                onFatalError = { if (window === root) stop("playback_error") }).also {
                it.initialize(); it.start(); awake = true; it.resume()
            }
            startedAt = SystemClock.elapsedRealtime()
            mutableActive.value = true
            lastResult = "overlay_started"
            AppLog.event("overlay_started")
            watch = scope.launch {
                while (isActive && window === root) {
                    delay(500)
                    if (!Settings.canDrawOverlays(service) || !root.isAttachedToWindow) {
                        stop("permission_or_window_lost")
                        break
                    }
                    val available = power.isInteractive && !keyguard.isKeyguardLocked
                    if (available != awake) {
                        awake = available
                        root.visibility = if (available) View.VISIBLE else View.GONE
                        if (available) playback?.resume() else playback?.pause()
                    }
                }
            }
            return lastResult
        } catch (error: RuntimeException) {
            stop("overlay_window_failed")
            AppLog.event("overlay_error", error.javaClass.simpleName)
            return "overlay_window_failed"
        }
    }

    fun stop(reason: String = "manual") {
        watch?.cancel(); watch = null
        val root = window ?: return
        window = null
        mutableActive.value = false
        awake = false
        playback?.stop(); playback = null
        try { manager?.removeViewImmediate(root) } catch (_: IllegalArgumentException) { }
        manager = null
        lastResult = reason
        AppLog.event("overlay_stopped", reason)
    }

    // API threads never access a View directly. No queued start is left after timeout.
    fun request(context: Context, action: String? = null): JSONObject = runBlocking {
        withTimeout(5000) { withContext(Dispatchers.Main) {
            val result = when (action) {
                "start" -> start()
                "stop" -> { stop(); "overlay_stopped" }
                else -> null
            }
            status(context).apply { if (result != null) put("result", result) }
        } }
    }
}
