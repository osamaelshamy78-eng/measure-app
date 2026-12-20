package app.measure.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import app.measure.AppGraph
import app.measure.MainActivity
import app.measure.MaterialsHolder
import app.measure.ResultHolder
import app.measure.data.EstimateEntity
import app.measure.data.MeasurementEntity
import app.measure.data.ProjectEntity
import app.measure.geometry.CoverSource
import app.measure.geometry.P2
import app.measure.geometry.Tilt
import app.measure.geometry.measure.MeasureResult
import app.measure.geometry.measure.Mode
import app.measure.share.Labels
import app.measure.share.ReportPdf
import app.measure.ui.theme.MeasureTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Opens every screen that needs no camera and leaves a picture of each in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ar-rAE-w411dp-h891dp-420dpi")
class ScreensTest {
    private val lShape = listOf(P2(0.0, 0.0), P2(5.2, 0.0), P2(5.2, 3.1), P2(2.4, 3.1), P2(2.4, 4.6), P2(0.0, 4.6))
    private val rows = listOf(
        MeasurementEntity(1, "الصالة", "ROOM", "[5.2,3.1,2.8,1.5,2.4,4.6]", 19.6, 19.72, false, 1_797_000_000_000, "0,0;5.2,0;5.2,3.1;2.4,3.1;2.4,4.6;0,4.6", null, 1),
        MeasurementEntity(2, "حيطة المطبخ", "WALL", "[3.2,2.8]", 6.0, 8.96, false, 1_797_000_100_000, null, null, 1),
        MeasurementEntity(3, "عرض الدولاب", "LENGTH", "[0.82]", 0.82, null, false, 1_797_000_200_000),
    )
    private val estimates = listOf(
        EstimateEntity(1, 1, "TILES", "الصالة - الأرضية", 19.72, 61.0, 16, 1120.0, 0),
        EstimateEntity(2, 1, "PAINT", "حيطة المطبخ", 8.96, 2.0, 1, 180.0, 0),
    )

    private fun shoot(name: String, content: @Composable (MainActivity) -> Unit) {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.setContent { MeasureTheme { content(activity) } }
        repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400)) }
        val view = activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        val colours = (0 until view.height step 40).flatMap { y -> (0 until view.width step 40).map { x -> picture.getPixel(x, y) } }.toSet()
        assertTrue("$name is blank", colours.size > 2)
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        activity.finish()
    }

    private val nowhere = HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    @Test fun home() = shoot("home") { HomeScreen(rows, Labels(it, AppGraph(it).unitPrefs)::main, nowhere) }

    @Test @Config(qualifiers = "en-rUS-w411dp-h891dp-night-420dpi")
    fun homeEnglishDark() = shoot("home_en_dark") { HomeScreen(rows.take(1), Labels(it, AppGraph(it).unitPrefs)::main, nowhere) }

    @Test fun result() {
        ResultHolder.current = MeasureResult(Mode.ROOM, listOf(5.2, 3.1, 2.8, 1.5, 2.4, 4.6), 19.6, 19.72, false, null, lShape)
        shoot("result") { ResultScreen(AppGraph(it), {}, {}, {}) }
    }

    @Test fun materials() {
        MaterialsHolder.current = MaterialsHolder.Request(CoverSource(19.72, 19.6), "الصالة", null, false)
        shoot("materials") { MaterialsScreen(AppGraph(it)) {} }
    }

    @Test fun project() = shoot("project") {
        ProjectContent(ProjectEntity(1, "شقة الشارقة", 0), rows.take(2), estimates, Labels(it, AppGraph(it).unitPrefs), {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun saved() = shoot("saved") { SavedScreen(AppGraph(it), {}, {}, {}) }

    @Test fun calculator() = shoot("calculator") { CalculatorScreen(AppGraph(it), {}, {}) }

    @Test fun level() = shoot("level") { LevelContent(Tilt(true, 3.0, -2.0, 3.6)) }

    @Test fun convert() = shoot("convert") { ConvertScreen {} }

    @Test fun settings() = shoot("settings") { SettingsScreen(AppGraph(it).unitPrefs) {} }

    @Test fun pdfReport() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val out = File("build/screens").apply { mkdirs() }.resolve("report.pdf")
        ReportPdf(activity, Labels(activity, AppGraph(activity).unitPrefs))
            .write("شقة الشارقة", rows, estimates, emptyMap(), "20 ديسمبر 2026", out)
        assertTrue(out.length() > 0)
    }
}
