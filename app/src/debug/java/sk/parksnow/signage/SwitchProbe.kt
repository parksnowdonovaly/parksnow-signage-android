package sk.parksnow.signage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import sk.parksnow.signage.ui.TvButton as Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import sk.parksnow.signage.display.DisplayActions

@Composable
internal fun SwitchTestControls() {
    val context = LocalContext.current
    Button(onClick = {
        SwitchProbe.schedule(context.applicationContext, 30_000L)
        Toast.makeText(context, "Skúška je pripravená. Prejdite na SOURCE → Custom.", Toast.LENGTH_SHORT).show()
    }) {
        Text("Skúsiť spustenie o 30 sekúnd")
    }
}

class SwitchProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "sk.parksnow.signage.debug.PROBE") {
            SwitchProbe.schedule(context.applicationContext, 5_000L)
        }
    }
}

private object SwitchProbe {
    private val handler = Handler(Looper.getMainLooper())
    private var pendingRequest: Runnable? = null

    fun schedule(context: Context, delayMs: Long) {
        pendingRequest?.let(handler::removeCallbacks)
        val request = Runnable probe@{
            pendingRequest = null
            if (DisplayActions.hasFocus()) {
                Log.i(SWITCH_LOG_TAG, "probe skipped: ParkSnow already has focus")
                return@probe
            }
            Log.i(SWITCH_LOG_TAG, "request overlayAllowed=${Settings.canDrawOverlays(context)}")
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                Log.i(SWITCH_LOG_TAG, "startActivity returned; check window focus")
            } catch (error: SecurityException) {
                Log.w(SWITCH_LOG_TAG, "startActivity denied", error)
            }
        }
        pendingRequest = request
        handler.postDelayed(request, delayMs)
        Log.i(SWITCH_LOG_TAG, "probe scheduled delayMs=$delayMs")
    }
}
