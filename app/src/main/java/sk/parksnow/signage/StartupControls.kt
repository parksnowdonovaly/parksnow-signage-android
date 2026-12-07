package sk.parksnow.signage

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import sk.parksnow.signage.ui.TvButton

@Composable
internal fun StartupControls() {
    val context = LocalContext.current
    val settings = remember { Startup.preferences(context) }
    var enabled by remember { mutableStateOf(settings.getBoolean("boot", true)) }
    var unavailable by remember { mutableStateOf(false) }
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlayAllowed = Settings.canDrawOverlays(context)
    }
    TvButton(
        onClick = {
            enabled = !enabled
            settings.edit().putBoolean("boot", enabled).apply()
        },
        modifier = Modifier.fillMaxWidth().semantics {
            role = Role.Switch
            toggleableState = ToggleableState(enabled)
        },
    ) {
        Text(stringResource(R.string.tv_boot_enabled), Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = null)
    }
    if (enabled && Build.VERSION.SDK_INT >= 29) {
        Text(stringResource(if (overlayAllowed) R.string.tv_overlay_allowed else R.string.tv_overlay_help))
        TvButton(onClick = {
            try {
                permissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context.packageName)))
            } catch (_: ActivityNotFoundException) {
                unavailable = true
            }
        }) { Text(stringResource(R.string.tv_overlay_settings)) }
        if (unavailable) Text(stringResource(R.string.tv_overlay_unavailable))
    }
}
