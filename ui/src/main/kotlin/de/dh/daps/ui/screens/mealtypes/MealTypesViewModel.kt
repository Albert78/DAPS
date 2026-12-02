package de.dh.daps.ui.screens.mealtypes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.ui.common.composables.isStandardMealType
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MealTypesUiState(
    val mealTypes: List<MealType> = emptyList(),
    val isLoading: Boolean = false
)

class MealTypesViewModel(
    registry: SystemRegistry
) : ViewModel() {

    private val treatmentRepository = registry.treatmentRepository

    val uiState: StateFlow<MealTypesUiState> = treatmentRepository.observeMealTypes()
        .map { MealTypesUiState(mealTypes = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MealTypesUiState(isLoading = true)
        )

    fun deleteMealType(mealType: MealType) {
        if (mealType.isStandardMealType()) return
        viewModelScope.launch {
            treatmentRepository.deleteMealType(mealType)
        }
    }

    fun toggleFavorite(mealType: MealType) {
        viewModelScope.launch {
            treatmentRepository.toggleFavorite(mealType)
        }
    }

    fun moveMealTypeUp(mealType: MealType) {
        val favorites = uiState.value.mealTypes.filter { it.isFavorite }.toMutableList()
        val index = favorites.indexOfFirst { it.id == mealType.id }
        if (index > 0) {
            val item = favorites.removeAt(index)
            favorites.add(index - 1, item)
            viewModelScope.launch {
                treatmentRepository.updateMealTypeOrders(favorites)
            }
        }
    }

    fun moveMealTypeDown(mealType: MealType) {
        val favorites = uiState.value.mealTypes.filter { it.isFavorite }.toMutableList()
        val index = favorites.indexOfFirst { it.id == mealType.id }
        if (index >= 0 && index < favorites.size - 1) {
            val item = favorites.removeAt(index)
            favorites.add(index + 1, item)
            viewModelScope.launch {
                treatmentRepository.updateMealTypeOrders(favorites)
            }
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MealTypesViewModel(registry) as T
            }
        }
    }
}