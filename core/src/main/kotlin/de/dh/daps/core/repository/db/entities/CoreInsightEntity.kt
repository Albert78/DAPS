package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.BgDelta
import de.dh.daps.common.domain.model.data.BgValue
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.core.aps.CoreReasoning

@Entity(tableName = "core_insights")
data class CoreInsightEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val timestamp: Timestamp,
    val bg_original: BgValue,
    val bg_filtered: BgValue,
    val deviation_per_tick: BgDelta,
    val future_active_insulin: InsulinAmount,
    val future_active_carbs: Double,
    val predicted_bg_at_correction: BgValue,
    val target_bg: BgValue,
    val isf: BgDelta,
    val cr: Double,
    val action_bolus: InsulinAmount? = null,
    val action_temp_basal_percent: Int? = null,
    val action_temp_basal_duration: Minutes? = null,
    val reasoning: CoreReasoning
)