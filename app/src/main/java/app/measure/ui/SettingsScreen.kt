package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.settings.UnitPrefs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(prefs: UnitPrefs, onBack: () -> Unit) {
    var length by remember { mutableStateOf(prefs.lengthUnit) }
    var area by remember { mutableStateOf(prefs.areaUnit) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings_title), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.settings_length_unit), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LengthUnit.entries.forEach { u ->
                    FilterChip(selected = u == length, onClick = { length = u; prefs.lengthUnit = u }, label = { Text(lengthUnitLabel(u)) })
                }
            }
            Text(stringResource(R.string.settings_area_unit), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AreaUnit.entries.forEach { u ->
                    FilterChip(selected = u == area, onClick = { area = u; prefs.areaUnit = u }, label = { Text(areaUnitLabel(u)) })
                }
            }
        }
    }
}
