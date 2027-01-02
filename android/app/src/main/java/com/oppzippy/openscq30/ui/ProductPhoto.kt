package com.oppzippy.openscq30.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import com.oppzippy.openscq30.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// All product photos are nodpi. Share decodes between the list, routing and controls.
private data class PhotoKey(val id: Int, val sample: Int)
private val photos = object : LruCache<PhotoKey, ImageBitmap>(5 * 1024 * 1024) {
    override fun sizeOf(key: PhotoKey, value: ImageBitmap) = value.width * value.height * 4
}
private val decoder = Any()

internal suspend fun productPhoto(resources: Resources, id: Int, sample: Int = 1): ImageBitmap? {
    if (id == R.drawable.boom_two) return null
    val key = PhotoKey(id, sample)
    photos.get(key)?.let { return it }
    return withContext(Dispatchers.IO) {
        synchronized(decoder) {
            photos.get(key) ?: BitmapFactory.decodeResource(
                resources,
                id,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )?.asImageBitmap()?.also { photos.put(key, it) }
        }
    }
}

@Composable
internal fun ProductArt(id: Int, modifier: Modifier, title: String? = null, thumbnail: Boolean = false) {
    if (id == R.drawable.boom_two) {
        Image(painterResource(id), title, modifier)
        return
    }
    val resources = LocalResources.current
    val sample = if (!thumbnail) {
        1
    } else if (LocalDensity.current.density <= 1.65f) {
        4
    } else {
        2
    }
    val request = PhotoKey(id, sample)
    key(request) {
        val photo by produceState(photos.get(request), request, resources) {
            if (value == null) value = productPhoto(resources, id, sample)
        }
        val bitmap = photo
        if (bitmap == null) Box(modifier) else Image(bitmap, title, modifier)
    }
}
