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
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import app.peekowl.data.Settings
import app.peekowl.ui.LockActivity
import app.peekowl.ui.SilentPhotoActivity

/**
 * Opens the PIN screen of photo mode and puts it back when someone leaves it.
 *
 * It waits for the end of a call, and stays away once for a few seconds after "Emergency call". Without the
 * optional phone permission, a call ringing without sound goes unnoticed.
 * Starting an activity from the background relies on the "display over other apps" permission.
 */
object PhotoGuard {
    private const val RETURN_DELAY_MS = 700L
    private const val CALL_RECHECK_MS = 2_000L
    private const val EMERGENCY_GRACE_MS = 15_000L
    private const val SILENT_TRIES = 3

    private val handler = Handler(Looper.getMainLooper())
    private var quietUntil = 0L

    // One dialer window until the right PIN; repeated windows would be a way past the screen.
    private var graceUsed = false

    // In memory on purpose: a restarted process or phone starts without the pause.
    private var ownerUntil = 0L
    private var pending: Runnable? = null

    fun hasCamera(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun isReady(context: Context) = hasCamera(context) && canAskForPin(context)

    /** Whether a PIN screen can be opened from the background. */
    fun canAskForPin(context: Context) = SystemSettings.canDrawOverlays(context) && Settings(context).hasPin

    fun seesCalls(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    /** The audio mode covers calls in other apps; Telecom also knows a call that rings silently. */
    fun isInCall(context: Context): Boolean {
        if (context.getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL) return true
        // Checked here rather than through seesCalls, so that lint can follow it.
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
        if (permission != PackageManager.PERMISSION_GRANTED) return false
        return context.getSystemService(TelecomManager::class.java)?.isInCall == true
    }

    /** [at] names the photo to take; 0 shows the screen without taking one. */
    fun lock(context: Context, at: Long) {
        val settings = Settings(context)
        settings.locked = true
        // Kept until saved, so leaving or turning the screen before the shot does not lose it.
        if (at != 0L) settings.pendingPhotoAt = at
        quietUntil = 0
        onShown() // drops a wait left over from an earlier lock
        // Unlocked during a call: the screen and its photo follow when the call ends.
        if (isInCall(context)) {
            showWhenFree(context, at, CALL_RECHECK_MS)
        } else {
            show(context, at, rehearsal = false)
        }
    }

    /** The whole sequence with a "Cancel" button and nothing to get stuck in. */
    fun rehearse(context: Context) = show(context, System.currentTimeMillis(), rehearsal = true)

    /** Only the photo, through an invisible screen. It would block touches during a call, so none is taken then. */
    fun takeSilently(context: Context, at: Long, attempt: Int = 1, rehearsal: Boolean = false) {
        if (!isReady(context) || isInCall(context)) return
        context.startActivity(
            Intent(context, SilentPhotoActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(SilentPhotoActivity.EXTRA_AT, at)
                .putExtra(SilentPhotoActivity.EXTRA_ATTEMPT, attempt)
                .putExtra(SilentPhotoActivity.EXTRA_REHEARSAL, rehearsal),
        )
    }

    /** Someone went Home before the photo was taken; [attempt] is the one that failed. */
    fun retrySilently(context: Context, at: Long, attempt: Int) {
        if (attempt >= SILENT_TRIES) return
        val app = context.applicationContext
        handler.postDelayed({ if (isInUse(app)) takeSilently(app, at, attempt + 1) }, RETURN_DELAY_MS)
    }

    private fun isInUse(context: Context) =
        context.getSystemService(PowerManager::class.java).isInteractive &&
            !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** The screen that can cancel a delayed alarm. It does not lock: leaving it changes nothing. */
    fun showCountdown(context: Context) {
        context.startActivity(
            Intent(context, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(LockActivity.EXTRA_COUNTDOWN, true),
        )
    }

    /** Keeps the PIN screen away long enough to place the call; false once used until the right PIN. */
    fun allowEmergencyCall(): Boolean {
        if (graceUsed) return false
        graceUsed = true
        quietUntil = SystemClock.elapsedRealtime() + EMERGENCY_GRACE_MS
        return true
    }

    /** The right PIN ends the lock. */
    fun unlock(context: Context) {
        val settings = Settings(context)
        settings.locked = false
        settings.pendingPhotoAt = 0
        graceUsed = false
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

    fun onLeft(context: Context) = showWhenFree(context, at = 0, delayMs = RETURN_DELAY_MS)

    private fun showWhenFree(context: Context, at: Long, delayMs: Long) {
        onShown()
        val app = context.applicationContext
        val task = object : Runnable {
            override fun run() {
                if (!Settings(app).locked) return
                // With the screen off or the keyguard up, the next unlock locks again.
                if (!isInUse(app)) return
                val inCall = isInCall(app)
                val wait = quietUntil - SystemClock.elapsedRealtime()
                when {
                    inCall -> handler.postDelayed(this, CALL_RECHECK_MS)
                    wait > 0 -> handler.postDelayed(this, wait)
                    else -> show(app, at, rehearsal = false)
                }
            }
        }
        pending = task
        handler.postDelayed(task, delayMs)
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
