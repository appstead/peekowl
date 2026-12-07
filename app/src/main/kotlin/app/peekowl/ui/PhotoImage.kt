package app.peekowl.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Scrolling the log brings rows back into composition; without a cache each one decodes its JPEG again.
private val decoded = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}

/**
 * Null while loading or when there is no photo. Decoded no larger than needed for a shorter side of
 * [minSidePx] pixels. ImageDecoder applies the camera's rotation.
 */
@Composable
fun rememberPhoto(file: File, minSidePx: Int): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, file, minSidePx) {
        if (minSidePx <= 0) return@produceState // the window is not measured yet
        val key = "${file.path}:$minSidePx"
        value = withContext(Dispatchers.IO) {
            // Checked before the cache, so a deleted photo is never shown from memory.
            if (!file.exists()) return@withContext null
            decoded.get(key) ?: decode(file, minSidePx)?.also { decoded.put(key, it) }
        }?.asImageBitmap()
    }
    return image
}

private fun decode(file: File, minSidePx: Int): Bitmap? =
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.setTargetSampleSize(sampleFor(minOf(info.size.width, info.size.height), minSidePx))
        }
    } catch (_: IOException) {
        null // still being written
    }

/** The largest power-of-two step that keeps [side] at least [minSide]; JPEG decoding is cheapest at those. */
private fun sampleFor(side: Int, minSide: Int): Int {
    var sample = 1
    while (side / (sample * 2) >= minSide) sample *= 2
    return sample
}
