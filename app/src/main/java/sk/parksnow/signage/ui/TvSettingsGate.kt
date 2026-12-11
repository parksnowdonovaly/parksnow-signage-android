package sk.parksnow.signage.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.parksnow.signage.R
import sk.parksnow.signage.auth.TvSettingsAccess

/** PIN and unlock state are intentionally never saved across Activity recreation. */
@Composable
internal fun TvSettingsGate(onDismiss: () -> Unit, onPinCreated: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val access = remember { TvSettingsAccess(context) }
    var configured by remember { mutableStateOf<Boolean?>(null) }
    var unlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try { configured = withContext(Dispatchers.IO) { access.initialized() } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = R.string.tv_unlock_unavailable }
    }
    LaunchedEffect(configured, busy, confirmation) {
        if (configured != null && !busy && !unlocked) focus.requestFocus()
    }
    if (unlocked) { content(); return }
    BackHandler(enabled = configured == true) { onDismiss() }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF101214), contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().verticalScroll(rememberScrollState()).testTag("tv-lock"),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(when {
                    configured == false && confirmation == null -> R.string.tv_pin_setup
                    configured == false -> R.string.tv_pin_confirm
                    else -> R.string.tv_unlock_title
                }), style = MaterialTheme.typography.titleLarge)
                if (configured != null) {
                    OutlinedTextField(pin, { value ->
                        if (!busy && value.length <= 4 && value.all { it in '0'..'9' }) {
                            pin = value
                            if (value.isNotEmpty()) error = null
                            if (value.length == 4) {
                                if (configured == false && confirmation == null) {
                                    confirmation = value
                                    pin = ""
                                } else if (configured == false && value != confirmation) {
                                    confirmation = null; pin = ""; error = R.string.tv_pin_mismatch
                                } else {
                                    busy = true
                                    val creating = configured == false
                                    pin = ""; confirmation = null
                                    scope.launch {
                                        try {
                                            val result = withContext(Dispatchers.Default) {
                                                if (creating) { access.setup(value); TvSettingsAccess.Result.ALLOWED }
                                                else access.unlock(value)
                                            }
                                            when (result) {
                                                TvSettingsAccess.Result.ALLOWED -> {
                                                    configured = true; unlocked = true
                                                    if (creating) onPinCreated()
                                                }
                                                TvSettingsAccess.Result.REJECTED -> error = R.string.tv_unlock_rejected
                                                TvSettingsAccess.Result.LIMITED -> error = R.string.tv_unlock_limited
                                            }
                                        } catch (e: CancellationException) { throw e }
                                        catch (_: Exception) { error = R.string.tv_unlock_unavailable }
                                        finally { busy = false }
                                    }
                                }
                            }
                        }
                    }, singleLine = true, enabled = !busy,
                        label = { Text(stringResource(R.string.tv_pin_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("tv-pin"))
                }
                if (busy) Text(stringResource(R.string.tv_unlock_checking))
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("tv-lock-error")) }
            }
        }
    }
}
