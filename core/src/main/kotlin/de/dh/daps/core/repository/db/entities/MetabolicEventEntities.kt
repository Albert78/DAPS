package de.dh.daps.core.repository.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.RoomWarnings
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.therapy.InsulinAmount
import de.dh.daps.common.domain.model.therapy.InsulinOrigin
import de.dh.daps.common.domain.model.therapy.InsulinStatus

@Entity(
    tableName = "meal_type"
)
data class MealTypeEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val symbol: String? = null,
    val curve_components: String,
    val cat: Minutes,
    @ColumnInfo(name = "favorite_sort_order")
    val favoriteSortOrder: Int? = null
)

@Entity(
    tableName = "meal",
    foreignKeys = [
        ForeignKey(
            entity = MealTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["meal_type_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
@Suppress(RoomWarnings.MISSING_INDEX_ON_FOREIGN_KEY_CHILD)
data class MealEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val meal_type_id: String,
    val timestamp: Timestamp,
    val carbGrams: Double,
    val description: String = "",
    val administeredInsulinAmount: InsulinAmount = InsulinAmount.ZERO
)

@Entity(
    tableName = "insulin_type"
)
data class InsulinTypeEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val active_substance: String?,
    val peak: Minutes,
    val dia: Minutes
)

@Entity(
    tableName = "insulin",
    foreignKeys = [
        ForeignKey(
            entity = InsulinTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["insulin_type_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("timestamp")]
)
@Suppress(RoomWarnings.MISSING_INDEX_ON_FOREIGN_KEY_CHILD)
data class InsulinEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val insulin_type_id: String,
    val timestamp: Timestamp,
    val amount: InsulinAmount,
    val origin: InsulinOrigin,
    val basal: Boolean = false,
    val correction: Boolean = false,
    val meal: Boolean = false,
    val status: InsulinStatus = InsulinStatus.Confirmed,
    val pump_id: String? = null
)

@Entity(
    tableName = "deferred_bolus",
    foreignKeys = [
        ForeignKey(
            entity = MealEntity::class,
            parentColumns = ["id"],
            childColumns = ["meal_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("meal_id")]
)
data class DeferredBolusEntity(
    @PrimaryKey(autoGenerate = true)
    var id: Long = ID_UNDEFINED,
    val timestamp: Timestamp,
    val amount: Double,
    val meal_id: Long? = null
)