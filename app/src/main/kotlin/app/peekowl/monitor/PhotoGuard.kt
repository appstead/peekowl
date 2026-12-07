package app.peekowl.monitor

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import androidx.core.content.ContextCompat
import app.peekowl.data.Settings
import app.peekowl.ui.LockActivity

/**
 * Opens the PIN screen of photo mode and puts it back when someone leaves it.
 *
 * It never covers a ringing or ongoing call, and stays away for a while after "Emergency call".
 * Starting an activity from the background relies on the "display over other apps" permission.
 */
object PhotoGuard {
    private const val RETURN_DELAY_MS = 700L
    private const val CALL_RECHECK_MS = 2_000L
    private const val EMERGENCY_GRACE_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var quietUntil = 0L

    // In memory on purpose: a restarted process or phone starts without the pause.
    private var ownerUntil = 0L
    private var pending: Runnable? = null

    fun hasCamera(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun isReady(context: Context) = hasCamera(context) && canAskForPin(context)

    /** Whether a PIN screen can be opened from the background. */
    fun canAskForPin(context: Context) = SystemSettings.canDrawOverlays(context) && Settings(context).hasPin

    fun isInCall(context: Context) =
        context.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL

    /** [at] names the photo to take; 0 shows the screen without taking one. */
    fun lock(context: Context, at: Long) {
        Settings(context).locked = true
        quietUntil = 0
        show(context, at, rehearsal = false)
    }

    /** The whole sequence with a "Cancel" button and nothing to get stuck in. */
    fun rehearse(context: Context) = show(context, System.currentTimeMillis(), rehearsal = true)

    /** The screen that can cancel a delayed alarm. It does not lock: leaving it changes nothing. */
    fun showCountdown(context: Context) {
        context.startActivity(
            Intent(context, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(LockActivity.EXTRA_COUNTDOWN, true),
        )
    }

    fun allowEmergencyCall() {
        quietUntil = SystemClock.elapsedRealtime() + EMERGENCY_GRACE_MS
    }

    fun startOwnerPause(context: Context) {
        ownerUntil = SystemClock.elapsedRealtime() + Settings(context).ownerPauseMinutes * 60_000L
    }

    fun ownerPauseLeft(): Long = (ownerUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0)

    fun endOwnerPause() {
        ownerUntil = 0
    }

    fun onShown() {
        pending?.let(handler::removeCallbacks)
        pending = null
    }

    fun onLeft(context: Context) {
        onShown()
        val app = context.applicationContext
        val task = object : Runnable {
            override fun run() {
                if (!Settings(app).locked) return
                // With the screen off or the keyguard up, the next unlock locks again.
                if (!app.getSystemService(PowerManager::class.java).isInteractive) return
                if (app.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
                val inCall = isInCall(app)
                val wait = quietUntil - SystemClock.elapsedRealtime()
                when {
                    inCall -> handler.postDelayed(this, CALL_RECHECK_MS)
                    wait > 0 -> handler.postDelayed(this, wait)
                    else -> show(app, at = 0, rehearsal = false)
                }
            }
        }
        pending = task
        handler.postDelayed(task, RETURN_DELAY_MS)
    }

    private fun show(context: Context, at: Long, rehearsal: Boolean) {
        context.startActivity(
            Intent(context, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(LockActivity.EXTRA_AT, at)
                .putExtra(LockActivity.EXTRA_REHEARSAL, rehearsal),
        )
    }
}
