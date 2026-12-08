package app.measure.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFFFB300)

private val Light = lightColorScheme(
    primary = Color(0xFF1F5F8B),
    secondary = Color(0xFFB26A00),
    tertiary = Accent,
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8CC8F0),
    secondary = Color(0xFFFFC46B),
    tertiary = Accent,
)

@Composable
fun MeasureTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
