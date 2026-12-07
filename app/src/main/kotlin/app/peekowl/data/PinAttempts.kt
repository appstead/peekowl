package app.peekowl.data

/**
 * Wrong PIN attempts and the pause they lead to. Pure, so the rule is tested without a phone or a clock.
 * Times are on the boot clock, which the person holding the phone cannot set.
 */
data class PinAttempts(
    val failures: Int = 0,
    val series: Int = 0,
    val pausedUntil: Long = 0,
    val boot: Int = 0,
) {
    fun pauseLeft(now: Long): Long = (pausedUntil - now).coerceIn(0, pauseOf(series))

    /** The boot clock starts again with the phone, so a restart repeats the pause of the current series. */
    fun onBoot(boot: Int, now: Long): PinAttempts = when {
        boot == this.boot -> this
        pausedUntil == 0L -> copy(boot = boot)
        else -> copy(boot = boot, pausedUntil = now + pauseOf(series))
    }

    /** The state after a checked attempt at [now]; only the right PIN ends the growing pauses. */
    fun after(correct: Boolean, now: Long): PinAttempts = when {
        correct -> PinAttempts(boot = boot)
        failures + 1 < ATTEMPTS -> copy(failures = failures + 1)
        else -> copy(failures = 0, series = series + 1, pausedUntil = now + pauseOf(series + 1))
    }

    companion object {
        const val ATTEMPTS = 5
        private val PAUSES_MS = listOf(30_000L, 60_000L, 5 * 60_000L, 15 * 60_000L, 60 * 60_000L)

        /** The pause after the [series]-th run of wrong PINs; the longest one repeats. */
        fun pauseOf(series: Int): Long = if (series <= 0) 0 else PAUSES_MS[minOf(series, PAUSES_MS.size) - 1]
    }
}
