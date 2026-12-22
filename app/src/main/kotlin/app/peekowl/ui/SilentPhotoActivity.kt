package app.peekowl.ui

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.lifecycle.lifecycleScope
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.UnlockDatabase
import app.peekowl.data.UnlockEvent
import app.peekowl.monitor.PhotoGuard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Silent photo mode: an invisible screen, since the camera works only from a visible activity. The phone
 * takes no touches while it is up, so it closes right after the photo and never stays past [LIMIT_MS].
 */
class SilentPhotoActivity : ComponentActivity() {
    private var at = 0L
    private var done = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        at = intent.getLongExtra(EXTRA_AT, 0)
        if (at == 0L || !PhotoGuard.hasCamera(this)) return close()
        onBackPressedDispatcher.addCallback(this) { } // Back would close it before the photo
        lifecycleScope.launch {
            delay(LIMIT_MS)
            Log.w("PeekOwl", "Silent photo not taken in time")
            close()
        }
        val rehearsal = intent.getBooleanExtra(EXTRA_REHEARSAL, false)
        FrontCamera(
            activity = this,
            at = at,
            shots = 1,
            onSaved = {
                // A real unlock is already logged by the service; a rehearsal logs itself.
                if (rehearsal) UnlockDatabase.record(this, UnlockEvent(at = at, mode = Mode.SILENT_PHOTO.name))
                close()
            },
            onFailed = { error ->
                Log.w("PeekOwl", "Photo not taken", error)
                if (rehearsal) Toast.makeText(this, R.string.camera_failed, Toast.LENGTH_LONG).show()
                close()
            },
        ).take()
    }

    override fun onStop() {
        super.onStop()
        if (done) return
        close()
        val rehearsal = intent.getBooleanExtra(EXTRA_REHEARSAL, false)
        if (!rehearsal) PhotoGuard.retrySilently(this, at, intent.getIntExtra(EXTRA_ATTEMPT, 1))
    }

    private fun close() {
        done = true
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_AT = "at"
        const val EXTRA_ATTEMPT = "attempt"
        const val EXTRA_REHEARSAL = "rehearsal"
        private const val LIMIT_MS = 4_000L
    }
}
