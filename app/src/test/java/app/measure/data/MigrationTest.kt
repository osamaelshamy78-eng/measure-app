package app.measure.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import app.measure.geometry.P2
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Updating the app must never lose what people already saved. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun savedMeasurementsSurviveTheUpdate() = runBlocking {
        val file = context.getDatabasePath(AppDatabase.FILE)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL(
                "CREATE TABLE `measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, `segmentsJson` TEXT NOT NULL, `totalM` REAL NOT NULL, `areaM2` REAL, " +
                    "`assumedRectangle` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            )
            old.execSQL("INSERT INTO measurements VALUES (7, 'دولاب', 'WALL', '[0.8,2.0]', 2.8, 1.6, 0, 1000)")
            old.version = 1
        }
        val db = AppDatabase.build(context)
        val e = db.measurementDao().observeAll().first().single()
        assertEquals(7L, e.id)
        assertEquals("دولاب", e.name)
        assertEquals(1.6, e.areaM2!!, 0.0)
        assertNull(e.projectId)
        assertEquals(listOf(P2(0.0, 0.0), P2(0.8, 0.0), P2(0.8, 2.0), P2(0.0, 2.0)), e.shape())

        val projects = ProjectRepository(db.projectDao()) { 5L }
        val id = projects.create("شقة")
        projects.assign(7, id)
        projects.addEstimate(EstimateEntity(projectId = id, job = "PAINT", place = "x", netSize = 1.0, amount = 1.0, packs = 1, cost = 120.0, createdAt = 0))
        val summary = projects.observeAll().first().single()
        assertEquals(1, summary.measurements)
        assertEquals(120.0, summary.cost!!, 0.0)

        projects.delete(id)
        assertEquals(0, projects.observeAll().first().size)
        assertEquals(0, projects.observeEstimates(id).first().size)
        assertNull(db.measurementDao().get(7)!!.projectId)
        db.close()
    }

    @Test fun outlineRoundTrips() {
        val shape = listOf(P2(0.0, 0.0), P2(4.0, 0.0), P2(4.0, -3.25))
        assertEquals(shape, OutlineCodec.decode(OutlineCodec.encode(shape)))
        assertNull(OutlineCodec.encode(emptyList()))
        assertEquals(emptyList<P2>(), OutlineCodec.decode(null))
    }
}
