package app.measure

import android.content.Context
import android.graphics.Bitmap
import app.measure.data.AppDatabase
import app.measure.data.MeasurementEntity
import app.measure.data.MeasurementRepository
import app.measure.data.PhotoStore
import app.measure.data.ProjectRepository
import app.measure.geometry.CoverSource
import app.measure.geometry.measure.MeasureResult
import app.measure.settings.UnitPrefs

/** The few app-wide objects, created once. */
class AppGraph(context: Context) {
    private val db = AppDatabase.get(context)
    val repository = MeasurementRepository(db.measurementDao())
    val projects = ProjectRepository(db.projectDao())
    val photos = PhotoStore(context)
    val unitPrefs = UnitPrefs(context)

    suspend fun deleteMeasurement(e: MeasurementEntity) {
        repository.delete(e.id)
        e.photo?.let { photos.delete(it) }
    }
}

/** Hands the finished measurement from the camera screen to the result screen. */
object ResultHolder {
    var current: MeasureResult? = null
    var photo: Bitmap? = null

    fun clear() {
        current = null
        photo = null
    }
}

/** What the materials screen was opened for; null when the user types the sizes there. */
object MaterialsHolder {
    data class Request(val source: CoverSource, val place: String, val projectId: Long?, val isWall: Boolean, val ids: Set<Long> = emptySet())

    var current: Request? = null
}
