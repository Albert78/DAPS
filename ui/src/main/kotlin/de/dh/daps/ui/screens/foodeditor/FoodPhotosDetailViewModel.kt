package de.dh.daps.ui.screens.foodeditor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.core.SystemRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class FoodPhotosDetailUiState(
    val foodItem: FoodItem? = null,
    val title: String = "",
    val subTitle: String = "",
    val imagePaths: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val isEditable: Boolean = true,
    val isLoading: Boolean = true
)

class FoodPhotosDetailViewModel(
    private val registry: SystemRegistry,
    private val foodId: Long,
    initialIndex: Int = 0,
    isEditable: Boolean = true
) : ViewModel() {

    private val foodRepository = registry.foodRepository

    private val _uiState = MutableStateFlow(
        FoodPhotosDetailUiState(
            currentIndex = initialIndex,
            isEditable = isEditable
        )
    )
    val uiState: StateFlow<FoodPhotosDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            foodRepository.observeFoodItemById(foodId).collect { item ->
                if (item != null) {
                    _uiState.update { currentState ->
                        val paths = item.imagePaths
                        val validIndex = if (paths.isEmpty()) 0 else currentState.currentIndex.coerceIn(0, paths.size - 1)
                        currentState.copy(
                            foodItem = item,
                            title = item.name,
                            subTitle = item.portionSize,
                            imagePaths = paths,
                            currentIndex = validIndex,
                            isLoading = false
                        )
                    }
                } else {
                    _uiState.update { currentState ->
                        currentState.copy(
                            foodItem = null,
                            isLoading = false
                        )
                    }
                }
            }
        }
    }

    fun onSelectPhoto(index: Int) {
        val paths = _uiState.value.imagePaths
        if (paths.isEmpty()) return
        val clamped = index.coerceIn(0, paths.size - 1)
        _uiState.update { it.copy(currentIndex = clamped) }
    }

    fun onNextPhoto() {
        val paths = _uiState.value.imagePaths
        val current = _uiState.value.currentIndex
        if (current < paths.size - 1) {
            _uiState.update { it.copy(currentIndex = current + 1) }
        }
    }

    fun onPreviousPhoto() {
        val current = _uiState.value.currentIndex
        if (current > 0) {
            _uiState.update { it.copy(currentIndex = current - 1) }
        }
    }

    fun onMovePhotoLeft() {
        val currentState = _uiState.value
        if (!currentState.isEditable) return
        val currentIdx = currentState.currentIndex
        val item = currentState.foodItem ?: return
        val paths = currentState.imagePaths.toMutableList()

        if (currentIdx > 0 && currentIdx < paths.size) {
            val temp = paths[currentIdx]
            paths[currentIdx] = paths[currentIdx - 1]
            paths[currentIdx - 1] = temp

            val newIdx = currentIdx - 1
            viewModelScope.launch {
                val updatedItem = item.copy(imagePaths = paths)
                foodRepository.saveFoodItem(updatedItem)
                _uiState.update { it.copy(currentIndex = newIdx) }
            }
        }
    }

    fun onMovePhotoRight() {
        val currentState = _uiState.value
        if (!currentState.isEditable) return
        val currentIdx = currentState.currentIndex
        val item = currentState.foodItem ?: return
        val paths = currentState.imagePaths.toMutableList()

        if (currentIdx >= 0 && currentIdx < paths.size - 1) {
            val temp = paths[currentIdx]
            paths[currentIdx] = paths[currentIdx + 1]
            paths[currentIdx + 1] = temp

            val newIdx = currentIdx + 1
            viewModelScope.launch {
                val updatedItem = item.copy(imagePaths = paths)
                foodRepository.saveFoodItem(updatedItem)
                _uiState.update { it.copy(currentIndex = newIdx) }
            }
        }
    }

    fun onDeletePhoto(onAllPhotosDeleted: () -> Unit = {}) {
        val currentState = _uiState.value
        if (!currentState.isEditable) return
        val item = currentState.foodItem ?: return
        val currentIdx = currentState.currentIndex
        val paths = currentState.imagePaths

        if (currentIdx in paths.indices) {
            val pathToDelete = paths[currentIdx]
            val remainingPaths = paths.filterNot { it == pathToDelete }

            viewModelScope.launch {
                foodRepository.deleteImage(pathToDelete)
                val updatedItem = item.copy(imagePaths = remainingPaths)
                foodRepository.saveFoodItem(updatedItem)

                val newIdx = if (remainingPaths.isEmpty()) 0 else currentIdx.coerceAtMost(remainingPaths.size - 1)
                _uiState.update {
                    it.copy(currentIndex = newIdx)
                }

                if (remainingPaths.isEmpty()) {
                    onAllPhotosDeleted()
                }
            }
        }
    }

    fun exportCurrentPhotoToGallery(): Boolean {
        val currentState = _uiState.value
        val paths = currentState.imagePaths
        val currentIdx = currentState.currentIndex
        if (currentIdx in paths.indices) {
            val currentPath = paths[currentIdx]
            return foodRepository.exportToGallery(currentPath)
        }
        return false
    }

    fun createTempCropPhotoUri(): Pair<Uri, String>? {
        return foodRepository.createTempCameraPhotoUri()
    }

    fun onPhotoCropped(croppedPath: String) {
        val currentState = _uiState.value
        if (!currentState.isEditable) return
        val item = currentState.foodItem ?: return
        val currentIdx = currentState.currentIndex
        val paths = currentState.imagePaths.toMutableList()

        if (currentIdx in paths.indices) {
            val croppedFile = File(croppedPath)
            if (!croppedFile.exists() || croppedFile.length() == 0L) return

            val oldPath = paths[currentIdx]
            paths[currentIdx] = croppedPath

            viewModelScope.launch {
                foodRepository.deleteImage(oldPath)
                val updatedItem = item.copy(imagePaths = paths)
                foodRepository.saveFoodItem(updatedItem)
                _uiState.update { it.copy(imagePaths = paths) }
            }
        }
    }

    companion object {
        class Factory(
            private val registry: SystemRegistry,
            private val foodId: Long,
            private val initialIndex: Int = 0,
            private val isEditable: Boolean = true
        ) : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                return FoodPhotosDetailViewModel(registry, foodId, initialIndex, isEditable) as T
            }
        }
    }
}