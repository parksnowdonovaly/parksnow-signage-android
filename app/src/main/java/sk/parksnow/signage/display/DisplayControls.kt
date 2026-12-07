package sk.parksnow.signage.display

import android.os.SystemClock
import androidx.compose.material3.AlertDialog
import sk.parksnow.signage.ui.TvButton as Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import sk.parksnow.signage.R

@Composable
internal fun DisplayControls() {
    var confirming by remember { mutableStateOf(false) }
    val expires by DisplayGate.expiresAt.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(expires) {
        now = SystemClock.elapsedRealtime()
        if (expires > now) {
            delay(expires - now)
            now = SystemClock.elapsedRealtime()
        }
    }
    val armed = expires > now
    Button(onClick = { if (armed) DisplayGate.disarm() else confirming = true }) {
        Text(stringResource(if (armed) R.string.display_disarm else R.string.display_arm))
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.display_arm)) },
            text = { Text(stringResource(R.string.display_arm_explanation)) },
            confirmButton = {
                TextButton(onClick = {
                    DisplayGate.arm()
                    confirming = false
                }) { Text(stringResource(R.string.display_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
