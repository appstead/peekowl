package app.peekowl.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Size
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Photos
import app.peekowl.data.Settings
import app.peekowl.data.UnlockDatabase
import app.peekowl.data.UnlockEvent
import app.peekowl.monitor.Alarm
import app.peekowl.monitor.PhotoGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Photo mode after an unlock: takes the front camera picture and asks for the app's PIN. */
class LockActivity : ComponentActivity() {
    private var rehearsal by mutableStateOf(false)
    private var countdown by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { PeekOwlTheme { if (countdown) CountdownScreen() else LockScreen() } }
        handle(intent)
        // In case the system makes it a window anyway: such a window stays started, so onStop never comes.
        addOnMultiWindowModeChangedListener { info ->
            if (info.isInMultiWindowMode && !rehearsal && !countdown) {
                PhotoGuard.onLeft(this)
                finishAndRemoveTask()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        PhotoGuard.onShown()
    }

    override fun onStop() {
        super.onStop()
        if (!rehearsal && !isFinishing && !isChangingConfigurations) PhotoGuard.onLeft(this)
    }

    private fun handle(intent: Intent) {
        countdown = intent.getBooleanExtra(EXTRA_COUNTDOWN, false)
        rehearsal = intent.getBooleanExtra(EXTRA_REHEARSAL, false)
        // Shown again after the person left or turned the phone: the photo of that unlock is still owed.
        val owed = if (rehearsal || countdown) 0L else Settings(this).pendingPhotoAt
        val at = intent.getLongExtra(EXTRA_AT, 0).takeIf { it != 0L } ?: owed
        if (at != 0L && PhotoGuard.hasCamera(this)) capture(at)
    }

    private fun capture(at: Long) {
        val isRehearsal = rehearsal
        lifecycleScope.launch {
            try {
                Photos.prepare(this@LockActivity)
                if (Photos.exists(this@LockActivity, at)) return@launch
                val provider = ProcessCameraProvider.awaitInstance(this@LockActivity)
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
                warmUp.setAnalyzer(mainExecutor) { frame ->
                    frame.close()
                    if (++frames == WARM_UP_FRAMES) save(photo, provider, at, isRehearsal)
                }
                provider.unbindAll()
                provider.bindToLifecycle(this@LockActivity, CameraSelector.DEFAULT_FRONT_CAMERA, photo, warmUp)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onCameraError(error)
            }
        }
    }

    // The first shot is the photo, so the owner always gets one; later ones replace it only if sharper.
    private fun save(photo: ImageCapture, provider: ProcessCameraProvider, at: Long, isRehearsal: Boolean, shot: Int = 1) {
        val file = if (shot == 1) Photos.file(this, at) else Photos.candidate(this, at, shot)
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        photo.takePicture(
            options,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    if (shot > 1) {
                        lifecycleScope.launch { Photos.keepSharper(this@LockActivity, at, file) }
                    } else if (isRehearsal) {
                        // A real unlock is already logged by the service; a rehearsal logs itself.
                        UnlockDatabase.record(this@LockActivity, UnlockEvent(at = at, mode = Mode.PHOTO.name))
                    } else {
                        val settings = Settings(this@LockActivity)
                        if (settings.pendingPhotoAt == at) settings.pendingPhotoAt = 0
                    }
                    if (shot < SHOTS) {
                        save(photo, provider, at, isRehearsal, shot + 1)
                    } else {
                        provider.unbindAll()
                        lifecycleScope.launch { Photos.prune(this@LockActivity, Settings(this@LockActivity).lastSeenAt) }
                    }
                }

                override fun onError(error: ImageCaptureException) {
                    provider.unbindAll()
                    // A failed extra shot leaves the first photo in place.
                    if (shot == 1) onCameraError(error) else Log.w("PeekOwl", "Extra shot $shot not taken", error)
                }
            },
        )
    }

    private fun onCameraError(error: Exception) {
        Log.w("PeekOwl", "Photo not taken", error)
        if (rehearsal) Toast.makeText(this, R.string.camera_failed, Toast.LENGTH_LONG).show()
    }

    @Composable
    private fun LockScreen() {
        BackHandler { if (rehearsal) finishAndRemoveTask() }

        EnterPinScreen(
            allowFingerprint = true,
            hint = stringResource(R.string.pin_enter_hint),
            footer = stringResource(if (rehearsal) R.string.cancel else R.string.emergency_call),
            onFooter = { if (rehearsal) finishAndRemoveTask() else callEmergency() },
            onCorrect = {
                PhotoGuard.unlock(this)
                if (!rehearsal) PhotoGuard.startOwnerPause(this)
                finishAndRemoveTask()
            },
        )
    }

    /** A delayed alarm: the PIN or a fingerprint cancels it. Closes by itself when the alarm is over. */
    @Composable
    private fun CountdownScreen() {
        BackHandler { }
        var seconds by remember { mutableIntStateOf(Alarm.secondsToRing()) }
        LaunchedEffect(Unit) {
            while (Alarm.isActive()) {
                seconds = Alarm.secondsToRing()
                delay(200)
            }
            finishAndRemoveTask()
        }

        EnterPinScreen(
            allowFingerprint = true,
            hint = if (seconds > 0) stringResource(R.string.alarm_in, seconds) else stringResource(R.string.alarm_sounding),
            footer = stringResource(R.string.emergency_call),
            onFooter = ::dialEmergency,
            onCorrect = {
                Alarm.cancel()
                PhotoGuard.startOwnerPause(this)
                finishAndRemoveTask()
            },
        )
    }

    private fun callEmergency() {
        if (PhotoGuard.allowEmergencyCall()) {
            dialEmergency()
        } else {
            // The system lock screen always offers the call, and this screen never covers it.
            Toast.makeText(this, R.string.emergency_use_lock_screen, Toast.LENGTH_LONG).show()
        }
    }

    /** The countdown does not lock, so it needs no window to keep the PIN screen away. */
    private fun dialEmergency() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri()))
        } catch (error: ActivityNotFoundException) {
            Log.w("PeekOwl", "No dialer", error)
        }
    }

    companion object {
        const val EXTRA_AT = "at"
        const val EXTRA_REHEARSAL = "rehearsal"
        const val EXTRA_COUNTDOWN = "countdown"
        private const val WARM_UP_FRAMES = 12
        private const val JPEG_QUALITY = 80
        private const val SHOTS = 3

        // Landscape, as CameraX takes sizes in the sensor's orientation. The front camera offers no
        // 1280x960, so that size fell back to 960x720.
        private val PHOTO_SIZE = Size(1920, 1440)
    }
}
