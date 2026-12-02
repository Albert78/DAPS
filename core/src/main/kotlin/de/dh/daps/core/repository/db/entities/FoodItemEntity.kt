package de.dh.daps.core.repository.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Timestamp

/**
 * Room entity representing an item in the food library table.
 */
@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = ID_UNDEFINED,
    val name: String,
    val description: String = "",
    val portion_size: String = "",
    val carbs_grams: Double,
    val meal_type_id: String? = null,
    val category: String = "",
    val notes: String = "",
    val image_paths: List<String> = emptyList(),
    val is_favorite: Boolean = false,
    val created_at: Timestamp = Timestamp.now(),
    val updated_at: Timestamp = Timestamp.now()
)