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
    /** The drawn shape, see [OutlineCodec]; null for lengths and for rows saved before version 2. */
    val outline: String? = null,
    /** File name in [PhotoStore]. */
    val photo: String? = null,
    val projectId: Long? = null,
)

enum class MeasurementType { CALC_RECT, CALC_TRIANGLE, CALC_CIRCLE, CALC_TRAPEZOID, RULER }

/** A job made of several rooms, e.g. a flat. */
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

/** A materials estimate kept in a project. [job] is an [app.measure.geometry.Job] name. */
@Entity(tableName = "estimates")
data class EstimateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val job: String,
    val place: String,
    val netSize: Double,
    val amount: Double,
    val packs: Int,
    val cost: Double?,
    val createdAt: Long,
)

data class ProjectSummary(val id: Long, val name: String, val createdAt: Long, val measurements: Int, val cost: Double?)
