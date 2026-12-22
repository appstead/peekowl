package app.peekowl.monitor

import app.peekowl.data.Mode

/** What is known at an unlock; the caller reads it from settings and the system. */
data class UnlockState(
    val mode: Mode,
    val locked: Boolean,
    val scheduled: Boolean,
    val ownerPaused: Boolean,
    val canAskForPin: Boolean,
)

/** What an unlock sets off: the mode it is recorded under, the alarm, the PIN screen, or only a photo. */
data class Reaction(
    val recorded: Mode,
    val alarm: Boolean,
    val lock: Boolean,
    val silentPhoto: Boolean = false,
)

fun decide(state: UnlockState): Reaction {
    // A PIN screen nobody answered stays, or waiting with the screen off would end it.
    val stillLocked = state.mode == Mode.PHOTO && state.locked
    // Outside the schedule, or just after the owner entered the PIN, the unlock is only recorded.
    val quiet = !stillLocked && (!state.scheduled || state.ownerPaused)
    val mode = if (quiet) Mode.SILENT else state.mode
    // The PIN screen does not need the camera: without it the screen comes, only the photo does not.
    return Reaction(
        recorded = mode,
        alarm = mode == Mode.SIGNAL,
        lock = mode == Mode.PHOTO && state.canAskForPin,
        silentPhoto = mode == Mode.SILENT_PHOTO,
    )
}
