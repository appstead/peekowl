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
    fun `moving the clock back does not stretch the pause`() {
        val state = wrong(5)

        assertEquals(30_000L, state.pauseLeft(now - 3_600_000))
    }

    @Test
    fun `the right PIN forgets earlier wrong attempts`() {
        val state = wrong(4).after(correct = true, now = now)

        assertEquals(PinAttempts(), state)
    }
}
