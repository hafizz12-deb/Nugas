package com.example.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.util.TaskPhotoStorage

/**
 * Small bounded in-memory LRU cache (~10% of app heap, capped at 16 MB) so scrolling
 * lists of task photos or chat bubbles stays silky-smooth on entry-level devices
 * without re-decoding JPEGs from disk.
 */
object TaskPhotoMemoryCache {
    private val maxCacheBytes: Int = run {
        val heapBytes = Runtime.getRuntime().maxMemory().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        (heapBytes / 10).coerceIn(4 * 1024 * 1024, 16 * 1024 * 1024)
    }

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    fun get(path: String, maxDimension: Int): Bitmap? {
        val bmp = cache.get("$path@$maxDimension")
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun put(path: String, maxDimension: Int, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put("$path@$maxDimension", bitmap)
        }
    }

    fun evictByPath(path: String?) {
        if (path.isNullOrBlank()) return
        val keys = cache.snapshot().keys.filter { it.startsWith("$path@") }
        keys.forEach { cache.remove(it) }
    }
}

private sealed interface PhotoLoadState {
    data object Loading : PhotoLoadState
    data class Loaded(val bitmap: Bitmap) : PhotoLoadState
    data object Missing : PhotoLoadState
}

@Composable
fun LocalTaskPhoto(
    photoPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxDimension: Int = 960,
    showSpinner: Boolean = false,
) {
    val cached = if (!photoPath.isNullOrBlank()) {
        TaskPhotoMemoryCache.get(photoPath, maxDimension)
    } else null

    val state by produceState<PhotoLoadState>(
        initialValue = if (cached != null) PhotoLoadState.Loaded(cached) else PhotoLoadState.Loading,
        key1 = photoPath,
        key2 = maxDimension,
    ) {
        if (photoPath.isNullOrBlank()) {
            value = PhotoLoadState.Missing
            return@produceState
        }
        val hit = TaskPhotoMemoryCache.get(photoPath, maxDimension)
        if (hit != null) {
            value = PhotoLoadState.Loaded(hit)
            return@produceState
        }
        val bmp = TaskPhotoStorage.decodeBitmap(photoPath, maxDimension = maxDimension)
        if (bmp != null) {
            TaskPhotoMemoryCache.put(photoPath, maxDimension, bmp)
            value = PhotoLoadState.Loaded(bmp)
        } else {
            value = PhotoLoadState.Missing
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        when (val s = state) {
            is PhotoLoadState.Loaded -> {
                Image(
                    bitmap = s.bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PhotoLoadState.Loading -> {
                if (showSpinner) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            PhotoLoadState.Missing -> {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
