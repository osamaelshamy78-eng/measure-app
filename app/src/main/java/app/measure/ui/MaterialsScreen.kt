package app.measure.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.AppGraph
import app.measure.MaterialsHolder
import app.measure.R
import app.measure.data.EstimateEntity
import app.measure.geometry.CoverSource
import app.measure.geometry.Job
import app.measure.geometry.Need
import app.measure.geometry.Surface
import app.measure.geometry.netArea
import app.measure.geometry.paintNeed
import app.measure.geometry.parseUserNumber
import app.measure.geometry.skirtingNeed
import app.measure.geometry.tileNeed
import app.measure.geometry.wallpaperNeed
import app.measure.share.Labels
import app.measure.share.formatPlain
import app.measure.share.jobRes
import app.measure.share.packRes
import kotlinx.coroutines.launch

private data class Field(val key: String, val label: Int, val start: String)

private fun fieldsOf(job: Job): List<Field> = when (job) {
    Job.PAINT -> listOf(
        Field("coats", R.string.paint_coats, "2"),
        Field("coverage", R.string.paint_coverage, "10"),
        Field("can", R.string.paint_can, "18"),
        Field("p_waste", R.string.waste, "10"),
    )
    Job.TILES -> listOf(
        Field("tw", R.string.tile_width, "60"),
        Field("th", R.string.tile_height, "60"),
        Field("box", R.string.tile_per_box, "4"),
        Field("t_waste", R.string.waste, "10"),
    )
    Job.WALLPAPER -> listOf(
        Field("rw", R.string.roll_width, "0.53"),
        Field("rl", R.string.roll_length, "10"),
        Field("w_waste", R.string.waste, "15"),
    )
    Job.SKIRTING -> listOf(
        Field("piece", R.string.piece_length, "2.4"),
        Field("s_waste", R.string.waste, "10"),
    )
}

