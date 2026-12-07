package app.peekowl.monitor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import app.peekowl.data.Settings

/**
 * The alarm of one unlock, optionally delayed. The countdown runs here, not in the screen that can
 * cancel it, so leaving that screen does not stop the alarm.
 */
object Alarm {
    private val handler = Handler(Looper.getMainLooper())
    private val siren = Siren()
    private var task: Runnable? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var ringsAt = 0L
    private var endsAt = 0L

    fun trigger(context: Context, delaySeconds: Int) {
        // Locking and unlocking again must not push a running countdown further away.
        if (SystemClock.elapsedRealtime() < ringsAt) return
        cancel()
        val app = context.applicationContext
        val settings = Settings(app)
        val delayMs = delaySeconds * 1_000L
        val durationMs = settings.sirenSeconds * 1_000L
        ringsAt = SystemClock.elapsedRealtime() + delayMs
        endsAt = ringsAt + durationMs
        val ring = Runnable { siren.play(app, settings.sirenSound, durationMs) }
        if (delayMs == 0L) {
            ring.run()
            return
        }
        // Switching the screen off must not postpone the alarm until the next wake-up.
        wakeLock = app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PeekOwl:alarm")
            .apply { acquire(delayMs + 1_000) }
        task = ring
        handler.postDelayed(ring, delayMs)
    }

    fun secondsToRing(): Int = ((ringsAt - SystemClock.elapsedRealtime() + 999) / 1_000).toInt().coerceAtLeast(0)

    /** True while counting down or sounding. */
    fun isActive(): Boolean = SystemClock.elapsedRealtime() < endsAt

    fun cancel() {
        task?.let(handler::removeCallbacks)
        task = null
        // A cancelled countdown needs no awake CPU; the timeout would otherwise hold it up to its end.
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        siren.stop()
        ringsAt = 0
        endsAt = 0
    }
}
