package app.measure

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.measure.settings.UnitPrefs
import app.measure.ui.theme.MeasureTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    /** Applies the language picked in the settings, which may differ from the phone's. */
    override fun attachBaseContext(base: Context) {
        val language = UnitPrefs(base).language
        if (language == null) return super.attachBaseContext(base)
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale(language))
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = AppGraph(applicationContext)
        setContent { MeasureTheme { MeasureApp(graph) } }
    }
}
