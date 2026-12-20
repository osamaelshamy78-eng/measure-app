package app.measure.data

import app.measure.geometry.measure.MeasureResult
import kotlinx.coroutines.flow.Flow

fun isValidName(name: String): Boolean = name.isNotBlank()

class MeasurementRepository(
    private val dao: MeasurementDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeAll(): Flow<List<MeasurementEntity>> = dao.observeAll()

    suspend fun get(id: Long): MeasurementEntity? = dao.get(id)

    suspend fun save(name: String, result: MeasureResult, projectId: Long? = null, photo: String? = null): Long = dao.insert(
        MeasurementEntity(
            name = cleanName(name),
            type = result.mode.name,
            segmentsJson = SegmentsCodec.encode(result.segmentsM),
            totalM = result.totalM,
            areaM2 = result.areaM2,
            assumedRectangle = result.assumedRectangle,
            createdAt = clock(),
            outline = OutlineCodec.encode(result.outline),
            photo = photo,
            projectId = projectId,
        ),
    )

    suspend fun saveCalc(name: String, type: MeasurementType, sidesM: List<Double>, areaM2: Double): Long = dao.insert(
        MeasurementEntity(
            name = cleanName(name),
            type = type.name,
            segmentsJson = SegmentsCodec.encode(sidesM),
            totalM = sidesM.sum(),
            areaM2 = areaM2,
            assumedRectangle = false,
            createdAt = clock(),
        ),
    )

    suspend fun saveRuler(name: String, lengthM: Double): Long = dao.insert(
        MeasurementEntity(
            name = cleanName(name),
            type = MeasurementType.RULER.name,
            segmentsJson = SegmentsCodec.encode(listOf(lengthM)),
            totalM = lengthM,
            areaM2 = null,
            assumedRectangle = false,
            createdAt = clock(),
        ),
    )

    suspend fun rename(id: Long, name: String) = dao.rename(id, cleanName(name))

    suspend fun delete(id: Long) = dao.delete(id)

    private fun cleanName(name: String): String {
        require(isValidName(name)) { "name must not be blank" }
        return name.trim()
    }
}
