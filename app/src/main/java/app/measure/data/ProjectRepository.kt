package app.measure.data

class ProjectRepository(private val dao: ProjectDao, private val clock: () -> Long = System::currentTimeMillis) {
    fun observeAll() = dao.observeAll()
    fun observe(id: Long) = dao.observe(id)
    fun observeMeasurements(id: Long) = dao.observeMeasurements(id)
    fun observeEstimates(id: Long) = dao.observeEstimates(id)

    suspend fun create(name: String): Long {
        require(isValidName(name)) { "name must not be blank" }
        return dao.insert(ProjectEntity(name = name.trim(), createdAt = clock()))
    }

    suspend fun rename(id: Long, name: String) {
        require(isValidName(name)) { "name must not be blank" }
        dao.rename(id, name.trim())
    }

    suspend fun assign(measurementId: Long, projectId: Long?) = dao.assign(measurementId, projectId)
    suspend fun addEstimate(e: EstimateEntity) = dao.insert(e.copy(createdAt = clock()))
    suspend fun deleteEstimate(id: Long) = dao.deleteEstimate(id)
    suspend fun delete(id: Long) = dao.delete(id)
}
