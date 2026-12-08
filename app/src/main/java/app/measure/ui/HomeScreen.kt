package app.measure.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.geometry.measure.Mode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onMeasure: (Mode) -> Unit, onRuler: () -> Unit, onCalculator: () -> Unit, onSaved: () -> Unit, onSettings: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSaved) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.saved_title))
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.titleLarge)
            HomeCard(R.string.home_length, R.string.home_length_desc) { onMeasure(Mode.LENGTH) }
            HomeCard(R.string.home_room, R.string.home_room_desc) { onMeasure(Mode.ROOM) }
            HomeCard(R.string.home_wall, R.string.home_wall_desc) { onMeasure(Mode.WALL) }
            HomeCard(R.string.home_ruler, R.string.home_ruler_desc, onRuler)
            HomeCard(R.string.home_calculator, R.string.home_calculator_desc, onCalculator)
        }
    }
}

@Composable
private fun HomeCard(title: Int, desc: Int, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(desc), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
