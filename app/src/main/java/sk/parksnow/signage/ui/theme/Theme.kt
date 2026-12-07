package sk.parksnow.signage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ParkSnowColors = darkColorScheme(
    primary = Color(0xFF00BEFF),
    onPrimary = Color(0xFF081D2B),
    secondary = Color(0xFFAEC3D1),
    onSecondary = Color(0xFF081D2B),
    background = Color(0xFF081D2B),
    onBackground = Color(0xFFEDF7FF),
    surface = Color(0xFF0D2434),
    onSurface = Color(0xFFEDF7FF),
    surfaceVariant = Color(0xFF10344D),
    onSurfaceVariant = Color(0xFFAEC3D1),
    outline = Color(0xFF426071),
    outlineVariant = Color(0xFF2B4556),
    error = Color(0xFFFFB5BE),
)

@Composable
fun ParkSnowSignageTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ParkSnowColors, typography = Typography, content = content)
}
