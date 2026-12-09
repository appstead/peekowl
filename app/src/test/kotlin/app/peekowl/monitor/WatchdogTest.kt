package app.peekowl.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchdogTest {
    @Test
    fun `a dead service with battery optimisation off is restarted`() {
        val action = revival(enabled = true, running = false, batteryExempt = true)

        assertEquals(Revival.RESTART, action)
    }

    @Test
    fun `a dead service the system would refuse to start asks the owner instead`() {
        val action = revival(enabled = true, running = false, batteryExempt = false)

        assertEquals(Revival.WARN, action)
    }

    @Test
    fun `a running service is left alone`() {
        val action = revival(enabled = true, running = true, batteryExempt = true)

        assertEquals(Revival.NONE, action)
    }

    @Test
    fun `protection the owner switched off is not brought back`() {
        val action = revival(enabled = false, running = false, batteryExempt = true)

        assertEquals(Revival.NONE, action)
    }
}
