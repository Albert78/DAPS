package de.dh.daps.core.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages local image storage for food library items.
 * Images are stored in context.filesDir/food_images/
 */
class FoodImageManager(private val context: Context) {
    private val imagesDir: File
        get() = File(context.filesDir, "food_images").apply {
            if (!exists()) {
                mkdirs()
            }
        }

    /**
     * Creates a temporary file and content Uri for capturing a photo with the camera.
     * Returns a Pair of (Uri, absoluteFilePath).
     */
    fun createTempCameraPhotoUri(): Pair<Uri, String>? {
        return try {
            val fileName = "food_${UUID.randomUUID()}.jpg"
            val targetFile = File(imagesDir, fileName)
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, targetFile)
            Pair(uri, targetFile.absolutePath)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Copies an image from the given Uri into local app storage and returns its absolute path.
     */
    fun saveImage(sourceUri: Uri): String? {
        return try {
            val fileName = "food_${UUID.randomUUID()}.jpg"
            val targetFile = File(imagesDir, fileName)

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
            targetFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Exports an image file at imagePath to the device's public photo gallery using MediaStore.
     */
    fun exportToGallery(imagePath: String?): Boolean {
        if (imagePath.isNullOrEmpty()) return false
        val sourceFile = File(imagePath)
        if (!sourceFile.exists()) return false

        val fileName = "DAPS_${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DAPS")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return false

        return try {
            resolver.openOutputStream(uri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            false
        }
    }

    /**
     * Deletes an image file given its absolute path.
     */
    fun deleteImage(imagePath: String?) {
        if (imagePath.isNullOrEmpty()) return
        try {
            val file = File(imagePath)
            if (file.exists() && file.parentFile?.absolutePath == imagesDir.absolutePath) {
                file.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Deletes multiple image files given their absolute paths.
     */
    fun deleteImages(imagePaths: List<String>) {
        imagePaths.forEach { deleteImage(it) }
    }

    /**
     * Deletes all saved food images (e.g. on database wipe/reset).
     */
    fun deleteAllImages() {
        try {
            if (imagesDir.exists()) {
                imagesDir.listFiles()?.forEach { it.delete() }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Exports all image files into a subfolder in targetDir for backup.
     */
    fun exportImagesToDirectory(targetDir: File) {
        try {
            val backupImagesDir = File(targetDir, "food_images").apply { mkdirs() }
            if (imagesDir.exists()) {
                imagesDir.listFiles()?.forEach { file ->
                    file.copyTo(File(backupImagesDir, file.name), overwrite = true)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Imports image files from sourceDir into local food images storage.
     */
    fun importImagesFromDirectory(sourceDir: File) {
        try {
            val backupImagesDir = File(sourceDir, "food_images")
            if (backupImagesDir.exists()) {
                backupImagesDir.listFiles()?.forEach { file ->
                    file.copyTo(File(imagesDir, file.name), overwrite = true)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}