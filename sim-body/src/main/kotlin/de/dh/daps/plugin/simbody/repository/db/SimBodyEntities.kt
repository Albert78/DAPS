package de.dh.daps.plugin.simbody.repository.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinOrigin

@Entity(tableName = "sim_history")
data class SimHistoryEntity(
    @PrimaryKey
    val timestamp: Timestamp,
    val bg_mg_dl: Double,
    val carb_impact: Double,
    val insulin_impact: Double,
    val endogenous_impact: Double,
    val exercise_impact: Double,
    val stress_impact: Double
)

@Entity(tableName = "simulation_state")
data class SimulationStateEntity(
    @PrimaryKey val id: Int = 0, // Only one state entry
    val last_simulation_timestamp: Timestamp,
    val exercise_intensity: Double,
    val stress_level: Double,
    val illness_factor: Double,
    val is_sensor_enabled: Boolean = true,
    val sensor_noise_factor: Double = 0.0,
    val sensor_drift: Double = 0.0
)

@Entity(tableName = "sim_events")
data class SimEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: String, // "MEAL" or "BOLUS"
    val timestamp: Timestamp,
    val amount: InsulinAmount,
    val detail_id: String? = null, // MealType ID or InsulinType ID
    val insulin_origin: InsulinOrigin? = null
)

@Entity(tableName = "body_profiles")
data class BodyProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val isf_blocks: String, // JSON
    val cr_blocks: String, // JSON
    val liver_glucose_output_blocks: String, // JSON
    val is_active: Boolean = false
)

@Entity(tableName = "pump_state")
data class PumpStateEntity(
    @PrimaryKey val id: Int = 0,
    val battery_level: Double,
    val reservoir_level: Double,
    val is_occluded: Boolean,
    val is_primed: Boolean,
    val has_hardware_error: Boolean,
    val is_broken: Boolean,
    val is_suspended: Boolean = false,
    val last_basal_delivery_timestamp: Timestamp,
    val temp_basal_percent: Int?,
    val temp_basal_expiry: Timestamp? = null
)

enum class PumpDeliveryType {
    Bolus, Basal, Tbr
}

@Entity(tableName = "pump_history")
data class PumpHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Timestamp,
    val amount: InsulinAmount,
    val delivery_type: PumpDeliveryType
)