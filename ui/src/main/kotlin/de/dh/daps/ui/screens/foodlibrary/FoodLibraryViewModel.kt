package de.dh.daps.ui.screens.foodlibrary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.common.domain.model.food.FoodSearchManager
import de.dh.daps.common.domain.model.food.FoodSortOrder
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class FoodLibraryUiState(
    val isLoading: Boolean = true,
    val items: List<FoodItem> = emptyList(),
    val filteredItems: List<FoodItem> = emptyList(),
    val categories: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String? = null,
    val onlyFavorites: Boolean = false,
    val sortOrder: FoodSortOrder = FoodSortOrder.NAME_ASC
)

class FoodLibraryViewModel(
    private val registry: SystemRegistry
) : ViewModel() {

    private val foodRepository = registry.foodRepository

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<String?>(null)
    private val _onlyFavorites = MutableStateFlow(false)
    private val _sortOrder = MutableStateFlow(FoodSortOrder.NAME_ASC)

    private val _uiState = MutableStateFlow(FoodLibraryUiState())
    val uiState: StateFlow<FoodLibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                foodRepository.observeAllFoodItems(),
                _searchQuery,
                _selectedCategory,
                _onlyFavorites,
                _sortOrder
            ) { allItems, query, category, favorites, sort ->
                val categories = FoodSearchManager.extractCategories(allItems)
                val filtered = FoodSearchManager.filterAndSort(
                    items = allItems,
                    query = query,
                    categoryFilter = category,
                    onlyFavorites = favorites,
                    sortOrder = sort
                )
                FoodLibraryUiState(
                    isLoading = false,
                    items = allItems,
                    filteredItems = filtered,
                    categories = categories,
                    searchQuery = query,
                    selectedCategory = category,
                    onlyFavorites = favorites,
                    sortOrder = sort
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: String?) {
        _selectedCategory.value = category
    }

    fun onToggleFavoritesOnly() {
        _onlyFavorites.value = !_onlyFavorites.value
    }

    fun onSortOrderChanged(sortOrder: FoodSortOrder) {
        _sortOrder.value = sortOrder
    }

    fun onToggleFavorite(foodId: Long) {
        viewModelScope.launch {
            foodRepository.toggleFavorite(foodId)
        }
    }

    fun onDeleteFoodItem(foodId: Long) {
        viewModelScope.launch {
            foodRepository.deleteFoodItem(foodId)
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return FoodLibraryViewModel(registry) as T
            }
        }
    }
}