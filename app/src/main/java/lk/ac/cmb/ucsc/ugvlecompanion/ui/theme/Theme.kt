package lk.ac.cmb.ucsc.ugvlecompanion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val UcscMaroon = Color(0xFF751423)
val UcscVerifiedGreen = Color(0xFF1B7A43)
val UcscCardBorder = Color(0xFFE5E7EB)

private val UcscLightColorScheme = lightColorScheme(
    primary = UcscMaroon,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF9DCE2),
    onPrimaryContainer = Color(0xFF3E0B18),
    secondary = Color(0xFF1F4E79),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E9F8),
    onSecondaryContainer = Color(0xFF0B2A47),
    background = Color(0xFFF3F4F6),
    onBackground = Color(0xFF181C20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181C20),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF525866),
    outline = Color(0xFFD0D5DD),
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
