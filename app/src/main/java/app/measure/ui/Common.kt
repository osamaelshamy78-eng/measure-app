package app.measure.ui

import android.graphics.RectF
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.measure.R
import app.measure.geometry.AreaUnit
import app.measure.geometry.LengthUnit
import app.measure.geometry.P2
import app.measure.geometry.formatArea
import app.measure.geometry.formatLength
import app.measure.geometry.parseUserNumber
import app.measure.share.PlanColors
import app.measure.share.PlanPainter
import app.measure.share.areaUnitRes
import app.measure.share.lengthUnitRes
import app.measure.share.modeRes
import app.measure.ui.theme.Accent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = { actions() },
    )
}

@Composable
fun lengthUnitLabel(unit: LengthUnit): String = stringResource(lengthUnitRes(unit))

@Composable
fun areaUnitLabel(unit: AreaUnit): String = stringResource(areaUnitRes(unit))

/** [type] is a measuring Mode name or a calculator MeasurementType name. */
@Composable
fun modeLabel(type: String): String = modeRes(type)?.let { stringResource(it) } ?: type

@Composable
fun lengthText(m: Double, unit: LengthUnit): String = "${formatLength(m, unit)} ${lengthUnitLabel(unit)}"

@Composable
fun areaText(m2: Double, unit: AreaUnit): String = "${formatArea(m2, unit)} ${areaUnitLabel(unit)}"

@DrawableRes
fun modeIcon(type: String): Int = when (type) {
    "LENGTH" -> R.drawable.ic_length
    "ROOM" -> R.drawable.ic_room
    "WALL" -> R.drawable.ic_wall
    "RULER" -> R.drawable.ic_ruler
    else -> R.drawable.ic_calc
}

/** An icon on a soft tile, used for every entry on the home and list screens. */
@Composable
fun IconTile(@DrawableRes icon: Int, tint: Color = MaterialTheme.colorScheme.primary, back: Color = tint.copy(alpha = 0.12f), side: Int = 44) {
    Box(Modifier.size(side.dp).background(back, RoundedCornerShape((side / 3.5).dp)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size((side * 0.58).dp))
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
fun ValueRow(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1f),
            style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = if (big) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
    }
}

/** A number box that takes Western and Arabic digits; it turns red on anything that is not a number. */
@Composable
fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        isError = value.isNotBlank() && parseUserNumber(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

/** The measured shape drawn to scale. */
@Composable
fun PlanView(shape: List<P2>, label: (Double) -> String, modifier: Modifier = Modifier) {
    if (shape.size < 3) return
    val scheme = MaterialTheme.colorScheme
    val colors = PlanColors(
        line = scheme.primary.toArgb(),
        fill = scheme.primary.copy(alpha = 0.10f).toArgb(),
        text = scheme.onSurface.toArgb(),
        dot = Accent.toArgb(),
    )
    Canvas(modifier.fillMaxWidth().height(230.dp)) {
        drawIntoCanvas {
            PlanPainter.draw(it.nativeCanvas, RectF(0f, 0f, size.width, size.height), shape, colors, 14.sp.toPx(), label)
        }
    }
}
