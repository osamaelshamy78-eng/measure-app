package app.measure.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query(
        "SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt, " +
            "(SELECT COUNT(*) FROM measurements m WHERE m.projectId = p.id) AS measurements, " +
            "(SELECT SUM(e.cost) FROM estimates e WHERE e.projectId = p.id) AS cost " +
            "FROM projects p ORDER BY p.createdAt DESC, p.id DESC",
    )
    fun observeAll(): Flow<List<ProjectSummary>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observe(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM measurements WHERE projectId = :id ORDER BY createdAt, id")
    fun observeMeasurements(id: Long): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM estimates WHERE projectId = :id ORDER BY createdAt, id")
    fun observeEstimates(id: Long): Flow<List<EstimateEntity>>

    @Insert suspend fun insert(p: ProjectEntity): Long

    @Insert suspend fun insert(e: EstimateEntity): Long

    @Query("UPDATE projects SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE measurements SET projectId = :projectId WHERE id = :measurementId")
    suspend fun assign(measurementId: Long, projectId: Long?)

    @Query("DELETE FROM estimates WHERE id = :id")
    suspend fun deleteEstimate(id: Long)

    @Query("UPDATE measurements SET projectId = NULL WHERE projectId = :id")
    suspend fun releaseMeasurements(id: Long)

    @Query("DELETE FROM estimates WHERE projectId = :id")
    suspend fun deleteEstimatesOf(id: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectRow(id: Long)

    /** Removes the project and its estimates; its measurements stay in the saved list. */
    @Transaction
    suspend fun delete(id: Long) {
        releaseMeasurements(id)
        deleteEstimatesOf(id)
        deleteProjectRow(id)
    }
}
