package app.measure.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.R
import app.measure.data.MeasurementEntity
import app.measure.data.SegmentsCodec
import app.measure.geometry.formatMm
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun SavedScreen(graph: AppGraph, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val items by graph.repository.observeAll().collectAsState(initial = null)
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.saved_title), onBack) }) { padding ->
        val list = items
        if (list != null && list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.saved_empty))
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(list.orEmpty(), key = { it.id }) { e ->
                    Column(Modifier.fillMaxWidth().clickable { onOpen(e.id) }.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    e.areaM2 != null -> areaText(e.areaM2, areaUnit)
                                    e.type == "RULER" -> "${formatMm(e.totalM * 1000)} ${stringResource(R.string.unit_mm_short)}"
                                    else -> lengthText(e.totalM, lengthUnit)
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text("${modeLabel(e.type)} · ${formatDate(e.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun SavedDetailScreen(graph: AppGraph, id: Long, onBack: () -> Unit) {
    var entity by remember { mutableStateOf<MeasurementEntity?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    LaunchedEffect(id) { entity = graph.repository.get(id) }

    val e = entity
    Scaffold(
        topBar = {
            BackTopBar(e?.name.orEmpty(), onBack) {
                if (e != null) {
                    IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.rename)) }
                    IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                }
            }
        },
    ) { padding ->
        if (e != null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
                Text(formatDate(e.createdAt), style = MaterialTheme.typography.bodySmall)
                MeasurementDetails(
                    e.type, SegmentsCodec.decode(e.segmentsJson), e.totalM, e.areaM2,
                    e.assumedRectangle, null, lengthUnit, areaUnit,
                )
            }
        }
    }

    if (renaming && e != null) {
        SaveDialog(
            initial = e.name,
            onConfirm = { name ->
                renaming = false
                scope.launch { graph.repository.rename(e.id, name); entity = graph.repository.get(e.id) }
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting && e != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_confirm, e.name)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch { graph.repository.delete(e.id); onBack() }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
