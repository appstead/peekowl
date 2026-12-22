package app.peekowl.ui

import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.lifecycleScope
import app.peekowl.data.Photos
import app.peekowl.data.Settings
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Takes the photo of the unlock at [at] while [activity] is visible. [onSaved] comes after the first shot;
 * further [shots] replace it only if sharper.
 */
class FrontCamera(
    private val activity: ComponentActivity,
    private val at: Long,
    private val shots: Int,
    private val onSaved: () -> Unit,
    private val onFailed: (Exception) -> Unit,
) {
    fun take() {
        activity.lifecycleScope.launch {
            try {
                Photos.prepare(activity)
                if (Photos.exists(activity, at)) return@launch
                val provider = ProcessCameraProvider.awaitInstance(activity)
                val photo = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    // Sharp enough to recognise a face; the full 12 MP would only grow storage that is never pruned.
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(PHOTO_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
                            )
                            .build(),
                    )
                    .setJpegQuality(JPEG_QUALITY)
                    .build()
                // There is no preview, so a few frames are consumed first to let exposure settle.
                val warmUp = ImageAnalysis.Builder().build()
                var frames = 0
                warmUp.setAnalyzer(activity.mainExecutor) { frame ->
                    frame.close()
                    if (++frames == WARM_UP_FRAMES) save(photo, provider, shot = 1)
                }
                provider.unbindAll()
                provider.bindToLifecycle(activity, CameraSelector.DEFAULT_FRONT_CAMERA, photo, warmUp)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onFailed(error)
            }
        }
    }

    // The first shot is the photo, so the owner always gets one; later ones replace it only if sharper.
    private fun save(photo: ImageCapture, provider: ProcessCameraProvider, shot: Int) {
        val file = if (shot == 1) Photos.file(activity, at) else Photos.candidate(activity, at, shot)
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        photo.takePicture(
            options,
            activity.mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    if (shot > 1) {
                        activity.lifecycleScope.launch { Photos.keepSharper(activity, at, file) }
                    } else {
                        onSaved()
                    }
                    if (shot < shots) {
                        save(photo, provider, shot + 1)
                    } else {
                        provider.unbindAll()
                        activity.lifecycleScope.launch { Photos.prune(activity, Settings(activity).lastSeenAt) }
                    }
                }

                override fun onError(error: ImageCaptureException) {
                    provider.unbindAll()
                    // A failed extra shot leaves the first photo in place.
                    if (shot == 1) onFailed(error) else Log.w("PeekOwl", "Extra shot $shot not taken", error)
                }
            },
        )
    }

    private companion object {
        const val WARM_UP_FRAMES = 12
        const val JPEG_QUALITY = 80

        // Landscape, as CameraX takes sizes in the sensor's orientation. The front camera offers no
        // 1280x960, so that size fell back to 960x720.
        val PHOTO_SIZE = Size(1920, 1440)
    }
}
