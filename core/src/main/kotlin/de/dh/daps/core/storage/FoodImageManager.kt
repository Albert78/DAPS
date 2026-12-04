package de.dh.daps.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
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
            normalizeImageOrientation(targetFile.absolutePath)
            targetFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Reads EXIF orientation from an image file and physically rotates the bitmap on disk if needed.
     */
    fun normalizeImageOrientation(imagePath: String) {
        try {
            val file = File(imagePath)
            if (!file.exists()) return

            val exif = ExifInterface(imagePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            if (rotationDegrees != 0f) {
                val bitmap = BitmapFactory.decodeFile(imagePath) ?: return
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                )
                FileOutputStream(file).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                if (rotated != bitmap) {
                    bitmap.recycle()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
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