package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.retention.RetentionOption
import de.dh.daps.common.domain.model.retention.RetentionPolicySettings

@Entity(tableName = "retention_settings")
data class RetentionSettingsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = ID_UNDEFINED,
    val glucose_readings: RetentionOption,
    val therapy_history: RetentionOption,
    val device_hardware_logs: RetentionOption,
    val reminders: RetentionOption,
    val system_metrics: RetentionOption,
    val other: RetentionOption
)

fun RetentionSettingsEntity.toModel(): RetentionPolicySettings {
    return RetentionPolicySettings(
        glucoseReadings = glucose_readings,
        therapyHistory = therapy_history,
        deviceHardwareLogs = device_hardware_logs,
        reminders = reminders,
        systemMetrics = system_metrics,
        other = other
    )
}

fun RetentionPolicySettings.toEntity(id: Long = ID_UNDEFINED): RetentionSettingsEntity {
    return RetentionSettingsEntity(
        id = id,
        glucose_readings = glucoseReadings,
        therapy_history = therapyHistory,
        device_hardware_logs = deviceHardwareLogs,
        reminders = reminders,
        system_metrics = systemMetrics,
        other = other
    )
}