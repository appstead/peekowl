package app.peekowl.ui

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the PIN has been entered for this visit to the app. Kept in memory only, so a restarted
 * process asks again. Switching the screen off or unlocking the phone closes it.
 */
object AppLock {
    private const val TRIP_MS = 2 * 60_000L

    var isOpen by mutableStateOf(false)
        private set
    private var tripUntil = 0L

    fun open() {
        isOpen = true
    }

    fun close() {
        isOpen = false
        tripUntil = 0
    }

    /** Call before sending the owner to a system screen or a share target, so coming back does not ask again. */
    fun expectReturn() {
        tripUntil = SystemClock.elapsedRealtime() + TRIP_MS
    }

    fun onLeft() {
        if (SystemClock.elapsedRealtime() >= tripUntil) isOpen = false
    }

    fun onReturned() {
        if (tripUntil != 0L && SystemClock.elapsedRealtime() >= tripUntil) isOpen = false
        tripUntil = 0
    }
}
