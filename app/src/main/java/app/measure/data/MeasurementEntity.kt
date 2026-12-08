package app.measure.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A saved measurement. Lengths in metres, area in m²; shown in the user's chosen unit. */
@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** A [app.measure.geometry.measure.Mode] name or a [MeasurementType] name. */
    val type: String,
    val segmentsJson: String,
    val totalM: Double,
    val areaM2: Double?,
    val assumedRectangle: Boolean,
    val createdAt: Long,
)

enum class MeasurementType { CALC_RECT, CALC_TRIANGLE, RULER }
