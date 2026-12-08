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
    val slovak = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "sk"
    var powerConfirming by remember { mutableStateOf(false) }
    val powerExpiry by PowerGate.expiresAt.collectAsState()
    var powerNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(powerExpiry) { powerNow = SystemClock.elapsedRealtime(); if (powerExpiry > powerNow) { delay(powerExpiry - powerNow); powerNow = SystemClock.elapsedRealtime() } }
    Button(onClick = { if (powerExpiry > powerNow) PowerGate.disarm() else powerConfirming = true }) {
        Text(if (powerExpiry > powerNow) { if (slovak) "Zrušiť povolenie napájania" else "Cancel power permission" }
            else { if (slovak) "Povoliť jeden príkaz napájania" else "Allow one power command" })
    }
    if (powerConfirming) AlertDialog(onDismissRequest = { powerConfirming = false },
        title = { Text(if (slovak) "Napájanie obrazovky" else "Display power") },
        text = { Text(if (slovak) "Na dve minúty povolíte jeden príkaz zapnutia alebo vypnutia z webu. Vypnutie môže prerušiť aj QEX a sieťové pripojenie. Majte pripravený ovládač na zapnutie obrazovky."
            else "Allow one on/off command from the web for two minutes. Power off may interrupt QEX and network access. Keep the remote control available to power the display back on.") },
        confirmButton = { TextButton(onClick = { PowerGate.arm(); powerConfirming = false }) { Text(stringResource(R.string.display_confirm)) } },
        dismissButton = { TextButton(onClick = { powerConfirming = false }) { Text(stringResource(android.R.string.cancel)) } })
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
