package app.measure.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.data.MeasurementEntity
import app.measure.geometry.measure.Mode
import app.measure.ui.theme.Accent
import app.measure.ui.theme.OnAccent

class HomeActions(
    val measure: (Mode) -> Unit,
    val materials: () -> Unit,
    val calculator: () -> Unit,
    val level: () -> Unit,
    val ruler: () -> Unit,
    val convert: () -> Unit,
    val saved: () -> Unit,
    val open: (Long) -> Unit,
    val settings: () -> Unit,
)

@Composable
fun HomeScreen(recent: List<MeasurementEntity>, valueOf: (MeasurementEntity) -> String, go: HomeActions) {
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                IconButton(onClick = go.settings) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                }
            }
            Card(
                onClick = { go.measure(Mode.LENGTH) },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    IconTile(R.drawable.ic_length, tint = OnAccent, back = Accent, side = 60)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_length), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.home_length_desc), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Tiles {
                Tile(R.drawable.ic_room, R.string.home_room, Modifier.weight(1f)) { go.measure(Mode.ROOM) }
                Tile(R.drawable.ic_wall, R.string.home_wall, Modifier.weight(1f)) { go.measure(Mode.WALL) }
            }

            Section(R.string.home_section_calc)
            Wide(R.drawable.ic_paint, stringResource(R.string.materials_title), stringResource(R.string.materials_desc), onClick = go.materials)

            Section(R.string.home_section_tools)
            Tiles {
                Tile(R.drawable.ic_calc, R.string.home_calculator, Modifier.weight(1f), small = true, onClick = go.calculator)
                Tile(R.drawable.ic_level, R.string.level_title, Modifier.weight(1f), small = true, onClick = go.level)
            }
            Tiles {
                Tile(R.drawable.ic_ruler, R.string.home_ruler, Modifier.weight(1f), small = true, onClick = go.ruler)
                Tile(R.drawable.ic_convert, R.string.convert_title, Modifier.weight(1f), small = true, onClick = go.convert)
            }

            if (recent.isNotEmpty()) Section(R.string.home_section_recent)
            recent.forEach { e ->
                Wide(modeIcon(e.type), e.name, modeLabel(e.type), value = valueOf(e)) { go.open(e.id) }
            }
            Wide(R.drawable.ic_folder, stringResource(R.string.home_see_all), null, onClick = go.saved)
        }
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Tiles(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun Tile(@DrawableRes icon: Int, title: Int, modifier: Modifier, small: Boolean = false, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.fillMaxHeight(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        if (small) {
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconTile(icon, side = 40)
                Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(icon)
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
            }
        }
    }
}

/** A full-width entry, also used for saved rows. */
@Composable
fun Wide(@DrawableRes icon: Int, title: String, subtitle: String?, value: String? = null, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconTile(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (value != null) Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
