package sk.parksnow.signage

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.display.DisplayControls
import sk.parksnow.signage.media.LocalMediaControls
import sk.parksnow.signage.server.LocalServerControls
import sk.parksnow.signage.ui.theme.ParkSnowSignageTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            ParkSnowSignageTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("ParkSnow Signage", style = MaterialTheme.typography.headlineLarge)
                        Text("SOURCE → Custom", style = MaterialTheme.typography.bodyLarge)
                        Button(onClick = { moveTaskToBack(true) }) {
                            Text("Opustiť ParkSnow")
                        }
                        SwitchTestControls()
                        LocalMediaControls(lifecycle)
                        LocalServerControls()
                        DisplayControls()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Log.i(SWITCH_LOG_TAG, "activity resumed")
    }

    override fun onPause() {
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
