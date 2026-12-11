package sk.parksnow.signage.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.parksnow.signage.R
import sk.parksnow.signage.auth.TvSettingsAccess
import sk.parksnow.signage.server.LocalServerService
import sk.parksnow.signage.server.LocalServerState

/** Not saveable: leaving/recreating the Activity requires a fresh login. */
@Composable
internal fun TvSettingsGate(onPlay: () -> Unit, onExit: () -> Unit, onStartServer: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val access = remember { TvSettingsAccess(context) }
    var configured by remember { mutableStateOf<Boolean?>(null) }
    var unlocked by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val server by LocalServerService.state.collectAsState()
    LaunchedEffect(Unit) {
        while (configured != true) {
            try { configured = withContext(Dispatchers.IO) { access.initialized() }; error = null }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = R.string.tv_unlock_unavailable }
            if (configured != true) delay(2000)
        }
    }
    LaunchedEffect(configured) { if (configured == true) focus.requestFocus() }
    if (unlocked) { content(); return }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).testTag("tv-lock"),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.parksnow_logo), "Park Snow Donovaly", Modifier.height(48.dp))
                Text(stringResource(if (configured == false) R.string.tv_unlock_setup else R.string.tv_unlock_title),
                    style = MaterialTheme.typography.headlineMedium)
                when (configured) {
                    true -> {
                        Text(stringResource(R.string.tv_unlock_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(username, { if (it.length <= 32) username = it }, singleLine = true,
                            enabled = !busy, label = { Text(stringResource(R.string.tv_unlock_username)) },
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("tv-username"))
                        OutlinedTextField(password, { if (it.length <= 128) password = it }, singleLine = true,
                            enabled = !busy, label = { Text(stringResource(R.string.tv_unlock_password)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth().testTag("tv-password"))
                        TvButton(onClick = {
                            busy = true; error = null
                            val name = username; val secret = password; password = ""
                            scope.launch {
                                try {
                                    when (withContext(Dispatchers.Default) { access.unlock(name, secret) }) {
                                        TvSettingsAccess.Result.ALLOWED -> unlocked = true
                                        TvSettingsAccess.Result.REJECTED -> error = R.string.tv_unlock_rejected
                                        TvSettingsAccess.Result.LIMITED -> error = R.string.tv_unlock_limited
                                    }
                                } catch (e: CancellationException) { throw e }
                                catch (_: Exception) { error = R.string.tv_unlock_unavailable }
                                finally { busy = false }
                            }
                        }, enabled = !busy && username.isNotBlank() && password.isNotEmpty(), primary = true,
                            modifier = Modifier.testTag("tv-unlock")) {
                            Text(stringResource(if (busy) R.string.tv_unlock_checking else R.string.tv_unlock_action))
                        }
                    }
                    false -> {
                        Text(stringResource(R.string.tv_unlock_setup_help))
                        val running = server as? LocalServerState.Running
                        if (running != null) {
                            Text(running.addresses.joinToString("\n") { "https://$it:${running.port}" })
                            Text(stringResource(R.string.tv_unlock_setup_code, running.setupCode ?: "—"))
                        } else TvButton(onClick = onStartServer) { Text(stringResource(R.string.tv_unlock_start_server)) }
                    }
                    null -> if (error == null) CircularProgressIndicator()
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("tv-lock-error")) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvButton(onClick = onPlay) { Text(stringResource(R.string.tv_play)) }
                    TvButton(onClick = onExit) { Text(stringResource(R.string.tv_exit)) }
                }
            }
        }
    }
}
