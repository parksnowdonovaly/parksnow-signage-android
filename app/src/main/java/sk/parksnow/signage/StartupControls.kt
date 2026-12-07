package sk.parksnow.signage

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun StartupControls() {
    val context = LocalContext.current
    val settings = remember { Startup.preferences(context) }
    var enabled by remember { mutableStateOf(settings.getBoolean("boot", true)) }
    var unavailable by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = enabled, onCheckedChange = {
            enabled = it
            settings.edit().putBoolean("boot", it).apply()
        })
        Text("Automaticky spustiť po zapnutí Androidu")
    }
    if (enabled && Build.VERSION.SDK_INT >= 29) {
        Text("Pre automatické otvorenie prehrávača povoľte zobrazovanie cez iné aplikácie.")
        Button(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context.packageName)))
            } catch (_: ActivityNotFoundException) {
                unavailable = true
            }
        }) { Text("Povolenie automatického otvorenia") }
        if (unavailable) Text("Toto zariadenie neposkytuje obrazovku oprávnenia. Prehrávač otvorte cez ikonu ParkSnow.")
    }
}
