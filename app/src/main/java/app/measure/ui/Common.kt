package app.measure.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
fun lengthUnitLabel(unit: LengthUnit): String = stringResource(
    when (unit) {
        LengthUnit.MM -> R.string.unit_MM
        LengthUnit.CM -> R.string.unit_CM
        LengthUnit.M -> R.string.unit_M
        LengthUnit.INCH -> R.string.unit_INCH
        LengthUnit.FT -> R.string.unit_FT
    },
)

@Composable
fun areaUnitLabel(unit: AreaUnit): String = stringResource(
    when (unit) {
        AreaUnit.M2 -> R.string.unit_M2
        AreaUnit.CM2 -> R.string.unit_CM2
        AreaUnit.FT2 -> R.string.unit_FT2
        AreaUnit.QIRAT -> R.string.unit_QIRAT
        AreaUnit.FEDDAN -> R.string.unit_FEDDAN
    },
)

/** [type] is a measuring Mode name or a calculator MeasurementType name. */
@Composable
fun modeLabel(type: String): String = when (type) {
    "LENGTH" -> stringResource(R.string.mode_LENGTH)
    "ROOM" -> stringResource(R.string.mode_ROOM)
    "WALL" -> stringResource(R.string.mode_WALL)
    "CALC_RECT" -> stringResource(R.string.mode_CALC_RECT)
    "CALC_TRIANGLE" -> stringResource(R.string.mode_CALC_TRIANGLE)
    "RULER" -> stringResource(R.string.mode_RULER)
    else -> type
}

@Composable
fun lengthText(m: Double, unit: LengthUnit): String = "${formatLength(m, unit)} ${lengthUnitLabel(unit)}"

@Composable
fun areaText(m2: Double, unit: AreaUnit): String = "${formatArea(m2, unit)} ${areaUnitLabel(unit)}"
