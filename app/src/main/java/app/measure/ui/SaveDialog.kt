package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.data.ProjectRepository
import app.measure.data.ProjectSummary
import app.measure.data.isValidName

/** A project picked in a dialog: an existing one, a new one by name, or none. */
sealed interface ProjectPick {
    data object None : ProjectPick
    data class Existing(val id: Long) : ProjectPick
    data class New(val name: String) : ProjectPick
}

suspend fun ProjectRepository.resolve(pick: ProjectPick): Long? = when (pick) {
    ProjectPick.None -> null
    is ProjectPick.Existing -> pick.id
    is ProjectPick.New -> create(pick.name)
}

/** Asks for a name; Save stays disabled until the name has a visible character. */
@Composable
fun SaveDialog(initial: String = "", title: Int = R.string.save_name_title, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { NameField(name, R.string.save_name_hint) { name = it } },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = isValidName(name)) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Name plus an optional project, for a fresh measurement. */
@Composable
fun SaveWithProjectDialog(projects: List<ProjectSummary>, onConfirm: (String, ProjectPick) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf<ProjectPick>(ProjectPick.None) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_name_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NameField(name, R.string.save_name_hint) { name = it }
                ProjectPicker(projects, pick, allowNone = true) { pick = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim(), pick) }, enabled = isValidName(name) && pick.isReady()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ProjectDialog(projects: List<ProjectSummary>, allowNone: Boolean, onConfirm: (ProjectPick) -> Unit, onDismiss: () -> Unit) {
    var pick by remember {
        mutableStateOf(if (allowNone) ProjectPick.None else projects.firstOrNull()?.let { ProjectPick.Existing(it.id) } ?: ProjectPick.New(""))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.project_choose)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { ProjectPicker(projects, pick, allowNone) { pick = it } } },
        confirmButton = { TextButton(onClick = { onConfirm(pick) }, enabled = pick.isReady()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun ProjectPick.isReady() = this !is ProjectPick.New || isValidName(name)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectPicker(projects: List<ProjectSummary>, pick: ProjectPick, allowNone: Boolean, onPick: (ProjectPick) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowNone) Text(stringResource(R.string.tab_projects), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (allowNone) {
                FilterChip(pick == ProjectPick.None, { onPick(ProjectPick.None) }, { Text(stringResource(R.string.project_none)) })
            }
            projects.forEach { p ->
                FilterChip(pick == ProjectPick.Existing(p.id), { onPick(ProjectPick.Existing(p.id)) }, { Text(p.name) })
            }
            FilterChip(pick is ProjectPick.New, { onPick(ProjectPick.New("")) }, { Text(stringResource(R.string.project_new)) })
        }
        if (pick is ProjectPick.New) NameField(pick.name, R.string.project_name) { onPick(ProjectPick.New(it)) }
    }
}

@Composable
private fun NameField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(label)) })
}
