package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.R
import app.measure.data.MeasurementType
import app.measure.geometry.parseUserNumber
import app.measure.geometry.rectArea
import app.measure.geometry.triangleArea
import kotlinx.coroutines.launch

@Composable
fun CalculatorScreen(graph: AppGraph, onBack: () -> Unit, onSaved: () -> Unit) {
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    val unitLabel = lengthUnitLabel(lengthUnit)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val inputs = remember { List(3) { mutableStateOf("") } }
    var naming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val fieldCount = if (tab == 0) 2 else 3
    val texts = inputs.take(fieldCount).map { it.value }
    val allTyped = texts.all { it.isNotBlank() }
    val sidesM = texts.map { t -> parseUserNumber(t)?.takeIf { it > 0 }?.let(lengthUnit::toMetres) }
    val numbersOk = sidesM.all { it != null }
    val areaM2: Double? = if (!numbersOk) null else {
        val s = sidesM.map { it!! }
        if (tab == 0) rectArea(s[0], s[1]) else triangleArea(s[0], s[1], s[2])
    }
    val error = when {
        !allTyped -> null
        !numbersOk -> stringResource(R.string.calc_invalid_input)
        areaM2 == null -> stringResource(R.string.calc_invalid_triangle)
        else -> null
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.home_calculator), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.calc_rect)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.calc_triangle)) })
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (i in 0 until fieldCount) {
                    val label = when {
                        tab == 0 && i == 0 -> stringResource(R.string.calc_length, unitLabel)
                        tab == 0 -> stringResource(R.string.calc_width, unitLabel)
                        else -> stringResource(R.string.calc_side, i + 1, unitLabel)
                    }
                    OutlinedTextField(
                        value = inputs[i].value,
                        onValueChange = { inputs[i].value = it },
                        label = { Text(label) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                if (areaM2 != null) {
                    Text(
                        "${stringResource(R.string.result_area)}: ${areaText(areaM2, areaUnit)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(onClick = { naming = true }) { Text(stringResource(R.string.save)) }
                }
            }
        }
    }

    if (naming && areaM2 != null) {
        val type = if (tab == 0) MeasurementType.CALC_RECT else MeasurementType.CALC_TRIANGLE
        val sides = sidesM.map { it!! }
        SaveDialog(
            onConfirm = { name ->
                naming = false
                scope.launch { graph.repository.saveCalc(name, type, sides, areaM2); onSaved() }
            },
            onDismiss = { naming = false },
        )
    }
}
