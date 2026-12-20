package app.measure.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.measure.AppGraph
import app.measure.MainActivity
import app.measure.MaterialsHolder
import app.measure.ResultHolder
import app.measure.data.EstimateEntity
import app.measure.data.MeasurementEntity
import app.measure.data.ProjectEntity
import app.measure.geometry.CoverSource
import app.measure.geometry.P2
import app.measure.geometry.Plane
import app.measure.geometry.Ray
import app.measure.geometry.ShotView
import app.measure.geometry.Tilt
import app.measure.geometry.Vec3
import app.measure.geometry.allInView
import app.measure.geometry.measure.MeasureResult
import app.measure.geometry.measure.Mode
import app.measure.geometry.rayPlane
import app.measure.geometry.sheetFor
import app.measure.share.Labels
import app.measure.share.Panorama
import app.measure.share.ReportPdf
import app.measure.share.Shot
import app.measure.ui.theme.MeasureTheme
import org.junit.Assert.assertEquals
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
import java.util.Locale

/** Opens every screen that needs no camera and leaves a picture of each in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ar-rAE-w411dp-h891dp-420dpi")
class ScreensTest {
    private val lShape = listOf(P2(0.0, 0.0), P2(5.2, 0.0), P2(5.2, 3.1), P2(2.4, 3.1), P2(2.4, 4.6), P2(0.0, 4.6))
    private val rows = listOf(
        MeasurementEntity(1, "الصالة", "ROOM", "[5.2,3.1,2.8,1.5,2.4,4.6]", 19.6, 19.72, false, 1_797_000_000_000, "0,0;5.2,0;5.2,3.1;2.4,3.1;2.4,4.6;0,4.6", null, 1),
        MeasurementEntity(2, "جدار المطبخ", "WALL", "[3.2,2.8]", 6.0, 8.96, false, 1_797_000_100_000, null, null, 1),
        MeasurementEntity(3, "عرض الدولاب", "LENGTH", "[0.82]", 0.82, null, false, 1_797_000_200_000),
    )
    private val estimates = listOf(
        EstimateEntity(1, 1, "TILES", "الصالة - الأرضية", 19.72, 61.0, 16, 1120.0, 0),
        EstimateEntity(2, 1, "PAINT", "جدار المطبخ", 8.96, 2.0, 1, 180.0, 0),
    )

    private lateinit var activity: MainActivity
    private var screen by mutableStateOf<@Composable () -> Unit>({})

    private fun save(name: String, picture: Bitmap) {
        val colours = (0 until picture.height step 7).flatMap { y -> (0 until picture.width step 7).map { x -> picture.getPixel(x, y) } }.toSet()
        assertTrue("$name is blank", colours.size > 2)
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        screen = { key(name) { content() } }
        repeat(5) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400)) }
        val view = activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        save(name, picture)
    }

    /** Shows [content] as a phone set to English and dark mode would. */
    @Composable
    private fun EnglishDark(content: @Composable () -> Unit) {
        val config = Configuration(LocalConfiguration.current)
        config.setLocale(Locale.US)
        config.uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
        CompositionLocalProvider(
            LocalContext provides activity.createConfigurationContext(config),
            LocalConfiguration provides config,
            LocalLayoutDirection provides LayoutDirection.Ltr,
        ) { MeasureTheme { content() } }
    }

    // One test and one activity: Compose's frame clock does not survive Robolectric's reset between tests.
    @Test fun everyScreen() {
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.setContent { MeasureTheme { screen() } }
        val graph = AppGraph(activity)
        val labels = Labels(activity, graph.unitPrefs)
        val nowhere = HomeActions({}, {}, {}, {}, {}, {}, {}, {}, {})

        shoot("home") { HomeScreen(rows, labels::main, nowhere) }
        ResultHolder.current = MeasureResult(Mode.ROOM, listOf(5.2, 3.1, 2.8, 1.5, 2.4, 4.6), 19.6, 19.72, false, null, lShape)
        shoot("result") { ResultScreen(graph, {}, {}, {}) }
        val project = materialsFor(rows) { "شقة الشارقة" }!!
        assertEquals(CoverSource(19.72, 19.6, 8.96), project.source)
        assertEquals("شقة الشارقة", project.place)
        MaterialsHolder.current = project
        shoot("materials") { MaterialsScreen(graph) {} }
        shoot("project") { ProjectContent(ProjectEntity(1, "شقة الشارقة", 0), rows.take(2), estimates, labels, {}, {}, {}, {}, {}, {}, {}) }
        shoot("saved") { SavedScreen(graph, {}, {}, {}) }
        shoot("calculator") { CalculatorScreen(graph, {}, {}) }
        shoot("level") { Surface { LevelContent(Tilt(true, 3.0, -2.0, 3.6)) } }
        shoot("level_edge") { Surface { LevelContent(Tilt(false, 0.0, 0.0, 0.1)) } }
        shoot("convert") { ConvertScreen {} }
        shoot("settings") { SettingsScreen(graph.unitPrefs) {} }
        shoot("home_en_dark") { EnglishDark { HomeScreen(rows.take(1), labels::main, nowhere) } }
        shoot("materials_en_dark") { EnglishDark { MaterialsScreen(graph) {} } }
    }

    @Test fun report() {
        val context = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val pictures = mutableListOf<Bitmap>()
        ReportPdf(context, Labels(context, AppGraph(context).unitPrefs)).draw(
            "شقة الشارقة", rows, estimates,
            mapOf(2L to Bitmap.createBitmap(540, 1180, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF7A8B99.toInt()) }),
            "20 ديسمبر 2026",
            object : ReportPdf.Pages {
                override fun start(number: Int): Canvas {
                    val picture = Bitmap.createBitmap(ReportPdf.W * 2, ReportPdf.H * 2, Bitmap.Config.ARGB_8888)
                    picture.eraseColor(-1)
                    pictures += picture
                    return Canvas(picture).apply { scale(2f, 2f) }
                }

                override fun finish() = Unit
            },
        )
        pictures.forEachIndexed { i, p -> save("report_$i", p) }
        assertTrue(pictures.size in 1..3)
    }

    /**
     * A wall meeting a tiled floor, 3 m long, seen through a narrow camera that walks along it:
     * the joined picture must show both ends, each on its own coloured mark.
     */
    @Test fun wholeMeasurementInOnePicture() {
        val a = Vec3(0.0, 0.0, 0.0)
        val b = Vec3(3.0, 0.0, 0.0)
        val w = 270
        val h = 593
        val shots = (0..8).map { i ->
            val eye = Vec3(0.3 + i * 0.3, 1.3, 1.6)
            val back = (eye - Vec3(i * 0.375, 0.0, 0.0)).normalized()
            val right = Vec3.UP.cross(back).normalized()
            val up = back.cross(right)
            val view = floatArrayOf(
                right.x.toFloat(), up.x.toFloat(), back.x.toFloat(), 0f,
                right.y.toFloat(), up.y.toFloat(), back.y.toFloat(), 0f,
                right.z.toFloat(), up.z.toFloat(), back.z.toFloat(), 0f,
                (-right.dot(eye)).toFloat(), (-up.dot(eye)).toFloat(), (-back.dot(eye)).toFloat(), 1f,
            )
            val fy = 1.5f
            val fx = fy * h / w
            val projection = floatArrayOf(fx, 0f, 0f, 0f, 0f, fy, 0f, 0f, 0f, 0f, -1f, -1f, 0f, 0f, -0.1f, 0f)
            val pixels = IntArray(w * h) { k ->
                val dir = right * (((k % w) / (w / 2.0) - 1) / fx) + up * ((1 - (k / w) / (h / 2.0)) / fy) - back
                val ground = rayPlane(Ray(eye, dir), Plane(Vec3.ZERO, Vec3.UP))
                if (ground != null && ground.z > 0) {
                    val near = listOf(a to 0xFFD02020.toInt(), b to 0xFF2050D0.toInt()).firstOrNull { it.first.distanceTo(ground) < 0.12 }
                    near?.second ?: if (ground.x.mod(0.6) < 0.015 || ground.z.mod(0.6) < 0.015) 0xFF807868.toInt() else 0xFFCFC8B8.toInt()
                } else {
                    val wall = rayPlane(Ray(eye, dir), Plane(Vec3.ZERO, Vec3(0.0, 0.0, 1.0)))
                    if (wall != null && wall.y < 0.1) 0xFFB8A888.toInt() else if (wall != null && wall.x.mod(1.0) < 0.02) 0xFF909090.toInt() else 0xFFE6E2DC.toInt()
                }
            }
            Shot(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), ShotView(view, projection, w, h, Ray(eye, -back)))
        }
        assertTrue("one view must not be enough", shots.none { allInView(listOf(a, b), it.view.view, it.view.projection, w, h) })
        val whole = Panorama.make(listOf(a, b), listOf(0 to 1), shots) { "3.00 م" }!!
        save("panorama", whole)
        val sheet = sheetFor(listOf(a, b), shots.map { it.view })!!
        val scale = whole.width / sheet.width
        fun colourNear(p: Vec3, dx: Int): Int = whole.getPixel((sheet.x(p) * scale).toInt() + dx, (sheet.y(p) * scale).toInt() + 12)
        val red = colourNear(a, -35)
        val blue = colourNear(b, 35)
        assertTrue("start: ${Integer.toHexString(red)}", Color.red(red) > Color.blue(red) + 60)
        assertTrue("end: ${Integer.toHexString(blue)}", Color.blue(blue) > Color.red(blue) + 60)
    }
}
