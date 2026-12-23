package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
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
private const val MAX_INPUT_BYTES = 20L * 1024L * 1024L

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

    /**
     * Copies a picked photo URI to a temporary file using a single InputStream open
     * (reliable across all OEM Photo Pickers), normalizes EXIF orientation, downscales,
     * and compresses to JPEG in app-internal storage.
     */
    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val tempCopy = File(cameraCacheDir(context), "pick_${UUID.randomUUID()}.tmp")
        try {
            val copiedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempCopy).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_INPUT_BYTES) {
                            Log.w(TAG, "Picked image exceeds 20MB limit")
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            } ?: return@withContext null

            if (copiedBytes <= 0L || !tempCopy.exists()) return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempCopy.absolutePath, bounds)

            val decoded: Bitmap?
            val needsManualExif: Boolean
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_DIMENSION)
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                decoded = BitmapFactory.decodeFile(tempCopy.absolutePath, decodeOptions)
                needsManualExif = true
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Fallback for HEIF/HEIC/AVIF or formats handled by ImageDecoder (already applies EXIF).
                val source = ImageDecoder.createSource(tempCopy)
                decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > MAX_STORED_DIMENSION && largest > 0) {
                        val scale = MAX_STORED_DIMENSION.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
                needsManualExif = false
            } else {
                decoded = null
                needsManualExif = false
            }

            if (decoded == null) return@withContext null

            val oriented = if (needsManualExif) {
                val orientation = runCatching {
                    ExifInterface(tempCopy.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                applyExifOrientation(decoded, orientation)
            } else {
                decoded
            }

            val scaled = scaleDownIfNeeded(oriented, MAX_STORED_DIMENSION)

            val outFile = File(photosDir(context), "task_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            }

            if (scaled !== oriented && scaled !== decoded) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist task photo from URI", e)
            null
        } finally {
            runCatching { tempCopy.delete() }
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
