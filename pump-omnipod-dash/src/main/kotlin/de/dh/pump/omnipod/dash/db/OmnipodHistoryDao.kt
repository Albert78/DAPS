package de.dh.pump.omnipod.dash.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OmnipodHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: OmnipodHistoryEntity)

    @Query("SELECT * FROM omnipod_history ORDER BY timestamp_ms DESC")
    fun getAllEvents(): Flow<List<OmnipodHistoryEntity>>

    @Query("SELECT * FROM omnipod_history ORDER BY timestamp_ms DESC LIMIT :limit")
    suspend fun getRecentEvents(limit: Int): List<OmnipodHistoryEntity>

    @Query("SELECT * FROM omnipod_history WHERE timestamp_ms >= :sinceMs ORDER BY timestamp_ms ASC")
    suspend fun getEventsSince(sinceMs: Long): List<OmnipodHistoryEntity>

    @Query("DELETE FROM omnipod_history WHERE timestamp_ms < :beforeMs")
    suspend fun deleteEventsOlderThan(beforeMs: Long)

    @Query("DELETE FROM omnipod_history")
    suspend fun clearAll()
}