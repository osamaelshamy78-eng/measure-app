package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.R
import app.measure.data.MeasurementType
import app.measure.geometry.boxVolume
import app.measure.geometry.circleArea
import app.measure.geometry.parseUserNumber
import app.measure.geometry.rectArea
import app.measure.geometry.trapezoidArea
import app.measure.geometry.triangleArea
import app.measure.share.formatPlain
import kotlinx.coroutines.launch
import java.util.Locale

private enum class Shape(val title: Int, val fields: Int, val type: MeasurementType?) {
    RECT(R.string.calc_rect, 2, MeasurementType.CALC_RECT),
    TRIANGLE(R.string.calc_triangle, 3, MeasurementType.CALC_TRIANGLE),
    CIRCLE(R.string.calc_circle, 1, MeasurementType.CALC_CIRCLE),
    TRAPEZOID(R.string.calc_trapezoid, 3, MeasurementType.CALC_TRAPEZOID),
    BOX(R.string.calc_box, 3, null),
}

@Composable
fun CalculatorScreen(graph: AppGraph, onBack: () -> Unit, onSaved: () -> Unit) {
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    val unit = lengthUnitLabel(lengthUnit)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var inputs by rememberSaveable { mutableStateOf(arrayListOf("", "", "")) }
    var naming by remember { mutableStateOf(false) }
    val projects by graph.projects.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val shape = Shape.entries[tab]
    val texts = inputs.take(shape.fields)
    val sides = texts.map { t -> parseUserNumber(t)?.takeIf { it > 0 }?.let(lengthUnit::toMetres) }
    val s = sides.filterNotNull()
    val ready = s.size == shape.fields
    val area = if (!ready) null else when (shape) {
        Shape.RECT -> rectArea(s[0], s[1])
        Shape.TRIANGLE -> triangleArea(s[0], s[1], s[2])
        Shape.CIRCLE -> circleArea(s[0])
        Shape.TRAPEZOID -> trapezoidArea(s[0], s[1], s[2])
        Shape.BOX -> null
    }
    val volume = if (ready && shape == Shape.BOX) boxVolume(s[0], s[1], s[2]) else null
    val error = when {
        texts.any { it.isBlank() } -> null
        !ready -> stringResource(R.string.calc_invalid_input)
        shape == Shape.TRIANGLE && area == null -> stringResource(R.string.calc_invalid_triangle)
        else -> null
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.home_calculator), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                Shape.entries.forEachIndexed { i, item -> Tab(tab == i, { tab = i }, text = { Text(stringResource(item.title)) }) }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel {
                    for (i in 0 until shape.fields) {
                        val label = when {
                            shape == Shape.TRIANGLE -> stringResource(R.string.calc_side, "${i + 1}", unit)
                            shape == Shape.CIRCLE -> stringResource(R.string.calc_diameter, unit)
                            i == 2 -> stringResource(R.string.calc_height, unit)
                            shape == Shape.TRAPEZOID -> stringResource(R.string.calc_parallel, "${i + 1}", unit)
                            i == 0 -> stringResource(R.string.calc_length, unit)
                            else -> stringResource(R.string.calc_width, unit)
                        }
                        NumberField(inputs[i], { v -> inputs = ArrayList(inputs).also { it[i] = v } }, label, Modifier.fillMaxWidth())
                    }
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                }
                if (area != null) {
                    Panel {
                        Text(stringResource(R.string.result_area), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(areaText(area, areaUnit), style = MaterialTheme.typography.headlineMedium)
                        Button(onClick = { naming = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
                    }
                }
                if (volume != null) {
                    Panel {
                        Text(stringResource(R.string.calc_volume), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(String.format(Locale.US, "%.3f m³", volume), style = MaterialTheme.typography.headlineMedium)
                        Text(stringResource(R.string.calc_litres, formatPlain(volume * 1000)))
                    }
                }
            }
        }
    }

    val type = shape.type
    if (naming && area != null && type != null) {
        SaveWithProjectDialog(
            projects,
            onConfirm = { name, pick ->
                naming = false
                scope.launch {
                    val id = graph.repository.saveCalc(name, type, s, area)
                    graph.projects.resolve(pick)?.let { graph.projects.assign(id, it) }
                    onSaved()
                }
            },
            onDismiss = { naming = false },
        )
    }
}
