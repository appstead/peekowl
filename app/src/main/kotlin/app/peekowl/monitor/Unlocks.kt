package app.peekowl.monitor

import android.content.Context
import app.peekowl.R
import app.peekowl.data.Settings
import app.peekowl.data.UnlockEvent
import app.peekowl.ui.AppLock

/** What a phone unlock sets off, whoever heard it. */
object Unlocks {
    /** Reacts to the unlock at [now] and returns the event to record; the caller chooses how to write it. */
    fun react(context: Context, now: Long): UnlockEvent {
        AppLock.close()
        val settings = Settings(context)
        val reaction = decide(
            UnlockState(
                mode = settings.mode,
                locked = settings.locked,
                scheduled = settings.isScheduledNow(),
                ownerPaused = PhotoGuard.ownerPauseLeft() > 0,
                canAskForPin = PhotoGuard.canAskForPin(context),
            ),
        )
        if (reaction.alarm) soundAlarm(context, settings)
        if (reaction.lock) PhotoGuard.lock(context, now)
        if (reaction.silentPhoto) PhotoGuard.takeSilently(context, now)
        // A permission taken back must not leave photo mode broken without the owner knowing.
        if (settings.mode.takesPhoto && !PhotoGuard.isReady(context)) {
            Alerts.show(context, Alerts.PHOTO_BROKEN, R.string.alert_photo_broken)
        }
        return UnlockEvent(at = now, mode = reaction.recorded.name)
    }

    private fun soundAlarm(context: Context, settings: Settings) {
        // Without a way to ask for the PIN there is nothing to wait for; a call is never covered.
        val canCancel = PhotoGuard.canAskForPin(context) && !PhotoGuard.isInCall(context)
        val delay = if (canCancel) settings.sirenDelaySeconds else 0
        Alarm.trigger(context, delay)
        if (delay > 0) PhotoGuard.showCountdown(context)
    }
}
