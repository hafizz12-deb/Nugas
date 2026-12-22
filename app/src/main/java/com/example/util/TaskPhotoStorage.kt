package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

private const val TAG = "TaskPhotoStorage"
private const val PHOTOS_DIR = "task_photos"
private const val CAMERA_CACHE_DIR = "camera_captures"
private const val MAX_STORED_DIMENSION = 1600
private const val JPEG_QUALITY = 84

object TaskPhotoStorage {

    private fun photosDir(context: Context): File =
        File(context.filesDir, PHOTOS_DIR).apply { if (!exists()) mkdirs() }

    private fun cameraCacheDir(context: Context): File =
        File(context.cacheDir, CAMERA_CACHE_DIR).apply { if (!exists()) mkdirs() }

    /** Creates a temporary file + content URI for zero-permission TakePicture intent. */
    fun createCameraCaptureUri(context: Context): Pair<File, Uri> {
        val file = File(cameraCacheDir(context), "capture_${UUID.randomUUID()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return file to uri
    }

    /** Copies, rotates (EXIF), downscales, and compresses a picked photo URI into app-internal storage. */
    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_DIMENSION)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(decoded, orientation)
            val scaled = scaleDownIfNeeded(oriented, MAX_STORED_DIMENSION)

            val outFile = File(photosDir(context), "task_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            }

            if (scaled !== oriented && scaled !== decoded) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            outFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist task photo from URI", e)
            null
        }
    }

    /** Persists a captured camera file into permanent app-internal task photo storage and cleans the temp file. */
    suspend fun saveFromCameraFile(context: Context, tempFile: File): String? {
        val result = saveFromUri(context, Uri.fromFile(tempFile))
        runCatching { tempFile.delete() }
        return result
    }

    /** Loads a downsampled Bitmap from local disk for Compose display or AI multimodal payloads. */
    suspend fun decodeBitmap(path: String?, maxDimension: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            if (path.isNullOrBlank()) return@withContext null
            val file = File(path)
            if (!file.exists()) return@withContext null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                val options = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                }
                val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return@withContext null
                scaleDownIfNeeded(bitmap, maxDimension)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode task photo: $path", e)
                null
            }
        }

    fun deleteIfInternal(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            val root = photosDir(context).canonicalPath
            if (file.exists() && file.canonicalPath.startsWith(root)) {
                file.delete()
            }
        }.onFailure {
            Log.w(TAG, "Failed to delete photo $path", it)
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > maxDim) {
            val half = largest / 2
            while (half / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }
}
