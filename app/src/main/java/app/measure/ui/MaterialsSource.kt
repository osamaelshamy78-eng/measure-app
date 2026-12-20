package app.measure.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.measure.MaterialsHolder
import app.measure.R
import app.measure.data.MeasurementEntity
import app.measure.data.ProjectSummary
import app.measure.data.SegmentsCodec
import app.measure.geometry.CoverSource
import app.measure.geometry.combine
import app.measure.geometry.coverSource
import app.measure.share.Labels

fun MeasurementEntity.cover(): CoverSource? =
    coverSource(type, SegmentsCodec.decode(segmentsJson), totalM, areaM2, assumedRectangle)

/** What to work the materials out for, from saved rows; null when none of them has an area. */
fun materialsFor(rows: List<MeasurementEntity>, projectName: (Long) -> String?): MaterialsHolder.Request? {
    val usable = rows.filter { it.cover() != null }
    val source = combine(usable.mapNotNull { it.cover() }) ?: return null
    val project = usable.map { it.projectId }.distinct().singleOrNull()
    val place = when {
        usable.size == 1 -> usable.single().name
        project != null -> projectName(project) ?: usable.joinToString("، ") { it.name }
        else -> usable.joinToString(" + ") { it.name }
    }
    return MaterialsHolder.Request(source, place, project, isWall = source.perimeterM == null, ids = usable.map { it.id }.toSet())
}

/** Saved measurements with an area, grouped by project; ticking a project ticks everything in it. */
@Composable
fun SavedPicker(
    rows: List<MeasurementEntity>,
    projects: List<ProjectSummary>,
    labels: Labels,
    initial: Set<Long>,
    onConfirm: (List<MeasurementEntity>) -> Unit,
    onDismiss: () -> Unit,
) {
    val usable = rows.filter { it.cover() != null }
    var picked by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pick_saved)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (usable.isEmpty()) Text(stringResource(R.string.pick_saved_empty))
                val groups = projects.map { p -> p.name to usable.filter { it.projectId == p.id } } +
                    (stringResource(R.string.project_none) to usable.filter { e -> projects.none { it.id == e.projectId } })
                groups.filter { it.second.isNotEmpty() }.forEach { (name, items) ->
                    val ids = items.map { it.id }.toSet()
                    val all = picked.containsAll(ids)
                    Tick(name, null, all, bold = true) { picked = if (all) picked - ids else picked + ids }
                    items.forEach { e ->
                        val on = e.id in picked
                        Tick(e.name, labels.main(e), on, Modifier.padding(start = 20.dp)) { picked = if (on) picked - e.id else picked + e.id }
                    }
                }
                if (usable.isNotEmpty()) {
                    Text(
                        stringResource(R.string.pick_saved_note),
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(usable.filter { it.id in picked }) }, enabled = usable.any { it.id in picked }) {
                Text(stringResource(R.string.pick_saved_use))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Tick(name: String, value: String?, on: Boolean, modifier: Modifier = Modifier, bold: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(on, onCheckedChange = null)
        Text(name, Modifier.weight(1f), fontWeight = if (bold) FontWeight.Bold else null)
        if (value != null) Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
