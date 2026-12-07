package app.peekowl.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InWindowTest {
    private val night = 22 * 60
    private val morning = 7 * 60

    @Test
    fun `a window across midnight covers the late evening`() {
        assertTrue(inWindow(minute = 23 * 60, from = night, to = morning))
    }

    @Test
    fun `a window across midnight covers the early morning`() {
        assertTrue(inWindow(minute = 3 * 60, from = night, to = morning))
    }

    @Test
    fun `a window across midnight leaves the day out`() {
        assertFalse(inWindow(minute = 12 * 60, from = night, to = morning))
    }

    @Test
    fun `the start minute is inside and the end minute is outside`() {
        assertTrue(inWindow(minute = night, from = night, to = morning))
        assertFalse(inWindow(minute = morning, from = night, to = morning))
    }

    @Test
    fun `equal ends mean the whole day`() {
        assertTrue(inWindow(minute = 12 * 60, from = night, to = night))
    }
}
