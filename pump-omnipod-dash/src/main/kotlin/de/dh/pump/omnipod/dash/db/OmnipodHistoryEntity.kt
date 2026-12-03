package de.dh.pump.omnipod.dash.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "omnipod_history")
data class OmnipodHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp_ms: Long,
    val event_type: OmnipodHistoryEventType,
    val detail_text: String,
    val units_delivered: Double
)