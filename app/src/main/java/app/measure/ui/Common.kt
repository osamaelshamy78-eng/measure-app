package app.measure.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.geometry.formatArea
import app.measure.geometry.formatLength

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = { actions() },
    )
}

@Composable
fun lengthUnitLabel(unit: LengthUnit): String = stringByName("unit_${unit.name}")

@Composable
fun areaUnitLabel(unit: AreaUnit): String = stringByName("unit_${unit.name}")

@Composable
fun modeLabel(type: String): String = stringByName("mode_$type")

@Composable
fun lengthText(m: Double, unit: LengthUnit): String = "${formatLength(m, unit)} ${lengthUnitLabel(unit)}"

@Composable
fun areaText(m2: Double, unit: AreaUnit): String = "${formatArea(m2, unit)} ${areaUnitLabel(unit)}"

@Composable
private fun stringByName(name: String): String {
    val context = LocalContext.current
    val id = context.resources.getIdentifier(name, "string", context.packageName)
    return if (id != 0) context.getString(id) else name
}
