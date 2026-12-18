package de.dh.daps.ui.screens.foodeditor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.CarbsUnit
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.common.domain.model.therapy.MealType
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class FoodEditorUiState(
    val id: Long = ID_UNDEFINED,
    val name: String = "",
    val description: String = "",
    val portionSize: String = "",
    val carbsGrams: String = "",
    val carbsUnit: CarbsUnit = CarbsUnit.GRAMS,
    val selectedMealTypeId: String? = null,
    val category: String = "",
    val existingCategories: List<String> = emptyList(),
    val notes: String = "",
    val imagePaths: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val availableMealTypes: List<MealType> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val nameError: Boolean = false,
    val carbsError: Boolean = false
) {
    val isSaveEnabled: Boolean
        get() = name.trim().isNotEmpty() && carbsGrams.trim().isNotEmpty()
}

class FoodEditorViewModel(
    private val registry: SystemRegistry,
    private val foodId: Long?
) : ViewModel() {

    private val foodRepository = registry.foodRepository
    private val treatmentRepository = registry.treatmentRepository
    private val appPreferencesRepository = registry.appPreferencesRepository

    private val _uiState = MutableStateFlow(FoodEditorUiState())
    val uiState: StateFlow<FoodEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            foodRepository.observeCategories().collect { categories ->
                _uiState.update { current ->
                    current.copy(existingCategories = categories)
                }
            }
        }

        viewModelScope.launch {
            val mealTypes = treatmentRepository.getAllMealTypes()
            val targetId = foodId?.takeIf { it != ID_UNDEFINED }

            if (targetId != null) {
                combine(
                    foodRepository.observeFoodItemById(targetId),
                    appPreferencesRepository.carbsUnit
                ) { existingItem, unit ->
                    existingItem to unit
                }.collect { (existingItem, unit) ->
                    if (existingItem != null) {
                        _uiState.update { current ->
                            if (current.isLoading) {
                                FoodEditorUiState(
                                    id = existingItem.id,
                                    name = existingItem.name,
                                    description = existingItem.description,
                                    portionSize = existingItem.portionSize,
                                    carbsGrams = formatCarbsForInput(existingItem.carbsGrams, unit),
                                    carbsUnit = unit,
                                    selectedMealTypeId = existingItem.mealTypeId,
                                    category = existingItem.category,
                                    notes = existingItem.notes,
                                    imagePaths = existingItem.imagePaths,
                                    isFavorite = existingItem.isFavorite,
                                    availableMealTypes = mealTypes,
                                    isLoading = false
                                )
                            } else {
                                current.copy(
                                    imagePaths = existingItem.imagePaths,
                                    carbsUnit = unit
                                )
                            }
                        }
                    }
                }
            } else {
                appPreferencesRepository.carbsUnit.collect { unit ->
                    _uiState.update { current ->
                        current.copy(
                            carbsUnit = unit,
                            availableMealTypes = mealTypes,
                            isLoading = false
                        )
                    }
                }
            }
        }
    }

    fun onNameChanged(name: String) {
        _uiState.value = _uiState.value.copy(name = name, nameError = false)
    }

    fun onDescriptionChanged(description: String) {
        _uiState.value = _uiState.value.copy(description = description)
    }

    fun onPortionSizeChanged(portionSize: String) {
        _uiState.value = _uiState.value.copy(portionSize = portionSize)
    }

    fun onCarbsGramsChanged(carbs: String) {
        val currentUnit = _uiState.value.carbsUnit
        val filtered = when (currentUnit) {
            CarbsUnit.GRAMS -> carbs.filter { it.isDigit() }
            CarbsUnit.KE -> {
                val sb = StringBuilder()
                var hasSeparator = false
                for (ch in carbs) {
                    if (ch.isDigit()) {
                        sb.append(ch)
                    } else if ((ch == '.' || ch == ',') && !hasSeparator) {
                        sb.append(ch)
                        hasSeparator = true
                    }
                }
                sb.toString()
            }
        }
        _uiState.value = _uiState.value.copy(carbsGrams = filtered, carbsError = false)
    }

    fun onMealTypeSelected(mealTypeId: String?) {
        _uiState.value = _uiState.value.copy(selectedMealTypeId = mealTypeId)
    }

    fun onCategoryChanged(category: String) {
        _uiState.value = _uiState.value.copy(category = category)
    }

    fun onNotesChanged(notes: String) {
        _uiState.value = _uiState.value.copy(notes = notes)
    }

    fun onFavoriteToggled() {
        _uiState.value = _uiState.value.copy(isFavorite = !_uiState.value.isFavorite)
    }

    fun onPhotosAdded(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newPaths = uris.mapNotNull { foodRepository.saveImage(it) }
            if (newPaths.isNotEmpty()) {
                val currentList = _uiState.value.imagePaths
                _uiState.value = _uiState.value.copy(imagePaths = currentList + newPaths)
            }
        }
    }

    fun prepareCameraPhotoUri(): Pair<Uri, String>? {
        return foodRepository.createTempCameraPhotoUri()
    }

    fun onCameraPhotoCaptured(photoPath: String, success: Boolean) {
        if (success) {
            val currentList = _uiState.value.imagePaths
            _uiState.update { it.copy(imagePaths = currentList + photoPath) }
        } else {
            foodRepository.deleteImage(photoPath)
        }
    }

    fun onPhotoRemoved(imagePath: String) {
        viewModelScope.launch {
            foodRepository.deleteImage(imagePath)
            val updatedList = _uiState.value.imagePaths.filterNot { it == imagePath }
            _uiState.update { it.copy(imagePaths = updatedList) }

            val currentId = _uiState.value.id
            if (currentId != ID_UNDEFINED) {
                val existing = foodRepository.getFoodItemById(currentId)
                if (existing != null) {
                    foodRepository.saveFoodItem(existing.copy(imagePaths = updatedList))
                }
            }
        }
    }

    fun saveFoodItem(onSuccess: () -> Unit) {
        val currentState = _uiState.value
        val trimmedName = currentState.name.trim()
        val sanitizedCarbs = currentState.carbsGrams.trim().replace(',', '.')
        val rawCarbsNumber = sanitizedCarbs.toDoubleOrNull()
        val parsedCarbsGrams = if (rawCarbsNumber != null && rawCarbsNumber >= 0.0) {
            when (currentState.carbsUnit) {
                CarbsUnit.GRAMS -> rawCarbsNumber
                CarbsUnit.KE -> rawCarbsNumber * 10.0
            }
        } else null

        var hasError = false
        if (trimmedName.isEmpty()) {
            _uiState.value = _uiState.value.copy(nameError = true)
            hasError = true
        }
        if (parsedCarbsGrams == null) {
            _uiState.value = _uiState.value.copy(carbsError = true)
            hasError = true
        }

        if (hasError) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)

            val item = FoodItem(
                id = currentState.id,
                name = trimmedName,
                description = currentState.description.trim(),
                portionSize = currentState.portionSize.trim(),
                carbsGrams = parsedCarbsGrams!!,
                mealTypeId = currentState.selectedMealTypeId,
                category = currentState.category.trim(),
                notes = currentState.notes.trim(),
                imagePaths = currentState.imagePaths,
                isFavorite = currentState.isFavorite
            )

            foodRepository.saveFoodItem(item)
            _uiState.value = _uiState.value.copy(isSaving = false)
            onSuccess()
        }
    }

    fun deleteFoodItem(onSuccess: () -> Unit) {
        val id = _uiState.value.id
        if (id == ID_UNDEFINED) return

        viewModelScope.launch {
            foodRepository.deleteFoodItem(id)
            onSuccess()
        }
    }

    private fun formatCarbsForInput(carbsGrams: Double, unit: CarbsUnit): String {
        if (carbsGrams == 0.0) return ""
        return when (unit) {
            CarbsUnit.GRAMS -> {
                if (carbsGrams % 1.0 == 0.0) carbsGrams.toLong().toString()
                else carbsGrams.toString()
            }
            CarbsUnit.KE -> {
                val ke = carbsGrams / 10.0
                if (ke % 1.0 == 0.0) ke.toLong().toString()
                else String.format(Locale.US, "%.1f", ke)
            }
        }
    }

    companion object {
        class Factory(private val registry: SystemRegistry, private val foodId: Long?) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return FoodEditorViewModel(registry, foodId) as T
            }
        }
    }
}