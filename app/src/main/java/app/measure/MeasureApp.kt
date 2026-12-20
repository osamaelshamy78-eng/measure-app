package app.measure

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.measure.geometry.measure.Mode
import app.measure.ui.CalculatorScreen
import app.measure.share.Labels
import app.measure.ui.ConvertScreen
import app.measure.ui.HomeActions
import app.measure.ui.HomeScreen
import app.measure.ui.LevelScreen
import app.measure.ui.MaterialsScreen
import app.measure.ui.ProjectScreen
import app.measure.ui.MeasureScreen
import app.measure.ui.ResultScreen
import app.measure.ui.RulerScreen
import app.measure.ui.SavedDetailScreen
import app.measure.ui.SavedScreen
import app.measure.ui.SettingsScreen
import app.measure.ui.UpdatePrompt

@Composable
fun MeasureApp(graph: AppGraph) {
    val nav = rememberNavController()
    fun home() = nav.popBackStack("home", inclusive = false)

    UpdatePrompt()
    NavHost(nav, startDestination = "home") {
        composable("home") {
            val context = LocalContext.current
            // Read again on every visit: the units may have changed in the settings.
            val labels = Labels(context, graph.unitPrefs)
            val saved by graph.repository.observeAll().collectAsState(initial = emptyList())
            HomeScreen(
                recent = saved.take(3),
                valueOf = labels::main,
                go = HomeActions(
                    measure = { mode -> nav.navigate("measure/${mode.name}") },
                    materials = { MaterialsHolder.current = null; nav.navigate("materials") },
                    calculator = { nav.navigate("calculator") },
                    level = { nav.navigate("level") },
                    ruler = { nav.navigate("ruler") },
                    convert = { nav.navigate("convert") },
                    saved = { nav.navigate("saved") },
                    open = { id -> nav.navigate("saved/$id") },
                    settings = { nav.navigate("settings") },
                ),
            )
        }
        composable("measure/{mode}", listOf(navArgument("mode") { type = NavType.StringType })) { entry ->
            val mode = Mode.valueOf(entry.arguments!!.getString("mode")!!)
            MeasureScreen(
                mode = mode,
                unitPrefs = graph.unitPrefs,
                onBack = { nav.popBackStack() },
                onDone = { nav.navigate("result") { popUpTo("home") } },
            )
        }
        composable("result") {
            ResultScreen(
                graph = graph,
                onSaved = { nav.navigate("saved") { popUpTo("home") } },
                onDiscarded = { home() },
                onMaterials = { nav.navigate("materials") },
            )
        }
        composable("calculator") {
            CalculatorScreen(graph, onBack = { nav.popBackStack() }, onSaved = { nav.navigate("saved") { popUpTo("home") } })
        }
        composable("saved") {
            SavedScreen(graph, onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate("saved/$id") }, onProject = { id -> nav.navigate("project/$id") })
        }
        composable("saved/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            SavedDetailScreen(graph, entry.arguments!!.getLong("id"), onBack = { nav.popBackStack() }, onMaterials = { nav.navigate("materials") })
        }
        composable("project/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            ProjectScreen(
                graph, entry.arguments!!.getLong("id"),
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate("saved/$id") },
                onMaterials = { nav.navigate("materials") },
            )
        }
        composable("materials") { MaterialsScreen(graph, onBack = { nav.popBackStack() }) }
        composable("level") { LevelScreen(onBack = { nav.popBackStack() }) }
        composable("convert") { ConvertScreen(onBack = { nav.popBackStack() }) }
        composable("ruler") {
            RulerScreen(graph, onBack = { nav.popBackStack() }, onSaved = { nav.navigate("saved") { popUpTo("home") } })
        }
        composable("settings") { SettingsScreen(graph.unitPrefs, onBack = { nav.popBackStack() }) }
    }
}
