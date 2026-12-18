package lk.ac.cmb.ucsc.ugvlecompanion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val UcscLightColorScheme = lightColorScheme(
    primary = Color(0xFF6B1D2F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF9DCE2),
    onPrimaryContainer = Color(0xFF3E0B18),
    secondary = Color(0xFF1F4E79),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E9F8),
    onSecondaryContainer = Color(0xFF0B2A47),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF181C20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181C20),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF444B54),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF410E0B)
)

@Composable
fun UgvleCompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UcscLightColorScheme,
        content = content
    )
}
