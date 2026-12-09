package app.measure

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.measure.geometry.measure.Mode
import app.measure.ui.CalculatorScreen
import app.measure.ui.HomeScreen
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
            HomeScreen(
                onMeasure = { mode -> nav.navigate("measure/${mode.name}") },
                onRuler = { nav.navigate("ruler") },
                onCalculator = { nav.navigate("calculator") },
                onSaved = { nav.navigate("saved") },
                onSettings = { nav.navigate("settings") },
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
            )
        }
        composable("calculator") {
            CalculatorScreen(graph, onBack = { nav.popBackStack() }, onSaved = { nav.navigate("saved") { popUpTo("home") } })
        }
        composable("saved") {
            SavedScreen(graph, onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate("saved/$id") })
        }
        composable("saved/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            SavedDetailScreen(graph, entry.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
        composable("ruler") {
            RulerScreen(graph, onBack = { nav.popBackStack() }, onSaved = { nav.navigate("saved") { popUpTo("home") } })
        }
        composable("settings") { SettingsScreen(graph.unitPrefs, onBack = { nav.popBackStack() }) }
    }
}
