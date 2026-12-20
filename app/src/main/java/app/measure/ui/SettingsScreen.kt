package app.measure.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.BuildConfig
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.settings.UnitPrefs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(prefs: UnitPrefs, onBack: () -> Unit) {
    val activity = LocalActivity.current
    var length by remember { mutableStateOf(prefs.lengthUnit) }
    var area by remember { mutableStateOf(prefs.areaUnit) }
    var currency by remember { mutableStateOf(prefs.currency) }
    var tips by remember { mutableStateOf(false) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to stringResource(R.string.language_auto), "ar" to "العربية", "en" to "English").forEach { (code, name) ->
                        FilterChip(prefs.language == code, {
                            if (prefs.language != code) { prefs.language = code; activity?.recreate() }
                        }, { Text(name) })
                    }
                }
            }
            Panel {
                Text(stringResource(R.string.settings_length_unit), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LengthUnit.entries.forEach { u ->
                        FilterChip(u == length, { length = u; prefs.lengthUnit = u }, { Text(lengthUnitLabel(u)) })
                    }
                }
                Text(stringResource(R.string.settings_area_unit), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AreaUnit.entries.forEach { u ->
                        FilterChip(u == area, { area = u; prefs.areaUnit = u }, { Text(areaUnitLabel(u)) })
                    }
                }
            }
            Panel {
                OutlinedTextField(
                    value = currency ?: stringResource(R.string.default_currency),
                    onValueChange = { v -> currency = v.take(8); prefs.currency = v.take(8).ifBlank { null } },
                    label = { Text(stringResource(R.string.settings_currency)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Wide(R.drawable.ic_help, stringResource(R.string.settings_tips), null) { tips = true }
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (tips) TipsDialog { tips = false }
}

@Composable
fun TipsDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.tips_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(R.string.tip_1, R.string.tip_2, R.string.tip_3, R.string.tip_4, R.string.tip_5)
                    .forEachIndexed { i, tip -> Text("${i + 1}. ${stringResource(tip)}") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.tips_ok)) } },
    )
}
