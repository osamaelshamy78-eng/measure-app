package app.measure.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.measure.geometry.measure.MeasureResult
import app.measure.geometry.measure.Mode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MeasurementDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: MeasurementDao
    private lateinit var repo: MeasurementRepository
    private val result = MeasureResult(Mode.ROOM, listOf(4.0, 3.0), 7.0, 12.0, true, null)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        dao = db.measurementDao()
        var now = 1000L
        repo = MeasurementRepository(dao) { now++ }
    }

    @After fun tearDown() = db.close()

    private fun entity(name: String, at: Long) =
        MeasurementEntity(name = name, type = "LENGTH", segmentsJson = "[1.0]", totalM = 1.0, areaM2 = null, assumedRectangle = false, createdAt = at)

    @Test fun newestFirst() = runTest {
        dao.insert(entity("old", 1))
        dao.insert(entity("new", 2))
        assertEquals(listOf("new", "old"), dao.observeAll().first().map { it.name })
    }

    @Test fun renameChangesName() = runTest {
        val id = dao.insert(entity("a", 1))
        dao.rename(id, "b")
        assertEquals("b", dao.get(id)!!.name)
    }

    @Test fun deleteRemovesRow() = runTest {
        val id = dao.insert(entity("a", 1))
        dao.delete(id)
        assertNull(dao.get(id))
    }

    @Test fun blankNameIsRejected() = runTest {
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { repo.save("   ", result) } }
    }

    @Test fun savedNameIsTrimmedAndValuesKept() = runTest {
        val id = repo.save("  دولاب  ", result)
        val e = dao.get(id)!!
        assertEquals("دولاب", e.name)
        assertEquals("ROOM", e.type)
        assertEquals(12.0, e.areaM2!!, 0.0)
        assertEquals(listOf(4.0, 3.0), SegmentsCodec.decode(e.segmentsJson))
    }

    @Test fun calculatorResultIsSaved() = runTest {
        val id = repo.saveCalc("مطبخ", MeasurementType.CALC_TRIANGLE, listOf(3.0, 4.0, 5.0), 6.0)
        val e = dao.get(id)!!
        assertEquals("CALC_TRIANGLE", e.type)
        assertEquals(6.0, e.areaM2!!, 0.0)
    }

    @Test fun duplicateNamesAreAllowed() = runTest {
        repo.save("x", result); repo.save("x", result)
        assertEquals(2, dao.observeAll().first().size)
    }

    @Test fun rulerReadingIsSavedInMetres() = runTest {
        val id = repo.saveRuler("قلم", lengthM = 0.142)
        val e = dao.get(id)!!
        assertEquals("RULER", e.type)
        assertEquals(0.142, e.totalM, 1e-12)
        assertNull(e.areaM2)
        assertEquals(listOf(0.142), SegmentsCodec.decode(e.segmentsJson))
    }
}
