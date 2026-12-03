package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Timestamp

@Entity(tableName = "wakeup_metrics")
data class WakeupMetricEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val tag: String,
    val wakeup_id: Int?,
    val scheduled_time: Timestamp,
    val dispatch_time: Timestamp,
    val on_wakeup_start_time: Timestamp?,
    val on_wakeup_end_time: Timestamp?
)