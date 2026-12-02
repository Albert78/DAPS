package de.dh.daps.common.domain.model.food

enum class FoodSortOrder {
    NAME_ASC,
    NAME_DESC,
    CARBS_ASC,
    CARBS_DESC,
    CATEGORY_ASC,
    FAVORITES_FIRST
}

object FoodSearchManager {
    fun filterAndSort(
        items: List<FoodItem>,
        query: String = "",
        categoryFilter: String? = null,
        onlyFavorites: Boolean = false,
        sortOrder: FoodSortOrder = FoodSortOrder.NAME_ASC
    ): List<FoodItem> {
        val trimmedQuery = query.trim().lowercase()
        val hasQuery = trimmedQuery.isNotEmpty()
        val hasCategory = !categoryFilter.isNullOrBlank() && categoryFilter != "ALL"

        return items.filter { item ->
            if (onlyFavorites && !item.isFavorite) {
                return@filter false
            }
            if (hasCategory && !item.category.equals(categoryFilter, ignoreCase = true)) {
                return@filter false
            }
            if (hasQuery) {
                val matchesName = item.name.lowercase().contains(trimmedQuery)
                val matchesDescription = item.description.lowercase().contains(trimmedQuery)
                val matchesCategory = item.category.lowercase().contains(trimmedQuery)
                val matchesPortion = item.portionSize.lowercase().contains(trimmedQuery)
                val matchesNotes = item.notes.lowercase().contains(trimmedQuery)
                if (!matchesName && !matchesDescription && !matchesCategory && !matchesPortion && !matchesNotes) {
                    return@filter false
                }
            }
            true
        }.sortedWith(
            when (sortOrder) {
                FoodSortOrder.NAME_ASC -> compareBy<FoodItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                FoodSortOrder.NAME_DESC -> compareByDescending<FoodItem, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                FoodSortOrder.CARBS_ASC -> compareBy<FoodItem> { it.carbsGrams }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                FoodSortOrder.CARBS_DESC -> compareByDescending<FoodItem> { it.carbsGrams }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                FoodSortOrder.CATEGORY_ASC -> compareBy<FoodItem, String>(String.CASE_INSENSITIVE_ORDER) { it.category }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                FoodSortOrder.FAVORITES_FIRST -> compareByDescending<FoodItem> { it.isFavorite }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            }
        )
    }

    fun extractCategories(items: List<FoodItem>): List<String> {
        return items.map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
}