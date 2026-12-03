package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED

/**
 * Entity for an alert profile.
 */
@Entity(tableName = "alert_profiles")
data class AlertProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = ID_UNDEFINED,
    val name: String,
    val is_default: Boolean = false,
    val is_active: Boolean = false,
    val alarm_defaults_json: String,
    val alarm_overrides_json: String = "{}",
    val recommendation_default_json: String,
    val recommendation_overrides_json: String = "{}",
    val reminder_default_json: String,
    val reminder_overrides_json: String = "{}"
)