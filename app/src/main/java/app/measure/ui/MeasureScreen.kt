package app.measure.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.measure.geometry.measure.Mode
import app.measure.settings.UnitPrefs

/** Replaced by the AR screen in the next task. */
@Composable
fun MeasureScreen(mode: Mode, unitPrefs: UnitPrefs, onBack: () -> Unit, onDone: () -> Unit) {
    Text(mode.name)
}
