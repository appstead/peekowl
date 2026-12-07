package app.peekowl.ui

import android.graphics.ImageDecoder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Null while loading or when there is no photo. ImageDecoder applies the camera's rotation. */
@Composable
fun rememberPhoto(file: File, sampleSize: Int): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, file, sampleSize) {
        value = withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
                    decoder.setTargetSampleSize(sampleSize)
                }.asImageBitmap()
            } catch (_: IOException) {
                null // still being written
            }
        }
    }
    return image
}
