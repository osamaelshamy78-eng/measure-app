package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import app.measure.ResultHolder
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(graph: AppGraph, onSaved: () -> Unit, onDiscarded: () -> Unit) {
    val result = remember { ResultHolder.current }
    if (result == null) {
        LaunchedEffect(Unit) { onDiscarded() }
        return
    }
    val scope = rememberCoroutineScope()
    var askSave by rememberSaveable { mutableStateOf(true) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }

    fun discard() {
        ResultHolder.current = null
        onDiscarded()
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.result_title)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MeasurementDetails(
                result.mode.name, result.segmentsM, result.totalM, result.areaM2,
                result.assumedRectangle, result.warning, lengthUnit, areaUnit,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { naming = true }) { Text(stringResource(R.string.save)) }
                OutlinedButton(onClick = ::discard) { Text(stringResource(R.string.dont_save)) }
            }
        }
    }

    if (askSave) {
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text(stringResource(R.string.save_prompt)) },
            confirmButton = { TextButton(onClick = { askSave = false; naming = true }) { Text(stringResource(R.string.yes)) } },
            dismissButton = { TextButton(onClick = { askSave = false; discard() }) { Text(stringResource(R.string.no)) } },
        )
    }
    if (naming) {
        SaveDialog(
            onConfirm = { name ->
                naming = false
                scope.launch {
                    graph.repository.save(name, result)
                    ResultHolder.current = null
                    onSaved()
                }
            },
            onDismiss = { naming = false },
        )
    }
}
