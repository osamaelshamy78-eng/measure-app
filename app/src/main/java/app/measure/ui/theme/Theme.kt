package app.measure.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The yellow of a tape measure: measured lines, and the one thing to look at on a screen. */
val Accent = Color(0xFFFFB300)
val OnAccent = Color(0xFF14212B)

private val Light = lightColorScheme(
    primary = Color(0xFF17506F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF14394F),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF8A5A00),
    secondaryContainer = Color(0xFFFFE3A6),
    onSecondaryContainer = Color(0xFF2E1F00),
    tertiary = Accent,
    background = Color(0xFFF2F5F7),
    onBackground = Color(0xFF14212B),
    surface = Color(0xFFF2F5F7),
    onSurface = Color(0xFF14212B),
    onSurfaceVariant = Color(0xFF52626E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF8796A1),
    outlineVariant = Color(0xFFD9E0E5),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8CC8E8),
    onPrimary = Color(0xFF06283A),
    primaryContainer = Color(0xFF1B4A64),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFFFC85C),
    secondaryContainer = Color(0xFF4E3A0C),
    onSecondaryContainer = Color(0xFFFFE3A6),
    tertiary = Accent,
    background = Color(0xFF0E171D),
    onBackground = Color(0xFFE6ECF0),
    surface = Color(0xFF0E171D),
    onSurface = Color(0xFFE6ECF0),
    onSurfaceVariant = Color(0xFFA3B2BD),
    surfaceContainerLowest = Color(0xFF0A1116),
    surfaceContainerLow = Color(0xFF18242C),
    surfaceContainer = Color(0xFF18242C),
    surfaceContainerHigh = Color(0xFF1F2D36),
    surfaceContainerHighest = Color(0xFF1B2831),
    outline = Color(0xFF6E7F8A),
    outlineVariant = Color(0xFF2B3A44),
)

private val Type = Typography().let {
    it.copy(
        headlineMedium = it.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = it.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = it.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}
private val Corners = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp))

@Composable
fun MeasureTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, shapes = Corners, content = content)
}
