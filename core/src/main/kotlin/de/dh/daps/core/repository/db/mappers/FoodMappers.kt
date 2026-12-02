package de.dh.daps.core.repository.db.mappers

import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.core.repository.db.entities.FoodItemEntity

fun FoodItem.toEntity() = FoodItemEntity(
    id = id,
    name = name,
    description = description,
    portion_size = portionSize,
    carbs_grams = carbsGrams,
    meal_type_id = mealTypeId,
    category = category,
    notes = notes,
    image_paths = imagePaths,
    is_favorite = isFavorite,
    created_at = createdAt,
    updated_at = updatedAt
)

fun FoodItemEntity.toModel() = FoodItem(
    id = id,
    name = name,
    description = description,
    portionSize = portion_size,
    carbsGrams = carbs_grams,
    mealTypeId = meal_type_id,
    category = category,
    notes = notes,
    imagePaths = image_paths,
    isFavorite = is_favorite,
    createdAt = created_at,
    updatedAt = updated_at
)