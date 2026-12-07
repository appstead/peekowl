package app.peekowl.monitor

import android.content.Context
import app.peekowl.R
import app.peekowl.data.Mode
import app.peekowl.data.Settings
import app.peekowl.data.UnlockEvent
import app.peekowl.ui.AppLock

/** What a phone unlock sets off, whoever heard it. */
object Unlocks {
    /** Reacts to the unlock at [now] and returns the event to record; the caller chooses how to write it. */
    fun react(context: Context, now: Long): UnlockEvent {
        AppLock.close()
        val settings = Settings(context)
        // A PIN screen nobody answered stays, or waiting with the screen off would end it.
        val stillLocked = settings.mode == Mode.PHOTO && settings.locked
        // Outside the schedule, or just after the owner entered the PIN, the unlock is only recorded.
        val quiet = !stillLocked && (!settings.isScheduledNow() || PhotoGuard.ownerPauseLeft() > 0)
        val mode = if (quiet) Mode.SILENT else settings.mode
        if (mode == Mode.SIGNAL) soundAlarm(context, settings)
        // The PIN screen does not need the camera: without it the screen comes, only the photo does not.
        if (mode == Mode.PHOTO && PhotoGuard.canAskForPin(context)) PhotoGuard.lock(context, now)
        // A permission taken back must not leave photo mode broken without the owner knowing.
        if (settings.mode == Mode.PHOTO && !PhotoGuard.isReady(context)) {
            Alerts.show(context, Alerts.PHOTO_BROKEN, R.string.alert_photo_broken)
        }
        return UnlockEvent(at = now, mode = mode.name)
    }

    private fun soundAlarm(context: Context, settings: Settings) {
        // Without a way to ask for the PIN there is nothing to wait for; a call is never covered.
        val canCancel = PhotoGuard.canAskForPin(context) && !PhotoGuard.isInCall(context)
        val delay = if (canCancel) settings.sirenDelaySeconds else 0
        Alarm.trigger(context, delay)
        if (delay > 0) PhotoGuard.showCountdown(context)
    }
}
