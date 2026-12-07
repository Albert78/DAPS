package de.dh.daps.core.repository

import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.core.aps.CoreInsight
import de.dh.daps.core.repository.db.AppDatabase
import de.dh.daps.core.repository.db.mappers.toDomain
import de.dh.daps.core.repository.db.mappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SystemMetricsRepository(private val appDatabase: AppDatabase) {
    private val dao = appDatabase.systemMetricsDao()

    suspend fun saveInsight(insight: CoreInsight) {
        dao.insert(insight.toEntity())
    }

    suspend fun saveWakeupMetric(metric: WakeupMetric) {
        dao.insertWakeupMetric(metric.toEntity())
    }

    suspend fun saveTickMetric(metric: TickHandlerMetric) {
        dao.insertTickMetric(metric.toEntity())
    }

    fun observeInsights(): Flow<List<CoreInsight>> {
        return dao.observeAll().map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeInsightsRange(from: Timestamp, to: Timestamp): Flow<List<CoreInsight>> {
        return dao.observeInsightsRange(from.ms, to.ms).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeInsightsSince(since: Timestamp): Flow<List<CoreInsight>> {
        return dao.observeInsightsSince(since.ms).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun pruneOldInsights(olderThan: Timestamp) {
        dao.pruneOlderThan(olderThan.ms)
        dao.pruneWakeupMetricsOlderThan(olderThan.ms)
        dao.pruneTickMetricsOlderThan(olderThan.ms)
    }
}