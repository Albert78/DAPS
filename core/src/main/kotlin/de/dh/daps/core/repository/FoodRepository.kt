package de.dh.daps.core.repository

import android.net.Uri
import de.dh.daps.common.ID_UNDEFINED
import de.dh.daps.common.domain.model.data.Timestamp
import de.dh.daps.common.domain.model.food.FoodItem
import de.dh.daps.core.repository.db.AppDatabase
import de.dh.daps.core.repository.db.mappers.toEntity
import de.dh.daps.core.repository.db.mappers.toModel
import de.dh.daps.core.storage.FoodImageManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * Repository for managing known food items and their nutritional values and photos.
 */
class FoodRepository(
    private val appDatabase: AppDatabase,
    private val foodImageManager: FoodImageManager
) {
    private val foodDao get() = appDatabase.foodDao()

    fun observeAllFoodItems(): Flow<List<FoodItem>> {
        return foodDao.observeAllFoodItems().map { list ->
            list.map { it.toModel() }
        }
    }

    suspend fun getAllFoodItems(): List<FoodItem> {
        return foodDao.getAllFoodItems().map { it.toModel() }
    }

    suspend fun getFoodItemById(id: Long): FoodItem? {
        return foodDao.getFoodItemById(id)?.toModel()
    }

    fun observeFoodItemById(id: Long): Flow<FoodItem?> {
        return foodDao.observeFoodItemById(id).map { it?.toModel() }
    }

    fun observeCategories(): Flow<List<String>> {
        return foodDao.observeCategories()
    }

    suspend fun getCategories(): List<String> {
        return foodDao.getCategories()
    }

    suspend fun saveFoodItem(foodItem: FoodItem): Long {
        val now = Timestamp.now()
        val itemToSave = if (foodItem.id == ID_UNDEFINED) {
            foodItem.copy(createdAt = now, updatedAt = now)
        } else {
            foodItem.copy(updatedAt = now)
        }
        return foodDao.insertFoodItem(itemToSave.toEntity())
    }

    suspend fun insertFoodItems(foodItems: List<FoodItem>) {
        foodDao.insertFoodItems(foodItems.map { it.toEntity() })
    }

    suspend fun toggleFavorite(foodId: Long) {
        val item = foodDao.getFoodItemById(foodId) ?: return
        val updated = item.copy(
            is_favorite = !item.is_favorite,
            updated_at = Timestamp.now()
        )
        foodDao.updateFoodItem(updated)
    }

    suspend fun deleteFoodItem(foodId: Long) {
        val item = foodDao.getFoodItemById(foodId)
        if (item != null) {
            foodImageManager.deleteImages(item.image_paths)
            foodDao.deleteFoodItem(foodId)
        }
    }

    suspend fun deleteAllFoodItems() {
        foodImageManager.deleteAllImages()
        foodDao.deleteAllFoodItems()
    }

    fun saveImage(sourceUri: Uri): String? {
        return foodImageManager.saveImage(sourceUri)
    }

    fun createTempCameraPhotoUri(): Pair<Uri, String>? {
        return foodImageManager.createTempCameraPhotoUri()
    }

    fun exportToGallery(imagePath: String?): Boolean {
        return foodImageManager.exportToGallery(imagePath)
    }

    fun deleteImage(imagePath: String?) {
        foodImageManager.deleteImage(imagePath)
    }

    fun deleteImages(imagePaths: List<String>) {
        foodImageManager.deleteImages(imagePaths)
    }

    fun exportImagesToDirectory(targetDir: File) {
        foodImageManager.exportImagesToDirectory(targetDir)
    }

    fun importImagesFromDirectory(sourceDir: File) {
        foodImageManager.importImagesFromDirectory(sourceDir)
    }
}