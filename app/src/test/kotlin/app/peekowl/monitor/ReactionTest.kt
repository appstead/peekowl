package app.peekowl.monitor

import app.peekowl.data.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionTest {
    private val photo = UnlockState(
        mode = Mode.PHOTO,
        locked = false,
        scheduled = true,
        ownerPaused = false,
        canAskForPin = true,
    )

    @Test
    fun `a photo-mode unlock locks and is recorded as photo`() {
        val reaction = decide(photo)

        assertEquals(Reaction(recorded = Mode.PHOTO, alarm = false, lock = true), reaction)
    }

    @Test
    fun `outside the schedule an unlock is only recorded`() {
        val reaction = decide(photo.copy(scheduled = false))

        assertEquals(Reaction(recorded = Mode.SILENT, alarm = false, lock = false), reaction)
    }

    @Test
    fun `an unanswered PIN screen comes back outside the schedule`() {
        val reaction = decide(photo.copy(locked = true, scheduled = false))

        assertTrue(reaction.lock)
    }

    @Test
    fun `the owner pause keeps an unlock quiet`() {
        val reaction = decide(photo.copy(ownerPaused = true))

        assertEquals(Mode.SILENT, reaction.recorded)
    }

    @Test
    fun `without a way to ask for the PIN photo mode does not lock`() {
        val reaction = decide(photo.copy(canAskForPin = false))

        assertFalse(reaction.lock)
        assertEquals(Mode.PHOTO, reaction.recorded)
    }

    @Test
    fun `signal mode sounds the alarm`() {
        val reaction = decide(photo.copy(mode = Mode.SIGNAL))

        assertEquals(Reaction(recorded = Mode.SIGNAL, alarm = true, lock = false), reaction)
    }

    @Test
    fun `a stale lock flag does not lock in signal mode`() {
        val reaction = decide(photo.copy(mode = Mode.SIGNAL, locked = true, scheduled = false))

        assertEquals(Reaction(recorded = Mode.SILENT, alarm = false, lock = false), reaction)
    }
}
