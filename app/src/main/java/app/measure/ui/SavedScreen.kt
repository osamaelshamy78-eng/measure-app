package app.measure.ui

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.MaterialsHolder
import app.measure.R
import app.measure.data.EstimateEntity
import app.measure.data.MeasurementEntity
import app.measure.data.ProjectEntity
import app.measure.data.SegmentsCodec
import app.measure.data.shape
import app.measure.geometry.coverSource
import app.measure.share.Labels
import app.measure.share.ReportPdf
import app.measure.share.Sharing
import app.measure.share.formatDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SavedScreen(graph: AppGraph, onBack: () -> Unit, onOpen: (Long) -> Unit, onProject: (Long) -> Unit) {
    val context = LocalContext.current
    val labels = remember { Labels(context, graph.unitPrefs) }
    val items by graph.repository.observeAll().collectAsState(initial = null)
    val projects by graph.projects.observeAll().collectAsState(initial = null)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.saved_title), onBack) {
                if (tab == 1) IconButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, stringResource(R.string.project_new)) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.tab_measurements)) })
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.tab_projects)) })
            }
            if (tab == 0) {
                val list = items ?: return@Column
                if (list.isEmpty()) return@Column Empty(R.string.saved_empty)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.id }) { e ->
                        Wide(modeIcon(e.type), e.name, "${modeLabel(e.type)} · ${formatDate(e.createdAt)}", labels.main(e)) { onOpen(e.id) }
                    }
                }
            } else {
                val list = projects ?: return@Column
                if (list.isEmpty()) {
                    return@Column Empty(R.string.projects_empty) {
                        Button(onClick = { creating = true }) { Text(stringResource(R.string.project_new)) }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.id }) { p ->
                        Wide(R.drawable.ic_folder, p.name, stringResource(R.string.project_count, "${p.measurements}"), p.cost?.let(labels::money)) { onProject(p.id) }
                    }
                }
            }
        }
    }
    if (creating) {
        SaveDialog(
            title = R.string.project_new,
            onConfirm = { name -> creating = false; scope.launch { graph.projects.create(name) } },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun Empty(text: Int, action: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(text), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action()
        }
    }
}

