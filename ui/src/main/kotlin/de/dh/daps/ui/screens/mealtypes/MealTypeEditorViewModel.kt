package de.dh.daps.ui.screens.mealtypes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.data.Minutes
import de.dh.daps.common.domain.model.therapy.CarbCurveComponentData
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

data class MealTypeEditorUiState(
    val id: String? = null,
    val name: String = "",
    val symbol: String? = null,
    val catInput: String = "180",
    val components: List<CarbCurveComponentData> = listOf(CarbCurveComponentData(100, Minutes(30))),
    val favoriteSortOrder: Int? = null,
    val isSaving: Boolean = false,
    val isLoading: Boolean = false
) {
    val catMinutes: Int?
        get() = catInput.toIntOrNull()?.takeIf { it > 0 }

    val isValid: Boolean
        get() {
            val nameValid = name.isNotBlank()
            val catValid = catMinutes != null
            val componentsValid = components.isNotEmpty()
            val weightSum = components.sumOf { it.weight }
            val sumValid = abs(weightSum - 100) == 0
            return nameValid && catValid && componentsValid && sumValid
        }
}

class MealTypeEditorViewModel(
    private val registry: SystemRegistry,
    private val mealTypeId: String?
) : ViewModel() {

    private val treatmentRepository = registry.treatmentRepository
    private val _uiState = MutableStateFlow(MealTypeEditorUiState())
    val uiState: StateFlow<MealTypeEditorUiState> = _uiState.asStateFlow()

    init {
        if (mealTypeId != null) {
            loadMealType(mealTypeId)
        }
    }

    private fun loadMealType(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val mealType = treatmentRepository.getAllMealTypes().find { it.id == id }
            if (mealType != null) {
                _uiState.update {
                    it.copy(
                        id = mealType.id,
                        name = mealType.name,
                        symbol = mealType.symbol,
                        catInput = mealType.cat.value.toString(),
                        components = mealType.components,
                        favoriteSortOrder = mealType.favoriteSortOrder,
                        isLoading = false
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun onNameChange(name: String) {
        _uiState.update { it.copy(name = name) }
    }

    fun onSymbolChange(symbol: String) {
        val singleChar = symbol.take(1)
        _uiState.update { it.copy(symbol = singleChar.ifBlank { null }) }
    }

    fun onCatInputChange(catInput: String) {
        _uiState.update { it.copy(catInput = catInput) }
    }

    fun onComponentsChange(components: List<CarbCurveComponentData>) {
        _uiState.update { it.copy(components = components) }
    }

    fun save(onSuccess: () -> Unit) {
        val state = _uiState.value
        val catVal = state.catMinutes ?: return
        if (!state.isValid) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val favoriteSortOrder = state.favoriteSortOrder
            val mealType = MealType(
                id = state.id ?: UUID.randomUUID().toString(),
                name = state.name,
                symbol = state.symbol,
                cat = Minutes(catVal.toShort()),
                components = state.components,
                favoriteSortOrder = favoriteSortOrder
            )
            treatmentRepository.insertOrUpdateMealType(mealType)
            onSuccess()
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry, private val mealTypeId: String?) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return MealTypeEditorViewModel(registry, mealTypeId) as T
            }
        }
    }
}