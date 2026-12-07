package app.peekowl.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PinAttemptsTest {
    private val now = 1_000_000L

    private fun wrong(times: Int, at: Long = now): PinAttempts =
        (1..times).fold(PinAttempts()) { state, _ -> state.after(correct = false, now = at) }

    @Test
    fun `four wrong PINs do not pause entry`() {
        val state = wrong(4)

        assertEquals(0L, state.pauseLeft(now))
    }

    @Test
    fun `the fifth wrong PIN pauses entry for 30 seconds`() {
        val state = wrong(5)

        assertEquals(30_000L, state.pauseLeft(now))
    }

    @Test
    fun `entry opens again when the pause is over`() {
        val state = wrong(5)

        assertEquals(0L, state.pauseLeft(now + 30_000))
    }

    @Test
    fun `the sixth wrong PIN starts a new count after the pause`() {
        val state = wrong(5).after(correct = false, now = now + 30_000)

        assertEquals(1, state.failures)
        assertEquals(0L, state.pauseLeft(now + 30_000))
    }

    @Test
    fun `the second run of five wrong PINs pauses for a minute`() {
        val state = wrong(10)

        assertEquals(60_000L, state.pauseLeft(now))
    }

    @Test
    fun `the pause stops growing at an hour`() {
        val state = wrong(50)

        assertEquals(3_600_000L, state.pauseLeft(now))
    }

    @Test
    fun `the right PIN forgets earlier wrong attempts and pauses`() {
        val state = wrong(9).after(correct = true, now = now)

        assertEquals(PinAttempts(), state)
    }

    @Test
    fun `a phone restart repeats the pause on the new boot clock`() {
        val beforeRestart = wrong(5).copy(boot = 1)

        val afterRestart = beforeRestart.onBoot(boot = 2, now = 5_000)

        assertEquals(30_000L, afterRestart.pauseLeft(5_000))
    }

    @Test
    fun `a restart without a pause only notes the new boot`() {
        val beforeRestart = wrong(3).copy(boot = 1)

        val afterRestart = beforeRestart.onBoot(boot = 2, now = 5_000)

        assertEquals(beforeRestart.copy(boot = 2), afterRestart)
    }

    @Test
    fun `the same boot keeps the pause where it was`() {
        val state = wrong(5).copy(boot = 1)

        assertEquals(state, state.onBoot(boot = 1, now = now + 10_000))
    }
}
