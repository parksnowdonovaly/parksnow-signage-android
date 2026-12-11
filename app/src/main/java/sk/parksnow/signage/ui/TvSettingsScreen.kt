package sk.parksnow.signage.ui

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import sk.parksnow.signage.R
import sk.parksnow.signage.StartupControls
import sk.parksnow.signage.SwitchTestControls
import sk.parksnow.signage.display.DisplayControls
import sk.parksnow.signage.media.LocalMediaControls
import sk.parksnow.signage.server.LocalServerControls
import sk.parksnow.signage.server.LocalServerService
import sk.parksnow.signage.server.LocalServerState

private enum class SettingsSection(@StringRes val title: Int, @StringRes val help: Int) {
    OVERVIEW(R.string.tv_overview, R.string.tv_overview_help),
    PLAYBACK(R.string.tv_playback, R.string.tv_playback_help),
    SERVER(R.string.tv_server, R.string.tv_server_help),
    STARTUP(R.string.tv_startup, R.string.tv_startup_help),
    DISPLAY(R.string.tv_display, R.string.tv_display_help),
    UPDATES(R.string.tv_updates, R.string.tv_updates_help),
}

@Composable
internal fun TvSettingsScreen(
    lifecycle: Lifecycle,
    language: String,
    onLanguage: (String) -> Unit,
    onPlay: () -> Unit,
    onExit: () -> Unit,
) {
    var section by rememberSaveable { mutableStateOf(SettingsSection.OVERVIEW) }
    val initialFocus = remember { FocusRequester() }
    val state by LocalServerService.state.collectAsState()
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize().testTag("tv-settings"), color = colors.background) {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(
                Modifier.width(204.dp).fillMaxHeight().focusGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Image(painterResource(R.drawable.parksnow_logo), "Park Snow Donovaly",
                    Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 8.dp))
                Text("ParkSnow Signage", Modifier.padding(start = 8.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingsSection.entries.forEach { item ->
                    TvButton(
                        onClick = { section = item },
                        modifier = Modifier.fillMaxWidth().then(
                            if (item == section) Modifier.focusRequester(initialFocus) else Modifier),
                        selected = section == item,
                    ) { Text(stringResource(item.title), Modifier.fillMaxWidth()) }
                }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvButton(onClick = { onLanguage("sk") }, selected = language == "sk", modifier = Modifier.weight(1f)) { Text("SK") }
                    TvButton(onClick = { onLanguage("en") }, selected = language == "en", modifier = Modifier.weight(1f)) { Text("EN") }
                }
                TvButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.tv_exit))
                }
                Text("Timotej Kozaňák", Modifier.padding(start = 8.dp, top = 8.dp),
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(section.title), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(section.help), color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    TvButton(onClick = onPlay, primary = true) { Text(stringResource(R.string.tv_play)) }
                }
                HorizontalDivider(color = colors.outlineVariant)
                key(section) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (section) {
                            SettingsSection.OVERVIEW -> {
                                SettingsCard {
                                    Text(stringResource(R.string.tv_server), style = MaterialTheme.typography.titleLarge)
                                    Text(stringResource(when (state) {
                                        is LocalServerState.Running -> R.string.tv_server_running
                                        is LocalServerState.Starting -> R.string.server_starting
                                        is LocalServerState.Error -> R.string.tv_server_error
                                        else -> R.string.tv_server_stopped
                                    }), color = if (state is LocalServerState.Error) colors.error else colors.primary)
                                    val running = state as? LocalServerState.Running
                                    if (running != null) {
                                        Text(running.addresses.joinToString("\n") { "https://$it:${running.port}" }
                                            .ifEmpty { stringResource(R.string.tv_wait_network) },
                                            style = MaterialTheme.typography.titleMedium)
                                    }
                                    TvButton(onClick = { section = SettingsSection.SERVER }) {
                                        Text(stringResource(R.string.tv_server_manage))
                                    }
                                }
                                SettingsCard {
                                    Text(stringResource(R.string.tv_device), style = MaterialTheme.typography.titleLarge)
                                    Text("${Build.MANUFACTURER} ${Build.MODEL}", style = MaterialTheme.typography.bodyLarge)
                                    Text("Android ${Build.VERSION.RELEASE}", color = colors.onSurfaceVariant)
                                }
                            }
                            SettingsSection.UPDATES -> SettingsCard {
                                val context = androidx.compose.ui.platform.LocalContext.current
                                Text(stringResource(R.string.tv_updates_help))
                                TvButton(onClick = { context.startActivity(android.content.Intent(context, sk.parksnow.signage.updates.UpdateInstallActivity::class.java)) }) {
                                    Text(stringResource(R.string.tv_update_install))
                                }
                            }
                            SettingsSection.PLAYBACK -> SettingsCard { LocalMediaControls(lifecycle) }
                            SettingsSection.SERVER -> SettingsCard { LocalServerControls() }
                            SettingsSection.STARTUP -> SettingsCard { StartupControls() }
                            SettingsSection.DISPLAY -> {
                                SettingsCard {
                                    Text(stringResource(R.string.tv_qex_return), style = MaterialTheme.typography.titleLarge)
                                    Text("SOURCE → Custom", color = colors.primary, style = MaterialTheme.typography.titleMedium)
                                    DisplayControls()
                                }
                                SwitchTestControls()
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { initialFocus.requestFocus() }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}
