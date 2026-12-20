package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.geometry.formatCm
import app.measure.geometry.formatMm
import app.measure.geometry.measure.Warning

/** Sides, total and area, shared by the result screen and a saved measurement. */
@Composable
fun MeasurementDetails(
    type: String,
    segmentsM: List<Double>,
    totalM: Double,
    areaM2: Double?,
    assumedRectangle: Boolean,
    warning: Warning?,
    lengthUnit: LengthUnit,
    areaUnit: AreaUnit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(modeLabel(type), style = MaterialTheme.typography.titleMedium)
        if (type == "RULER") {
            val mm = totalM * 1000
            Line(
                stringResource(R.string.result_length),
                "${formatMm(mm)} ${stringResource(R.string.unit_mm_short)}  (${formatCm(mm)} ${stringResource(R.string.unit_cm_short)})",
                big = true,
            )
            return@Column
        }
        segmentsM.forEachIndexed { i, s ->
            val label = when {
                type == "WALL" && i == 0 -> stringResource(R.string.result_width)
                type == "WALL" && i == 1 -> stringResource(R.string.result_height)
                else -> stringResource(R.string.result_side, i + 1)
            }
            Line(label, lengthText(s, lengthUnit))
        }
        if (segmentsM.size > 1 && type != "WALL") {
            HorizontalDivider()
            val totalLabel = if (areaM2 != null && !assumedRectangle) R.string.result_perimeter else R.string.result_total
            Line(stringResource(totalLabel), lengthText(totalM, lengthUnit))
        }
        if (areaM2 != null) {
            HorizontalDivider()
            Line(stringResource(R.string.result_area), areaText(areaM2, areaUnit), big = true)
            if (assumedRectangle) Text(stringResource(R.string.result_assumed_rectangle), style = MaterialTheme.typography.bodySmall)
        }
        if (warning == Warning.ESTIMATED) {
            Text(stringResource(R.string.result_warning_estimated), style = MaterialTheme.typography.bodyMedium)
        }
        if (warning == Warning.SELF_INTERSECTING) {
            Text(
                stringResource(R.string.result_warning_self_intersecting),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Line(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
        Text(
            value,
            style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}