/** Turns a measured or typed room into what to buy and what it costs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialsScreen(graph: AppGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val labels = remember { Labels(context, graph.unitPrefs) }
    var request by remember { mutableStateOf(MaterialsHolder.current) }
    val saved by graph.repository.observeAll().collectAsState(initial = emptyList())
    var picking by remember { mutableStateOf(false) }
    val projects by graph.projects.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var job by rememberSaveable { mutableStateOf(Job.PAINT) }
    var surface by rememberSaveable { mutableStateOf(Surface.WALLS) }
    var doors by rememberSaveable { mutableIntStateOf(1) }
    var windows by rememberSaveable { mutableIntStateOf(1) }
    // One map of typed texts; saved as a flat list so it survives rotation and process death.
    var typed by rememberSaveable { mutableStateOf(HashMap<String, String>()) }
    var choosing by remember { mutableStateOf(false) }

    fun text(key: String, start: String = "") = typed[key] ?: start
    fun put(key: String, value: String) { typed = HashMap(typed).apply { put(key, value) } }
    fun num(key: String, start: String = "") = parseUserNumber(text(key, start))

    val typedRoom = run {
        val l = num("length"); val w = num("width")
        if (l != null && w != null && l > 0 && w > 0) CoverSource(l * w, 2 * (l + w)) else null
    }
    val chosen = request
    val source = chosen?.source ?: typedRoom
    val perimeter = source?.perimeterM
    val flatOnly = chosen?.isWall == true
    val height = num("height", "2.8")
    val other = if (text("other").isBlank()) 0.0 else num("other")
    val values = fieldsOf(job).map { num(it.key, it.start) }

    val need: Need? = if (source == null || other == null || values.any { it == null }) null else {
        val v = values.map { it!! }
        val onWalls = !flatOnly && job != Job.SKIRTING && surface == Surface.WALLS
        val net = if (onWalls && (height == null || height <= 0)) null else netArea(source, surface, height ?: 0.0, doors, windows, other)
        when {
            net == null -> null
            job == Job.PAINT -> paintNeed(net, v[0], v[1], v[2], v[3])
            job == Job.TILES -> tileNeed(net, v[0], v[1], v[2], v[3])
            job == Job.WALLPAPER -> wallpaperNeed(net, v[0], v[1], v[2])
            else -> perimeter?.let { skirtingNeed(it, doors, v[0], v[1]) }
        }
    }
    val price = num("price_${job.name}")
    val cost = need?.cost(price)
    val surfaceName = stringResource(
        when (surface) { Surface.WALLS -> R.string.surface_walls; Surface.FLOOR -> R.string.surface_floor; Surface.CEILING -> R.string.surface_ceiling },
    )

    Scaffold(topBar = { BackTopBar(stringResource(R.string.materials_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Job.entries.filter { it != Job.SKIRTING || !flatOnly }.forEach { j ->
                    FilterChip(job == j, {
                        job = j
                        surface = if (j == Job.TILES && !flatOnly) Surface.FLOOR else Surface.WALLS
                    }, { Text(stringResource(jobRes(j))) })
                }
            }

            Wide(R.drawable.ic_folder, stringResource(R.string.pick_saved), stringResource(R.string.pick_saved_desc)) { picking = true }

            Panel {
                if (chosen == null) {
                    Pair2(
                        { NumberField(text("length"), { put("length", it) }, stringResource(R.string.room_length), it) },
                        { NumberField(text("width"), { put("width", it) }, stringResource(R.string.room_width), it) },
                    )
                } else {
                    Text(chosen.place, style = MaterialTheme.typography.titleMedium)
                    if (flatOnly) {
                        ValueRow(stringResource(R.string.surface_walls), labels.area(chosen.source.areaM2))
                    } else {
                        ValueRow(stringResource(R.string.surface_floor), labels.area(chosen.source.areaM2))
                        ValueRow(stringResource(R.string.result_perimeter), labels.length(chosen.source.perimeterM ?: 0.0))
                        if (chosen.source.extraWallM2 > 0) ValueRow(stringResource(R.string.extra_walls), labels.area(chosen.source.extraWallM2))
                    }
                    TextButton(onClick = { request = null; MaterialsHolder.current = null }) { Text(stringResource(R.string.type_sizes)) }
                }
                if (!flatOnly && job != Job.SKIRTING) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Surface.WALLS to R.string.surface_walls, Surface.FLOOR to R.string.surface_floor, Surface.CEILING to R.string.surface_ceiling)
                            .forEach { (s, name) -> FilterChip(surface == s, { surface = s }, { Text(stringResource(name)) }) }
                    }
                }
                val walls = flatOnly || surface == Surface.WALLS
                if (!flatOnly && walls && job != Job.SKIRTING) {
                    NumberField(text("height", "2.8"), { put("height", it) }, stringResource(R.string.room_height), Modifier.fillMaxWidth())
                }
                if (walls || job == Job.SKIRTING) {
                    Pair2(
                        { Counter(stringResource(R.string.doors), doors, it) { n -> doors = n } },
                        { if (job != Job.SKIRTING) Counter(stringResource(R.string.windows), windows, it) { n -> windows = n } },
                    )
                    Text(stringResource(R.string.openings_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (job != Job.SKIRTING) {
                    NumberField(text("other"), { put("other", it) }, stringResource(R.string.other_deduct), Modifier.fillMaxWidth())
                }
            }

            Panel {
                fieldsOf(job).chunked(2).forEach { two ->
                    Pair2(
                        { m -> two[0].let { f -> NumberField(text(f.key, f.start), { put(f.key, it) }, stringResource(f.label), m) } },
                        { m -> two.getOrNull(1)?.let { f -> NumberField(text(f.key, f.start), { put(f.key, it) }, stringResource(f.label), m) } },
                    )
                }
                NumberField(text("price_${job.name}"), { put("price_${job.name}", it) }, stringResource(R.string.price_pack), Modifier.fillMaxWidth())
            }

            Panel {
                if (need == null) {
                    Text(stringResource(R.string.materials_fill), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    return@Panel
                }
                Text(stringResource(R.string.need_title), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.pack_count, "${need.packs}", stringResource(packRes(job))), style = MaterialTheme.typography.headlineMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (job == Job.SKIRTING) {
                    ValueRow(stringResource(R.string.need_net_length), labels.length(need.netSize))
                } else {
                    ValueRow(stringResource(R.string.need_net_area), labels.area(need.netSize))
                }
                ValueRow(
                    stringResource(R.string.need_amount),
                    when (job) {
                        Job.PAINT -> stringResource(R.string.need_litres, formatPlain(need.amount))
                        Job.TILES -> stringResource(R.string.need_tiles, formatPlain(need.amount))
                        Job.WALLPAPER -> labels.area(need.amount)
                        Job.SKIRTING -> labels.length(need.amount)
                    },
                )
                if (cost != null) ValueRow(stringResource(R.string.total_cost), labels.money(cost), big = true)
                Text(stringResource(R.string.estimate_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { choosing = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_to_project)) }
            }
        }
    }

    if (picking) {
        SavedPicker(
            saved, projects, labels, chosen?.ids.orEmpty(),
            onConfirm = { rows ->
                picking = false
                val picked = materialsFor(rows) { id -> projects.firstOrNull { it.id == id }?.name }
                request = picked
                MaterialsHolder.current = picked
                if (picked?.isWall == true) {
                    surface = Surface.WALLS
                    if (job == Job.SKIRTING) job = Job.PAINT
                }
            },
            onDismiss = { picking = false },
        )
    }
    if (choosing && need != null) {
        ProjectDialog(
            // The project this measurement belongs to comes first, so it is the one preselected.
            projects.sortedByDescending { it.id == chosen?.projectId }, allowNone = false,
            onConfirm = { pick ->
                choosing = false
                val place = listOfNotNull(chosen?.place, surfaceName.takeIf { !flatOnly && job != Job.SKIRTING }).joinToString(" - ")
                scope.launch {
                    val project = graph.projects.resolve(pick) ?: return@launch
                    graph.projects.addEstimate(
                        EstimateEntity(
                            projectId = project, job = job.name, place = place.ifEmpty { labels.text(jobRes(job)) }, netSize = need.netSize,
                            amount = need.amount, packs = need.packs, cost = cost, createdAt = 0,
                        ),
                    )
                    Toast.makeText(context, R.string.added_to_project, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun Pair2(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) { first(Modifier.fillMaxWidth()) }
        Column(Modifier.weight(1f)) { second(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Counter(label: String, value: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > 0) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text("$value", style = MaterialTheme.typography.titleLarge)
            FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = value < 30) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}
