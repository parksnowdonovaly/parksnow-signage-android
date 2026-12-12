package sk.parksnow.signage.ui

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import sk.parksnow.signage.R
import sk.parksnow.signage.auth.Account
import sk.parksnow.signage.auth.Accounts
import sk.parksnow.signage.auth.LocalPasswordRecovery
import sk.parksnow.signage.auth.Role

/** This component is reachable only inside TvSettingsGate after PIN verification. */
@Composable
internal fun PasswordRecoveryControls() {
    val context = LocalContext.current
    var admins by remember { mutableStateOf<List<Account>>(emptyList()) }
    val gate = LocalPasswordRecovery.gate
    val ticket by gate.state.collectAsState()
    LaunchedEffect(context) {
        admins = withContext(Dispatchers.IO) { runCatching { Accounts(context).list().filter { it.role == Role.ADMIN } }.getOrDefault(emptyList()) }
    }
    LaunchedEffect(ticket) {
        ticket?.let { delay((it.expiresAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)); gate.expire(it) }
    }
    for (admin in admins) {
        TvButton(onClick = { gate.begin(admin) }) { Text(stringResource(R.string.recovery_begin, admin.username)) }
    }
    ticket?.let {
        Text(stringResource(R.string.recovery_account, it.username))
        Text(it.code.chunked(3).joinToString(" "), style = MaterialTheme.typography.headlineLarge,
            fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.recovery_help))
        TvButton(onClick = { gate.cancel() }) { Text(stringResource(R.string.recovery_cancel)) }
    }
}
