package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Tick
import de.dh.daps.common.domain.model.data.Timestamp

@Entity(tableName = "tick_metrics")
data class TickMetricEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val tick: Tick,
    val handler_name: String,
    val start_time: Timestamp,
    val end_time: Timestamp
)