@Composable
fun SavedDetailScreen(graph: AppGraph, id: Long, onBack: () -> Unit, onMaterials: () -> Unit) {
    val context = LocalContext.current
    val labels = remember { Labels(context, graph.unitPrefs) }
    var entity by remember { mutableStateOf<MeasurementEntity?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    val projects by graph.projects.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val lengthUnit = remember { graph.unitPrefs.lengthUnit }
    val areaUnit = remember { graph.unitPrefs.areaUnit }
    LaunchedEffect(id) {
        val e = graph.repository.get(id)
        entity = e
        photo = e?.photo?.let { graph.photos.load(it) }
    }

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
        if (e == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val sides = SegmentsCodec.decode(e.segmentsJson)
            MeasurementDetails(e.type, sides, e.totalM, e.areaM2, e.assumedRectangle, null, lengthUnit, areaUnit, e.shape())
            photo?.let {
                Panel { Image(it.asImageBitmap(), stringResource(R.string.result_photo), Modifier.fillMaxWidth().heightIn(max = 420.dp)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareButton(R.drawable.ic_share, R.string.share_text, Modifier.weight(1f)) { Sharing.sendText(context, labels.summary(e)) }
                if (e.photo != null) {
                    ShareButton(R.drawable.ic_camera, R.string.share_photo, Modifier.weight(1f)) {
                        scope.launch { sharePhoto(context, graph, e, labels) }
                    }
                }
                ShareButton(R.drawable.ic_pdf, R.string.share_pdf, Modifier.weight(1f)) {
                    scope.launch { sharePdf(context, graph, e.name, listOf(e), emptyList()) }
                }
            }
            coverSource(e.type, sides, e.totalM, e.areaM2, e.assumedRectangle)?.let { source ->
                Wide(R.drawable.ic_paint, stringResource(R.string.materials_title), stringResource(R.string.materials_desc)) {
                    MaterialsHolder.current = MaterialsHolder.Request(source, e.name, e.projectId, isWall = source.perimeterM == null, ids = setOf(e.id))
                    onMaterials()
                }
            }
            val project = projects.firstOrNull { it.id == e.projectId }
            Wide(R.drawable.ic_folder, project?.name ?: stringResource(R.string.add_to_project), project?.let { stringResource(R.string.tab_projects) }) {
                choosing = true
            }
            Text(formatDate(e.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    if (choosing && e != null) {
        ProjectDialog(
            projects, allowNone = true,
            onConfirm = { pick ->
                choosing = false
                scope.launch { graph.projects.assign(e.id, graph.projects.resolve(pick)); entity = graph.repository.get(e.id) }
            },
            onDismiss = { choosing = false },
        )
    }
    if (deleting && e != null) {
        ConfirmDelete(e.name, null, { deleting = false }) {
            deleting = false
            scope.launch { graph.deleteMeasurement(e); onBack() }
        }
    }
}

@Composable
fun ProjectScreen(graph: AppGraph, id: Long, onBack: () -> Unit, onOpen: (Long) -> Unit, onMaterials: () -> Unit) {
    val context = LocalContext.current
    val labels = remember { Labels(context, graph.unitPrefs) }
    val project by graph.projects.observe(id).collectAsState(initial = null)
    val measurements by graph.projects.observeMeasurements(id).collectAsState(initial = emptyList())
    val estimates by graph.projects.observeEstimates(id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ProjectContent(
        project, measurements, estimates, labels, onBack, onOpen,
        onPdf = { p -> scope.launch { sharePdf(context, graph, p.name, measurements, estimates) } },
        onRename = { name -> scope.launch { graph.projects.rename(id, name) } },
        onDelete = { scope.launch { graph.projects.delete(id); onBack() } },
        onDeleteEstimate = { e -> scope.launch { graph.projects.deleteEstimate(e.id) } },
        // Starts with everything in this project; the user can untick some there.
        onMaterials = { MaterialsHolder.current = materialsFor(measurements) { project?.name }; onMaterials() },
    )
}

@Composable
fun ProjectContent(
    project: ProjectEntity?,
    measurements: List<MeasurementEntity>,
    estimates: List<EstimateEntity>,
    labels: Labels,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onPdf: (ProjectEntity) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDeleteEstimate: (EstimateEntity) -> Unit,
    onMaterials: () -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val p = project
    Scaffold(
        topBar = {
            BackTopBar(p?.name.orEmpty(), onBack) {
                IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.rename)) }
                IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (measurements.isEmpty() && estimates.isEmpty()) {
                Text(stringResource(R.string.project_is_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            measurements.forEach { e -> Wide(modeIcon(e.type), e.name, modeLabel(e.type), labels.main(e)) { onOpen(e.id) } }
            if (estimates.isNotEmpty()) {
                Panel {
                    Text(stringResource(R.string.materials_title), style = MaterialTheme.typography.titleMedium)
                    estimates.forEach { e ->
                        val (what, packs) = labels.estimate(e)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(what)
                                Text(
                                    listOfNotNull(packs, e.cost?.let(labels::money)).joinToString(" · "),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            IconButton(onClick = { onDeleteEstimate(e) }) {
                                Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    val costs = estimates.mapNotNull { it.cost }
                    if (costs.isNotEmpty()) ValueRow(stringResource(R.string.total_cost), labels.money(costs.sum()), big = true)
                }
            }
            Wide(R.drawable.ic_paint, stringResource(R.string.materials_title), stringResource(R.string.materials_desc), onClick = onMaterials)
            if (p != null && (measurements.isNotEmpty() || estimates.isNotEmpty())) {
                Button(onClick = { onPdf(p) }, Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_pdf), null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text(stringResource(R.string.share_pdf))
                }
            }
        }
    }
    if (renaming && p != null) {
        SaveDialog(p.name, R.string.project_name, onConfirm = { renaming = false; onRename(it) }, onDismiss = { renaming = false })
    }
    if (deleting && p != null) {
        ConfirmDelete(p.name, R.string.project_delete_note, { deleting = false }) { deleting = false; onDelete() }
    }
}

@Composable
private fun ShareButton(icon: Int, text: Int, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick, modifier, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
        Icon(painterResource(icon), null, Modifier.padding(end = 6.dp).size(18.dp))
        Text(stringResource(text), maxLines = 1)
    }
}

@Composable
private fun ConfirmDelete(name: String, note: Int?, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm, name)) },
        text = note?.let { { Text(stringResource(it)) } },
        confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private suspend fun sharePhoto(context: Context, graph: AppGraph, e: MeasurementEntity, labels: Labels) = orToast(context) {
    val file = withContext(Dispatchers.IO) {
        graph.photos.file(e.photo!!).copyTo(Sharing.newFile(context, Sharing.fileName(e.name, "jpg")), overwrite = true)
    }
    Sharing.send(context, file, "image/jpeg", labels.summary(e))
}

private suspend fun sharePdf(context: Context, graph: AppGraph, title: String, rows: List<MeasurementEntity>, estimates: List<EstimateEntity>) =
    orToast(context) {
        val photos = rows.mapNotNull { e -> e.photo?.let { graph.photos.load(it) }?.let { e.id to it } }.toMap()
        val file = withContext(Dispatchers.Default) {
            Sharing.newFile(context, Sharing.fileName(title, "pdf")).also { out ->
                ReportPdf(context, Labels(context, graph.unitPrefs)).write(title, rows, estimates, photos, formatDate(System.currentTimeMillis()), out)
            }
        }
        Sharing.send(context, file, "application/pdf")
    }

private suspend fun orToast(context: Context, work: suspend () -> Unit) {
    try {
        work()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Toast.makeText(context, R.string.share_failed, Toast.LENGTH_LONG).show()
    }
}
