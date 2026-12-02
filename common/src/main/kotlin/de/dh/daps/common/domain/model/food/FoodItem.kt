package de.dh.daps.common.domain.model.food

import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Timestamp

/**
 * Domain model representing an item in the food library (Essensbibliothek).
 */
data class FoodItem(
    val id: Long = ID_UNDEFINED,
    val name: String,
    val description: String = "",
    val portionSize: String = "",
    val carbsGrams: Double,
    val mealTypeId: String? = null,
    val category: String = "",
    val notes: String = "",
    val imagePaths: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)