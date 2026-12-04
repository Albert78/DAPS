package de.dh.daps.core.repository

import de.dh.daps.common.domain.model.cgm.DataProvider
import de.dh.daps.common.domain.model.cgm.SensorType
import de.dh.daps.common.domain.model.data.BgReading
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.core.repository.db.AppDatabase
import de.dh.daps.core.repository.db.dao.ProviderDao
import de.dh.daps.core.repository.db.entities.DataProviderEntity
import de.dh.daps.core.repository.db.entities.SensorTypeEntity
import de.dh.daps.core.repository.db.mappers.toEntity
import de.dh.daps.core.repository.db.mappers.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Repository for glucose related data, including sensor types and data providers.
 */
class GlucoseRepository(appDatabase: AppDatabase) {
    private val providerDao: ProviderDao = appDatabase.providerDao()

    private val _currentBg = MutableStateFlow<BgReading?>(null)
    val currentBg: StateFlow<BgReading?> = _currentBg.asStateFlow()

    var lastBg: BgReading? = null
        private set

    suspend fun initialize() {
        val readings = loadBgReadings(from = Timestamp.now().minus(Minutes(20)))
        _currentBg.value = readings.lastOrNull()
        lastBg = if (readings.size >= 2) readings[readings.size - 2] else null
    }

    suspend fun addReading(
        reading: BgReading,
        dataProvider: DataProvider,
        sourceSensor: SensorType
    ) {
        insertDataProviderGlucoseReading(reading, dataProvider, sourceSensor)

        val current = _currentBg.value
        if (current == null) {
            _currentBg.value = reading
        } else if (reading.timestamp > current.timestamp) {
            lastBg = current
            _currentBg.value = reading
        } else if (reading.timestamp == current.timestamp) {
            _currentBg.value = reading
        }
    }

    fun observeBgReadingsSince(from: Timestamp): Flow<List<BgReading>> = providerDao.observeReadingsSince(from)
        .map { entities -> entities.map { it.toModel() } }

    fun observeBgReadingsRange(from: Timestamp, to: Timestamp): Flow<List<BgReading>> = providerDao.observeReadingsRange(from, to)
        .map { entities -> entities.map { it.toModel() } }

    suspend fun getOrCreateSensorTypeByName(name: String): SensorType {
        var entity = providerDao.getSensorTypeByName(name)
        if (entity == null) {
            entity = SensorTypeEntity(name = name)
            val id = providerDao.insertSensorType(entity)
            if (id != -1L) {
                entity.id = id
            }
        }
        return entity.toModel()
    }

    suspend fun getOrCreateDataProvider(glucoseSourceId: String): DataProvider {
        var entity = providerDao.getDataProviderByName(glucoseSourceId)
        if (entity == null) {
            entity = DataProviderEntity(name = glucoseSourceId)
            val id = providerDao.insertDataProvider(entity)
            if (id != -1L) {
                entity.id = id
            }
        }
        return entity.toModel()
    }

    /**
     * Insert the given glucose reading from a data provider to the database.
     */
    suspend fun insertDataProviderGlucoseReading(reading: BgReading, dataProvider: DataProvider, sourceSensor: SensorType) {
        val entity = reading.toEntity(dataProvider.id, sourceSensor.id)
        val id = providerDao.insertGlucoseReading(entity)
        if (id != -1L) {
            reading.id = id
        }
    }

    /**
     * Loads glucose readings from the database that were recorded after the given timestamp.
     */
    suspend fun loadBgReadings(from: Timestamp): List<BgReading> {
        return providerDao.getReadingsFromTime(from)
            .map { it.toModel() }
    }
}