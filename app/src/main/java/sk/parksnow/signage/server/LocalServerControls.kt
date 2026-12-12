package sk.parksnow.signage.server

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import sk.parksnow.signage.ui.TvButton as Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import sk.parksnow.signage.R

@Composable
internal fun LocalServerControls() {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("local-server", Context.MODE_PRIVATE) }
    val state by LocalServerService.state.collectAsState()
    var portInput by rememberSaveable {
        mutableStateOf(preferences.getInt("port", LocalServerService.DEFAULT_PORT).toString())
    }
    var showSetupCode by remember(state) { mutableStateOf(false) }
    var showFingerprint by remember(state) { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val validPort = portInput.toIntOrNull()?.takeIf { it in 1024..65535 }
    val startServer: (Int) -> Unit = { port ->
        preferences.edit().putInt("port", port).apply()
        permissionDenied = false
        context.startForegroundService(
            Intent(context, LocalServerService::class.java).putExtra(LocalServerService.EXTRA_PORT, port),
        )
    }

    val requestPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionDenied = needsLocalNetworkPermission(context)
        if (!permissionDenied && validPort != null) startServer(validPort)
    }

    when (val current = state) {
        is LocalServerState.Starting -> Text(stringResource(R.string.server_starting))
        is LocalServerState.Running -> {
            Text(stringResource(R.string.server_listening, current.port))
            if (current.addresses.isNotEmpty()) {
                SelectionContainer {
                    Text(current.addresses.joinToString("\n") { "https://$it:${current.port}" })
                }
            }
            Button(onClick = { showFingerprint = !showFingerprint }) {
                Text(stringResource(R.string.server_fingerprint))
            }
            if (showFingerprint) {
                SelectionContainer { Text(current.fingerprint) }
            }
            if (current.setupCode != null) {
                Button(onClick = { showSetupCode = !showSetupCode }) {
                    Text(stringResource(if (showSetupCode) R.string.server_hide_token else R.string.server_show_token))
                }
                if (showSetupCode) {
                    SelectionContainer {
                        Text(current.setupCode.chunked(3).joinToString(" "),
                            style = MaterialTheme.typography.headlineLarge,
                            fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(stringResource(R.string.server_setup_help))
                }
            }
            sk.parksnow.signage.ui.PasswordRecoveryControls()
            Button(onClick = { context.stopService(Intent(context, LocalServerService::class.java)) }) {
                Text(stringResource(R.string.server_stop))
            }
        }
        LocalServerState.Stopped, is LocalServerState.Error -> {
            if (current is LocalServerState.Error) {
                Text(stringResource(R.string.server_port_error, current.port))
            }
            OutlinedTextField(
                value = portInput,
                onValueChange = { input ->
                    if (input.length <= 5 && input.all { it in '0'..'9' }) portInput = input
                },
                singleLine = true,
                label = { Text(stringResource(R.string.server_port_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = validPort == null,
            )
            if (permissionDenied) {
                Text(stringResource(R.string.server_permission_denied))
            }
            Button(
                enabled = validPort != null,
                onClick = {
                    val port = validPort ?: return@Button
                    val permissions = buildList {
                        if (needsLocalNetworkPermission(context)) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
                        if (Build.VERSION.SDK_INT >= 33 &&
                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (permissions.isEmpty()) startServer(port) else requestPermissions.launch(permissions.toTypedArray())
                },
            ) {
                Text(stringResource(R.string.server_start))
            }
        }
    }
}

private fun needsLocalNetworkPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 37 &&
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
