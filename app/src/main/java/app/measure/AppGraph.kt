package app.measure

import android.content.Context
import app.measure.data.AppDatabase
import app.measure.data.MeasurementRepository
import app.measure.geometry.measure.MeasureResult
import app.measure.settings.UnitPrefs

/** The few app-wide objects, created once. */
class AppGraph(context: Context) {
    val repository = MeasurementRepository(AppDatabase.get(context).measurementDao())
    val unitPrefs = UnitPrefs(context)
}

/** Hands the finished measurement from the camera screen to the result screen. */
object ResultHolder {
    var current: MeasureResult? = null
}
