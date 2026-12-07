package app.peekowl.data

/** Wrong PIN attempts and the pause they lead to. Pure, so the rule is tested without a phone or a clock. */
data class PinAttempts(val failures: Int = 0, val pausedUntil: Long = 0) {
    /** Milliseconds of pause left at [now]; clamped, so moving the clock back cannot stretch it. */
    fun pauseLeft(now: Long): Long = (pausedUntil - now).coerceIn(0, PAUSE_MS)

    /** The state after a checked attempt at [now]; the right PIN starts afresh. */
    fun after(correct: Boolean, now: Long): PinAttempts = when {
        correct -> PinAttempts()
        failures + 1 >= ATTEMPTS -> PinAttempts(pausedUntil = now + PAUSE_MS)
        else -> copy(failures = failures + 1)
    }

    companion object {
        const val ATTEMPTS = 5
        const val PAUSE_MS = 30_000L
    }
}
