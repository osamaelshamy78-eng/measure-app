package app.measure.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.MaterialsHolder
import app.measure.R
import app.measure.ResultHolder
import app.measure.geometry.coverSource
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(graph: AppGraph, onSaved: () -> Unit, onDiscarded: () -> Unit, onMaterials: () -> Unit) {
    val result = remember { ResultHolder.current }
    val photo = remember { ResultHolder.photo }
    if (result == null) {
        LaunchedEffect(Unit) { onDiscarded() }
        return
    }
    val scope = rememberCoroutineScope()
    val projects by graph.projects.observeAll().collectAsState(initial = emptyList())
    var naming by rememberSaveable { mutableStateOf(false) }
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    val modeName = modeLabel(result.mode.name)

    fun discard() {
        ResultHolder.clear()
        onDiscarded()
    }
    BackHandler { discard() }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.result_title)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MeasurementDetails(
                result.mode.name, result.segmentsM, result.totalM, result.areaM2,
                result.assumedRectangle, result.warning, lengthUnit, areaUnit, result.outline,
            )
            if (photo != null) {
                Panel {
                    Image(photo.asImageBitmap(), stringResource(R.string.result_photo), Modifier.fillMaxWidth().heightIn(max = 360.dp))
                }
            }
            val source = coverSource(result.mode.name, result.segmentsM, result.totalM, result.areaM2, result.assumedRectangle)
            if (source != null) {
                Wide(R.drawable.ic_paint, stringResource(R.string.materials_title), stringResource(R.string.materials_desc)) {
                    MaterialsHolder.current = MaterialsHolder.Request(source, modeName, null, isWall = source.perimeterM == null)
                    onMaterials()
                }
            }
            Panel {
                Text(stringResource(R.string.save_prompt), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { naming = true }, Modifier.weight(1f)) { Text(stringResource(R.string.save)) }
                    OutlinedButton(onClick = ::discard, Modifier.weight(1f)) { Text(stringResource(R.string.dont_save)) }
                }
            }
        }
    }

    if (naming) {
        SaveWithProjectDialog(
            projects,
            onConfirm = { name, pick ->
                naming = false
                scope.launch {
                    val file = photo?.let { graph.photos.save(it) }
                    graph.repository.save(name, result, graph.projects.resolve(pick), file)
                    ResultHolder.clear()
                    onSaved()
                }
            },
            onDismiss = { naming = false },
        )
    }
}
