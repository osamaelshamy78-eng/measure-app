package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.geometry.P2
import app.measure.geometry.formatCm
import app.measure.geometry.formatLength
import app.measure.geometry.formatMm
import app.measure.geometry.measure.Warning
import app.measure.share.sideLabel

/** Sides, total, area and drawing, shared by the result screen and a saved measurement. */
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
    shape: List<P2> = emptyList(),
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            Text(modeLabel(type), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
            val mm = totalM * 1000
            Text(
                when {
                    type == "RULER" -> "${formatMm(mm)} ${stringResource(R.string.unit_mm_short)}"
                    areaM2 != null -> areaText(areaM2, areaUnit)
                    else -> lengthText(totalM, lengthUnit)
                },
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            )
            if (type == "RULER") Text("${formatCm(mm)} ${stringResource(R.string.unit_cm_short)}")
            if (assumedRectangle) Text(stringResource(R.string.result_assumed_rectangle), style = MaterialTheme.typography.bodySmall)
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
        if (shape.size >= 3) {
            val unit = lengthUnitLabel(lengthUnit)
            Panel { PlanView(shape, { "${formatLength(it, lengthUnit)} $unit" }) }
        }
        if (type != "RULER" && (segmentsM.size > 1 || areaM2 != null)) {
            Panel {
                segmentsM.forEachIndexed { i, s -> ValueRow(sideLabel(context, type, i), lengthText(s, lengthUnit)) }
                if (segmentsM.size > 1 && (type == "LENGTH" || type == "ROOM")) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val closed = areaM2 != null && !assumedRectangle
                    ValueRow(stringResource(if (closed) R.string.result_perimeter else R.string.result_total), lengthText(totalM, lengthUnit), big = true)
                }
            }
        }
    }
}
